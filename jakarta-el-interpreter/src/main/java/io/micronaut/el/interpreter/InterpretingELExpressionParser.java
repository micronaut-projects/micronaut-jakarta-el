/*
 * Copyright 2017-2026 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.el.interpreter;

import io.micronaut.core.annotation.Internal;
import io.micronaut.core.io.service.SoftServiceLoader;
import io.micronaut.el.ELMethod;
import io.micronaut.el.ELMethodExecutor;
import io.micronaut.el.ELExpressionParser;
import io.micronaut.el.parser.ELParser;
import io.micronaut.el.parser.ELIdentifiers;
import io.micronaut.el.parser.ELParserOptions;
import io.micronaut.el.parser.ast.ELNode;
import io.micronaut.el.runtime.ELVariableBindings;
import jakarta.el.ELContext;
import jakarta.el.ELException;
import jakarta.el.MethodExpression;
import jakarta.el.ValueExpression;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.Nullable;

/**
 * Creates the expressions that were not compiled at compilation time by parsing them at runtime.
 *
 * <p>The implementation is registered as a service, so adding this module to the runtime classpath is enough
 * to make {@code jakarta.el.ExpressionFactory} accept expression strings that are only known at runtime.</p>
 *
 * <p>The strings are parsed within the limits of an {@link ELParserOptions}. The instance the service loader creates
 * reads them from the system properties {@value ELParserOptions#MAX_LENGTH_PROPERTY},
 * {@value ELParserOptions#MAX_TOKENS_PROPERTY}, {@value ELParserOptions#MAX_DEPTH_PROPERTY} and
 * {@value ELParserOptions#MAX_TREE_HEIGHT_PROPERTY}; an instance constructed by the application takes them as an
 * argument.</p>
 *
 * @author Denis Stepanov
 * @since 1.0
 */
@Internal
public final class InterpretingELExpressionParser implements ELExpressionParser {

    /**
     * The number of parsed expressions kept: the syntax trees are immutable and an application evaluates the
     * same strings repeatedly, so a bounded cache saves the parse, as the other implementations do.
     */
    static final int CACHE_SIZE = 2048;

    private final List<ELMethodExecutor> executors;
    private final ELParserOptions options;

    /**
     * The parsed expressions. A lookup does not lock, and an entry parses its string once, holding up only the
     * threads that ask for the same string meanwhile; the least recently used entry is evicted beyond the size.
     */
    private final Map<String, CacheEntry> parsed = new ConcurrentHashMap<>();
    private final AtomicLong clock = new AtomicLong();
    private final Object evictionLock = new Object();

    /**
     * Creates a parser using the method executors visible to the context class loader, and the parser limits of
     * the system properties, see {@link ELParserOptions#fromSystemProperties()}.
     */
    public InterpretingELExpressionParser() {
        this(loadExecutors(), ELParserOptions.fromSystemProperties());
    }

    /**
     * Creates a parser using the method executors visible to the context class loader, and the given parser
     * limits.
     *
     * @param options The limits an expression string must respect
     * @since 1.2.0
     */
    public InterpretingELExpressionParser(ELParserOptions options) {
        this(loadExecutors(), options);
    }

    /**
     * Creates a parser using the given method executors, instead of the ones the context class loader
     * declares as services.
     *
     * <p>This is how an application registers its own executor programmatically, and the only way it can
     * leave one out: a deployment that must not reach a method reflectively passes the executors it wants,
     * rather than relying on the reflective one being absent from the classpath.</p>
     *
     * @param executors The executors, in any order; they are consulted following the {@link
     *                  io.micronaut.core.order.Ordered} contract
     */
    public InterpretingELExpressionParser(List<ELMethodExecutor> executors) {
        this(executors, ELParserOptions.fromSystemProperties());
    }

    /**
     * Creates a parser using the given method executors and parser limits.
     *
     * @param executors The executors, in any order; they are consulted following the {@link
     *                  io.micronaut.core.order.Ordered} contract
     * @param options   The limits an expression string must respect
     * @since 1.2.0
     */
    public InterpretingELExpressionParser(List<ELMethodExecutor> executors, ELParserOptions options) {
        this.executors = ELInterpreter.orderExecutors(executors);
        this.options = Objects.requireNonNull(options, "options");
    }

    /**
     * @return The limits an expression string must respect
     * @since 1.2.0
     */
    public ELParserOptions getOptions() {
        return options;
    }

    @Override
    public ValueExpression createValueExpression(@Nullable ELContext context,
                                                 String expression,
                                                 Class<?> expectedType) {
        Parsed entry = parse(expression);
        Map<String, ELMethod> functions = ELInterpreter.bindFunctions(context, entry.node(), executors);
        ELInterpreter interpreter = entry.root() == null
            ? ELInterpreter.of(executors, functions)
            : ELInterpreter.sharing(entry.root(), executors);
        ValueExpression interpreted = new InterpretedValueExpression(expression, expectedType, entry.node(),
            functions, interpreter, options);
        return ELVariableBindings.bind(context, interpreted,
            ELIdentifiers.free(entry.node()).toArray(String[]::new));
    }

    @Override
    public MethodExpression createMethodExpression(@Nullable ELContext context,
                                                   String expression,
                                                   Class<?> expectedReturnType,
                                                   Class<?> @Nullable [] expectedParamTypes) {
        ELNode node = parse(expression).node();
        if (node instanceof ELNode.Composite) {
            throw new ELException("A method expression must consist of a single eval-expression: " + expression);
        }
        requireMethodReference(expression, node);
        Map<String, ELMethod> functions = ELInterpreter.bindFunctions(context, node, executors);
        MethodExpression interpreted = new InterpretedMethodExpression(expression, expectedReturnType,
            expectedParamTypes, node, functions, ELInterpreter.of(executors, functions), options);
        return ELVariableBindings.bind(context, interpreted, ELIdentifiers.free(node).toArray(String[]::new));
    }

    private Parsed parse(String expression) {
        CacheEntry entry = parsed.get(expression);
        boolean inserted = false;
        if (entry == null) {
            CacheEntry created = new CacheEntry(clock.incrementAndGet());
            entry = parsed.putIfAbsent(expression, created);
            if (entry == null) {
                entry = created;
                inserted = true;
            }
        } else {
            entry.lastUse = clock.incrementAndGet();
        }
        Parsed result;
        try {
            result = entry.get(expression);
        } catch (RuntimeException | Error e) {
            // a string that does not parse is not cached, so the entry is left for no one, and it evicts no
            // entry of a string that did parse
            parsed.remove(expression, entry);
            throw e;
        }
        if (inserted) {
            evictBeyondSize();
        }
        return result;
    }

    /**
     * Evicts the least recently used entries beyond the size. The scan is linear, but it only follows a parse
     * of a string that was not cached, which costs more, and it does not hold up a lookup.
     */
    private void evictBeyondSize() {
        if (parsed.size() <= CACHE_SIZE) {
            return;
        }
        synchronized (evictionLock) {
            while (parsed.size() > CACHE_SIZE) {
                Map.Entry<String, CacheEntry> eldest = null;
                for (Map.Entry<String, CacheEntry> candidate : parsed.entrySet()) {
                    if (eldest == null || candidate.getValue().lastUse < eldest.getValue().lastUse) {
                        eldest = candidate;
                    }
                }
                if (eldest == null) {
                    return;
                }
                parsed.remove(eldest.getKey(), eldest.getValue());
            }
        }
    }

    int cachedExpressions() {
        return parsed.size();
    }

    boolean isCached(String expression) {
        return parsed.containsKey(expression);
    }

    private static List<ELMethodExecutor> loadExecutors() {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = InterpretingELExpressionParser.class.getClassLoader();
        }
        return SoftServiceLoader.load(ELMethodExecutor.class, classLoader).collectAll();
    }

    /**
     * A method expression references a method, so an eval-expression computing a value cannot be one.
     */
    private static void requireMethodReference(String expression, ELNode node) {
        ELNode unwrapped = node instanceof ELNode.Eval eval ? eval.expression() : node;
        if (unwrapped instanceof ELNode.Identifier
            || unwrapped instanceof ELNode.Property
            || unwrapped instanceof ELNode.Method) {
            return;
        }
        throw new ELException("The expression '" + expression
            + "' is not a method expression, it does not reference a method");
    }

    /**
     * A parsed expression, with its evaluators when they can be shared.
     *
     * @param node The syntax tree
     * @param root The evaluators compiled from it, {@code null} when the expression binds functions
     */
    private record Parsed(ELNode node, ELInterpreter.@Nullable Evaluator root) {
    }

    /**
     * An entry of the cache, parsing its string the first time it is asked for it.
     */
    private final class CacheEntry {

        private volatile long lastUse;
        private final AtomicReference<@Nullable Parsed> value = new AtomicReference<>();

        private CacheEntry(long lastUse) {
            this.lastUse = lastUse;
        }

        private Parsed get(String expression) {
            Parsed result = value.get();
            if (result == null) {
                synchronized (this) {
                    result = value.get();
                    if (result == null) {
                        result = doParse(expression);
                        value.set(result);
                    }
                }
            }
            return result;
        }

        private Parsed doParse(String expression) {
            ELNode node = ELParser.parse(expression, options);
            // an expression without functions evaluates the same way under every context, so its evaluators
            // are compiled once and shared by the expressions created from the string
            return new Parsed(node, ELInterpreter.containsFunction(node) ? null
                : ELInterpreter.of(null, node, executors).compile(node));
        }
    }
}

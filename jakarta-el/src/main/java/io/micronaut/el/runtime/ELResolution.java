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
package io.micronaut.el.runtime;

import io.micronaut.core.annotation.Internal;
import io.micronaut.el.CompiledELContext;
import io.micronaut.el.ELExecutors;
import io.micronaut.el.ELMethod;
import io.micronaut.el.ELBeanProvider;
import io.micronaut.el.ELSandbox;
import io.micronaut.el.resolver.ELMethodDiagnostics;
import org.jspecify.annotations.Nullable;
import jakarta.el.ELClass;
import jakarta.el.ELContext;
import jakarta.el.ELException;
import jakarta.el.ELResolver;
import jakarta.el.ImportHandler;
import jakarta.el.LambdaExpression;
import jakarta.el.MethodExpression;
import jakarta.el.MethodNotFoundException;
import jakarta.el.PropertyNotFoundException;
import jakarta.el.PropertyNotWritableException;
import jakarta.el.ValueExpression;
import jakarta.el.VariableMapper;

import java.util.List;
import java.util.Map;


/**
 * The resolution of identifiers, properties and methods described in the sections 1.5 and 1.6 of the
 * Jakarta Expression Language specification.
 *
 * <p>This class is invoked by the expressions generated at compilation time, it is not part of the public
 * API of the module.</p>
 *
 * @author Denis Stepanov
 * @since 1.0
 */
@Internal
public final class ELResolution {

    private ELResolution() {
    }

    /**
     * Evaluates an identifier as described in the section 1.5.1 of the specification.
     *
     * @param context The context
     * @param name    The identifier
     * @return The value of the identifier
     */
    @Nullable
    public static Object resolveIdentifier(ELContext context, String name) {
        return resolveIdentifier(context, name, false);
    }

    /**
     * @param context   The context
     * @param name      The identifier
     * @param sandboxed Whether the identifier belongs to an expression parsed at runtime, whose static imports
     *                  are read reflectively under its sandbox
     * @return The value of the identifier
     */
    @Nullable
    static Object resolveIdentifier(ELContext context, String name, boolean sandboxed) {
        if (context instanceof CompiledELContext compiled) {
            // the bean of the context, unless a lambda argument or a variable shadows it, which resolveBean checks
            Object bean = compiled.resolveBean(name);
            if (bean != null) {
                return bean;
            }
        }
        if (context.isLambdaArgument(name)) {
            return context.getLambdaArgument(name);
        }
        VariableMapper variableMapper = context.getVariableMapper();
        if (variableMapper != null) {
            ValueExpression expression = variableMapper.resolveVariable(name);
            if (expression != null) {
                return expression.getValue(context);
            }
        }
        context.setPropertyResolved(false);
        Object value = context.getELResolver().getValue(context, null, name);
        if (context.isPropertyResolved()) {
            return value;
        }
        return resolveImport(context, name, sandboxed);
    }

    /**
     * The last step of the section 1.5.1: the static field or the class the imports of the context name.
     *
     * @param context   The context
     * @param name      The identifier
     * @param sandboxed Whether the field of a static import is read under the sandbox
     * @return The value of the static field, or the class
     */
    @Nullable
    private static Object resolveImport(ELContext context, String name, boolean sandboxed) {
        ImportHandler importHandler = context.getImportHandler();
        if (importHandler != null) {
            Class<?> staticFieldClass = importHandler.resolveStatic(name);
            if (staticFieldClass != null) {
                // the field of a static import is read reflectively
                return sandboxed
                    ? ELSandboxedResolution.getValue(context, new ELClass(staticFieldClass), name)
                    : getValueRequired(context, new ELClass(staticFieldClass), name);
            }
            Class<?> resolvedClass = importHandler.resolveClass(name);
            if (resolvedClass != null) {
                if (sandboxed) {
                    // the class an identifier names is the base of every static member and constructor reached
                    // from it: a denied one is not handed to the expression at all
                    ELSandboxedResolution.checkAccess(ELSandbox.of(context), new ELClass(resolvedClass));
                }
                return new ELClass(resolvedClass);
            }
        }
        throw new PropertyNotFoundException("Cannot resolve the identifier '" + name + "'");
    }

    /**
     * Evaluates an identifier the compiler knows to be a declared variable: the steps of the section 1.5.1 of
     * the specification that can denote a variable, a lambda argument of an enclosing scope, the variable mapper
     * and the resolvers, without the static imports, which the compiler resolves itself.
     *
     * @param context The context
     * @param name    The identifier
     * @return The value of the variable
     */
    @Nullable
    public static Object resolveVariable(ELContext context, String name) {
        if (context instanceof CompiledELContext compiled) {
            // the bean name resolver of the context would return it, unless a lambda argument or a variable
            // shadows it, which resolveBean checks; a null bean takes the full path, which yields null too
            Object bean = compiled.resolveBean(name);
            if (bean != null) {
                return bean;
            }
        }
        if (context.isLambdaArgument(name)) {
            return context.getLambdaArgument(name);
        }
        VariableMapper variableMapper = context.getVariableMapper();
        if (variableMapper != null) {
            ValueExpression expression = variableMapper.resolveVariable(name);
            if (expression != null) {
                return expression.getValue(context);
            }
        }
        context.setPropertyResolved(false);
        Object value = context.getELResolver().getValue(context, null, name);
        if (context.isPropertyResolved()) {
            return value;
        }
        throw new PropertyNotFoundException("Cannot resolve the variable '" + name + "'");
    }

    /**
     * Reads the value of a key of a map, as the {@code jakarta.el.MapELResolver} does for a base the compiler
     * knows to be a map; a null base or key is null, section 1.6 of the specification.
     *
     * @param map The map
     * @param key The key
     * @return The value
     */
    @Nullable
    public static Object mapValue(@Nullable Map<?, ?> map, @Nullable Object key) {
        return map == null || key == null ? null : map.get(key);
    }

    /**
     * Reads an element of a list, as the {@code jakarta.el.ListELResolver} does for a base the compiler knows
     * to be a list: the index is coerced to an integer, an index out of the bounds of the list reads as null,
     * and so does a null base or index, section 1.6 of the specification.
     *
     * @param list  The list
     * @param index The index
     * @return The element
     */
    @Nullable
    public static Object listElement(@Nullable List<?> list, @Nullable Object index) {
        if (list == null || index == null) {
            return null;
        }
        Number number = ELSupport.coerceToNumber(index, int.class);
        int position = number == null ? 0 : number.intValue();
        return position < 0 || position >= list.size() ? null : list.get(position);
    }

    /**
     * Assigns a value to an identifier, as used by the assignment operator.
     *
     * @param context The context
     * @param name    The identifier
     * @param value   The value
     */
    public static void setIdentifier(ELContext context, String name, @Nullable Object value) {
        if (context.isLambdaArgument(name)) {
            throw new PropertyNotWritableException("The lambda parameter '" + name + "' is not writable");
        }
        VariableMapper variableMapper = context.getVariableMapper();
        if (variableMapper != null) {
            ValueExpression expression = variableMapper.resolveVariable(name);
            if (expression != null) {
                expression.setValue(context, value);
                return;
            }
        }
        context.setPropertyResolved(false);
        context.getELResolver().setValue(context, null, name, value);
        if (!context.isPropertyResolved()) {
            throw new PropertyNotFoundException("Cannot resolve the identifier '" + name + "'");
        }
    }

    /**
     * @param context The context
     * @param name    The identifier
     * @return The type of the identifier
     */
    @Nullable
    public static Class<?> getIdentifierType(ELContext context, String name) {
        VariableMapper variableMapper = context.getVariableMapper();
        if (variableMapper != null) {
            ValueExpression expression = variableMapper.resolveVariable(name);
            if (expression != null) {
                return expression.getType(context);
            }
        }
        context.setPropertyResolved(false);
        Class<?> type = context.getELResolver().getType(context, null, name);
        if (context.isPropertyResolved()) {
            return type;
        }
        throw new PropertyNotFoundException("Cannot resolve the identifier '" + name + "'");
    }

    /**
     * @param context The context
     * @param name    The identifier
     * @return True if the identifier is read only
     */
    public static boolean isIdentifierReadOnly(ELContext context, String name) {
        if (context.isLambdaArgument(name)) {
            return true;
        }
        VariableMapper variableMapper = context.getVariableMapper();
        if (variableMapper != null) {
            ValueExpression expression = variableMapper.resolveVariable(name);
            if (expression != null) {
                return expression.isReadOnly(context);
            }
        }
        context.setPropertyResolved(false);
        boolean readOnly = context.getELResolver().isReadOnly(context, null, name);
        if (context.isPropertyResolved()) {
            return readOnly;
        }
        throw new PropertyNotFoundException("Cannot resolve the identifier '" + name + "'");
    }

    /**
     * Resolves a property of a base object, returning {@code null} when the base or the property is
     * {@code null} as described for the {@code getValue} evaluation of the section 1.6 of the specification.
     *
     * @param context  The context
     * @param base     The base object
     * @param property The property
     * @return The resolved value
     */
    @Nullable
    public static Object getValue(ELContext context, @Nullable Object base, @Nullable Object property) {
        if (base == null || property == null) {
            return null;
        }
        return getValueRequired(context, base, property);
    }

    /**
     * Evaluates a property or method continuation only when its base is non-null. Section 1.6 evaluates the
     * base first and returns {@code null} without evaluating the property or parameters when the base is null.
     * Generated expressions use this helper so statically resolved, direct member accesses retain that order
     * without falling back to reflective resolution.
     *
     * @param context The context
     * @param base    The evaluated base
     * @param access  The compiled continuation, receiving the non-null base
     * @return The result, or {@code null} for a null base
     */
    @Nullable
    public static Object access(ELContext context,
                                @Nullable Object base,
                                ELLambdaBody.Unary access) {
        return base == null ? null : access.evaluate(context, base);
    }

    /**
     * Evaluates an lvalue continuation after requiring its base. Assigning an lvalue with a null base fails
     * before its property or assigned value is evaluated.
     *
     * @param context The context
     * @param base    The evaluated base
     * @param access  The compiled continuation
     * @return The continuation result
     */
    @Nullable
    public static Object accessRequired(ELContext context,
                                        @Nullable Object base,
                                        ELLambdaBody.Unary access) {
        if (base == null) {
            throw propertyNotFound(null, null);
        }
        return access.evaluate(context, base);
    }

    /**
     * Requires the evaluated base of an lvalue to be non-null before its property or value is evaluated.
     *
     * @param base The evaluated base
     */
    public static void requireBase(@Nullable Object base) {
        if (base == null) {
            throw propertyNotFound(null, null);
        }
    }

    /**
     * Resolves a property of a base object, failing when the base or the property is {@code null}.
     *
     * @param context  The context
     * @param base     The base object
     * @param property The property
     * @return The resolved value
     */
    @Nullable
    public static Object getValueRequired(ELContext context, @Nullable Object base, @Nullable Object property) {
        if (base == null || property == null) {
            throw propertyNotFound(base, property);
        }
        context.setPropertyResolved(false);
        Object value = context.getELResolver().getValue(context, base, property);
        if (context.isPropertyResolved()) {
            return value;
        }
        throw propertyNotFound(base, property);
    }

    /**
     * Assigns a value to a property of a base object.
     *
     * @param context  The context
     * @param base     The base object
     * @param property The property
     * @param value    The value to assign
     */
    public static void setValue(ELContext context,
                                @Nullable Object base,
                                @Nullable Object property,
                                @Nullable Object value) {
        if (base == null || property == null) {
            throw propertyNotFound(base, property);
        }
        ELResolver resolver = context.getELResolver();
        // the value is coerced to the type of the property before it is assigned, as the reference
        // implementations do: the resolvers of the specification store what they are given
        context.setPropertyResolved(false);
        Class<?> type = resolver.getType(context, base, property);
        Object coerced = context.isPropertyResolved() ? coerceAssigned(context, value, type) : value;
        context.setPropertyResolved(false);
        try {
            resolver.setValue(context, base, property, coerced);
        } catch (IllegalArgumentException | ClassCastException e) {
            throw new ELException(e);
        }
        if (!context.isPropertyResolved()) {
            throw propertyNotFound(base, property);
        }
    }

    /**
     * Coerces a value assigned to a property to the type of the property, as the reference implementations do
     * before they hand it to {@code ELResolver.setValue}.
     *
     * @param context The context
     * @param value   The assigned value
     * @param type    The type of the property, {@code null} when the resolver does not know it, as for a read
     *                only property
     * @return The value to assign
     */
    @Nullable
    static Object coerceAssigned(ELContext context, @Nullable Object value, @Nullable Class<?> type) {
        if (type == null) {
            return value;
        }
        // the converters of the context are consulted once per assignment, for a value of the type as well, as
        // the earlier releases and the reference implementations do: a converter may well trim a string into a
        // string. The resolver then stores what it is given
        try {
            return ELSupport.coerceToType(context, value, type);
        } catch (ELException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ELException(e);
        }
    }

    /**
     * @param context  The context
     * @param base     The base object
     * @param property The property
     * @return The type of the property
     */
    @Nullable
    public static Class<?> getType(ELContext context, @Nullable Object base, @Nullable Object property) {
        if (base == null || property == null) {
            throw propertyNotFound(base, property);
        }
        context.setPropertyResolved(false);
        Class<?> type = context.getELResolver().getType(context, base, property);
        if (context.isPropertyResolved()) {
            return type;
        }
        throw propertyNotFound(base, property);
    }

    /**
     * @param context  The context
     * @param base     The base object
     * @param property The property
     * @return True if the property is read only
     */
    public static boolean isReadOnly(ELContext context, @Nullable Object base, @Nullable Object property) {
        if (base == null || property == null) {
            throw propertyNotFound(base, property);
        }
        context.setPropertyResolved(false);
        boolean readOnly = context.getELResolver().isReadOnly(context, base, property);
        if (context.isPropertyResolved()) {
            return readOnly;
        }
        throw propertyNotFound(base, property);
    }

    /**
     * Assigns a value to an identifier and returns the assigned value, as described in the section 1.13 of
     * the specification.
     *
     * @param context The context
     * @param name    The identifier
     * @param value   The value
     * @return The assigned value
     */
    @Nullable
    public static Object assignIdentifier(ELContext context, String name, @Nullable Object value) {
        setIdentifier(context, name, value);
        return value;
    }

    /**
     * Assigns a value to a property and returns the assigned value, as described in the section 1.13 of the
     * specification.
     *
     * @param context  The context
     * @param base     The base object
     * @param property The property
     * @param value    The value
     * @return The assigned value
     */
    @Nullable
    public static Object assignProperty(ELContext context,
                                        @Nullable Object base,
                                        @Nullable Object property,
                                        @Nullable Object value) {
        setValue(context, base, property, value);
        return value;
    }

    /**
     * Invokes a method expression resolved from a single identifier, as described in the section 1.5.4 of
     * the specification.
     *
     * @param context   The context
     * @param target    The resolved identifier
     * @param arguments The arguments
     * @return The result of the invocation
     */
    @Nullable
    public static Object invokeMethodExpression(ELContext context,
                                                @Nullable Object target,
                                                Object @Nullable [] arguments) {
        if (target instanceof MethodExpression methodExpression) {
            return methodExpression.invoke(context, arguments);
        }
        if (target instanceof LambdaExpression lambdaExpression) {
            return lambdaExpression.invoke(context, arguments == null ? new Object[0] : arguments);
        }
        throw new MethodNotFoundException("The identifier does not evaluate to a method expression");
    }

    /**
     * Invokes a method of a base object as described in the section 1.6 of the specification.
     *
     * @param context   The context
     * @param base      The base object
     * @param method    The method name
     * @param arguments The arguments
     * @return The result of the invocation
     */
    @Nullable
    public static Object invoke(ELContext context,
                                @Nullable Object base,
                                @Nullable Object method,
                                Object... arguments) {
        if (base == null) {
            return null;
        }
        if (method == null) {
            // a method named by an expression that evaluates to null cannot be resolved, rather than evaluating the
            // invocation to null: the same exception as for a method expression
            throw nullMethodName(base);
        }
        if (base instanceof LambdaExpression lambda && "invoke".equals(method)) {
            return lambda.invoke(context, arguments);
        }
        context.setPropertyResolved(false);
        Object result = context.getELResolver().invoke(context, base, method, null, arguments);
        if (context.isPropertyResolved()) {
            return result;
        }
        throw ELMethodDiagnostics.notFound(context, base, method, arguments);
    }

    /**
     * Invokes a method of a base object with the parameter types provided when the expression was created,
     * which is how the section 1.6 of the specification resolves an overloaded method.
     *
     * @param context    The context
     * @param base       The base object
     * @param method     The method name
     * @param paramTypes The parameter types provided at parse time, can be {@code null}
     * @param params     The arguments
     * @return The result of the invocation
     */
    @Nullable
    public static Object invokeWithParamTypes(ELContext context,
                                              @Nullable Object base,
                                              @Nullable Object method,
                                              Class<?> @Nullable [] paramTypes,
                                              Object @Nullable [] params) {
        if (base == null) {
            throw propertyNotFound(null, method);
        }
        if (method == null) {
            throw nullMethodName(base);
        }
        Object[] arguments = params == null ? new Object[0] : params;
        if (base instanceof LambdaExpression lambda && "invoke".equals(method)) {
            return lambda.invoke(context, arguments);
        }
        context.setPropertyResolved(false);
        Object result = context.getELResolver().invoke(context, base, method, paramTypes, arguments);
        if (context.isPropertyResolved()) {
            return result;
        }
        // the chain declined, so the method is described by an executor of the classpath rather than found
        // reflectively here: a contributor describes its own types, and the interpreter-reflection module
        // describes anything, when it is present
        ELMethod resolved = ELExecutors.resolve(context, base, method, ELArguments.of(paramTypes), arguments);
        if (resolved == null) {
            throw ELMethodDiagnostics.notFound(context, base, method, arguments);
        }
        return resolved.invoke(context, base, arguments);
    }

    /**
     * Invokes the result of a function expression as described in the section 1.5.2 of the specification,
     * which covers the invocation of lambda expressions returning lambda expressions.
     *
     * @param context   The context
     * @param target    The evaluated function name
     * @param arguments The arguments
     * @return The result of the invocation
     */
    @Nullable
    public static Object invokeCallable(ELContext context,
                                        @Nullable Object target,
                                        Object... arguments) {
        if (target instanceof LambdaExpression lambda) {
            return lambda.invoke(context, arguments);
        }
        if (target instanceof ELClass elClass) {
            return newInstance(context, elClass, arguments);
        }
        throw new MethodNotFoundException("The expression does not evaluate to an invocable value: " + target);
    }

    /**
     * Resolves an identifier used as a function, reporting a missing identifier as a missing function.
     *
     * @param context The context
     * @param name    The identifier
     * @return The callable value
     */
    @Nullable
    public static Object resolveCallableIdentifier(ELContext context, String name) {
        try {
            return resolveIdentifier(context, name);
        } catch (PropertyNotFoundException e) {
            throw new MethodNotFoundException("Cannot resolve the function '" + name + "'", e);
        }
    }

    /**
     * Invokes the constructor of an imported class as described in the section 1.24.3 of the specification.
     *
     * @param context   The context
     * @param elClass   The class
     * @param arguments The arguments
     * @return The new instance
     */
    public static Object newInstance(ELContext context,
                                     ELClass elClass,
                                     Object... arguments) {
        context.setPropertyResolved(false);
        Object result = context.getELResolver().invoke(context, elClass, "<init>", null, arguments);
        if (context.isPropertyResolved()) {
            return result;
        }
        throw new MethodNotFoundException("Cannot find a constructor of " + elClass.getKlass().getName()
            + " accepting " + arguments.length + " argument(s)");
    }

    /**
     * @param context The context
     * @param base    The base object
     * @param method  The method name
     * @return The static method or field reference of an imported class
     */
    @Nullable
    public static Object resolveStaticMember(ELContext context,
                                             ELClass base,
                                             String method) {
        return getValueRequired(context, base, method);
    }

    /**
     * The instance a function declared on a bean is invoked on: the one registered in the context under its
     * type, or the one the {@link ELBeanProvider} registered in the context returns.
     *
     * @param context The context
     * @param type    The type declaring the function
     * @param <T>     The type declaring the function
     * @return The instance
     */
    public static <T> T functionProvider(ELContext context, Class<T> type) {
        Object registered = context.getContext(type);
        if (registered != null) {
            return type.cast(registered);
        }
        Object provider = context.getContext(ELBeanProvider.class);
        if (provider instanceof ELBeanProvider beanProvider) {
            T instance = beanProvider.get(type);
            if (instance != null) {
                return instance;
            }
        }
        throw new ELException("No instance of " + type.getName() + " is available to the functions it declares."
            + " Register one with ELContext.putContext(" + type.getName().replace('$', '.') + ".class, instance), or a"
            + " provider with ELContext.putContext(ELBeanProvider.class, provider)");
    }

    /**
     * The exception for a method invoked by a name that evaluates to {@code null}, in a value expression and in a
     * method expression alike: the property naming the method cannot be resolved.
     *
     * @param base The base object
     * @return The exception
     */
    public static PropertyNotFoundException nullMethodName(Object base) {
        return new PropertyNotFoundException("Cannot invoke a method whose name is null on an instance of "
            + (base instanceof ELClass elClass ? elClass.getKlass() : base.getClass()).getName());
    }

    static PropertyNotFoundException propertyNotFound(@Nullable Object base, @Nullable Object property) {
        if (base == null) {
            return new PropertyNotFoundException("Cannot resolve the property '" + property + "' of a null base object");
        }
        return new PropertyNotFoundException("Cannot resolve the property '" + property + "' of "
            + base.getClass().getName());
    }
}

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

import io.micronaut.el.CompiledELContext;
import jakarta.el.MethodExpression;
import jakarta.el.ValueExpression;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * An interpreted expression serialized by a version that did not serialize the parser limits keeps the same
 * {@code serialVersionUID}, so it deserializes without them; it is then parsed again with the defaults, which are
 * the limits it was created with.
 *
 * <p>Java serialization leaves a field the stream does not carry at its default, {@code null}. The tests
 * deserialize an expression and clear the field, which is the state such a stream leaves the expression in. The
 * interpreter is the only one to parse an expression again once deserialized, so these have no generated
 * counterpart: a compiled expression is not parsed at runtime.</p>
 */
class InterpretedExpressionSerializationTest {

    private final InterpretingELExpressionParser parser = new InterpretingELExpressionParser();

    @Test
    void aValueExpressionWithoutItsLimitsIsParsedWithTheDefaults() throws Exception {
        CompiledELContext context = new CompiledELContext().setBean("bean", "hello");
        ValueExpression expression = parser.createValueExpression(context, "${bean.length() + 1}", Object.class);
        InterpretedValueExpression restored = withoutOptions(
            unwrap(roundTrip(expression), InterpretedValueExpression.class));

        assertEquals((Object) 6L, restored.getValue(context));
    }

    @Test
    void aMethodExpressionWithoutItsLimitsIsParsedWithTheDefaults() throws Exception {
        CompiledELContext context = new CompiledELContext().setBean("bean", "hello");
        MethodExpression expression = parser.createMethodExpression(context, "${bean.toUpperCase}", Object.class,
            new Class<?>[0]);
        InterpretedMethodExpression restored = withoutOptions(
            unwrap(roundTrip(expression), InterpretedMethodExpression.class));

        assertEquals("HELLO", restored.invoke(context, new Object[0]));
    }

    private static <T> T unwrap(Object expression, Class<T> type) throws Exception {
        if (type.isInstance(expression)) {
            return type.cast(expression);
        }
        // an expression bound to the variables of its creation context delegates to the interpreted one
        for (Class<?> c = expression.getClass(); c != null; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (type.isAssignableFrom(field.getType()) || field.getType().isAssignableFrom(type)) {
                    field.setAccessible(true);
                    Object value = field.get(expression);
                    if (type.isInstance(value)) {
                        return type.cast(value);
                    }
                }
            }
        }
        throw new AssertionError("Not an expression of " + type + ": " + expression.getClass());
    }

    private static <T> T withoutOptions(T expression) throws Exception {
        Field options = expression.getClass().getDeclaredField("options");
        options.setAccessible(true);
        options.set(expression, null);
        return expression;
    }

    private static Object roundTrip(Object value) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return in.readObject();
        }
    }
}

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

import io.micronaut.core.annotation.Introspected;
import io.micronaut.el.CompiledELContext;
import io.micronaut.el.CompiledExpressionFactory;
import io.micronaut.el.ELSandbox;
import jakarta.el.ELContext;
import jakarta.el.ELResolver;
import jakarta.el.ExpressionFactory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The converter of the context runs once per assignment, for an introspected bean property and for an array
 * element alike: the caller of {@code ELResolver.setValue} converts the value, and the resolver stores it. The
 * generated counterparts are {@code io.micronaut.el.test.AssignmentConversionExpressions}, with the same text.
 */
class AssignmentConversionTest {

    private final ExpressionFactory factory = new CompiledExpressionFactory(List.of(),
        new InterpretingELExpressionParser());

    @Test
    void anIntrospectedPropertyIsConvertedOncePerAssignment() {
        ConversionCounter counter = new ConversionCounter();
        CompiledELContext context = context().setBean("counter", counter);

        assertEquals((Object) 6, value(context, "${counter.count = 5; counter.count}"));
        assertEquals(6, counter.getCount());
    }

    @Test
    void anElementConvertedToNullIsStoredAsNull() {
        String[] names = {"a", "b"};
        CompiledELContext context = context().setBean("names", names);

        assertNull(value(context, "${names[0] = 5; names[0]}"));
        assertNull(names[0]);
    }

    @Test
    void aValueOfThePropertyTypeIsStillConvertedOnce() {
        ConversionCounter counter = new ConversionCounter();
        TrimmingConverter converter = new TrimmingConverter();
        CompiledELContext context = new CompiledELContext(converter).setBean("counter", counter);
        context.putContext(ELSandbox.class, ELSandbox.UNRESTRICTED);

        assertEquals("x", value(context, "${counter.name = ' x '; counter.name}"));
        assertEquals("x", counter.getName());
        assertEquals(1, converter.conversions);
    }

    private Object value(ELContext context, String expression) {
        return factory.createValueExpression(context, expression, Object.class).getValue(context);
    }

    private static CompiledELContext context() {
        CompiledELContext context = new CompiledELContext(new CountingConverter());
        // the sandbox is a policy of the interpreted path, not a difference of conversion
        context.putContext(ELSandbox.class, ELSandbox.UNRESTRICTED);
        return context;
    }

    /**
     * A bean whose property an assignment sets through its bean introspection.
     */
    @Introspected
    public static class ConversionCounter {

        private int count;
        private String name;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public int getCount() {
            return count;
        }

        public void setCount(int count) {
            this.count = count;
        }
    }

    /**
     * A converter that is not idempotent: an int is incremented every time it is converted, and a string is null
     * the first time and {@code "again"} afterwards, so that a value converted twice is seen.
     */
    static final class CountingConverter extends ELResolver {

        private int stringConversions;

        @Override
        @SuppressWarnings("unchecked")
        public <T> T convertToType(ELContext context, Object value, Class<T> type) {
            if ((type == int.class || type == Integer.class) && value instanceof Number number) {
                context.setPropertyResolved(true);
                return (T) Integer.valueOf(number.intValue() + 1);
            }
            if (type == String.class && value != null) {
                context.setPropertyResolved(true);
                return stringConversions++ == 0 ? null : (T) "again";
            }
            return null;
        }

        @Override
        public Object getValue(ELContext context, Object base, Object property) {
            return null;
        }

        @Override
        public Class<?> getType(ELContext context, Object base, Object property) {
            return null;
        }

        @Override
        public void setValue(ELContext context, Object base, Object property, Object value) {
            // reads and writes are left to the other resolvers
        }

        @Override
        public boolean isReadOnly(ELContext context, Object base, Object property) {
            return false;
        }

        @Override
        public Class<?> getCommonPropertyType(ELContext context, Object base) {
            return null;
        }
    }

    /**
     * A converter that trims a string into a string: it must run for a value already of the type of the property, and
     * once, which it counts, since trimming twice gives the same string.
     */
    static final class TrimmingConverter extends ELResolver {

        private int conversions;

        @Override
        @SuppressWarnings("unchecked")
        public <T> T convertToType(ELContext context, Object value, Class<T> type) {
            if (type == String.class && value instanceof String string) {
                context.setPropertyResolved(true);
                conversions++;
                return (T) string.trim();
            }
            return null;
        }

        @Override
        public Object getValue(ELContext context, Object base, Object property) {
            return null;
        }

        @Override
        public Class<?> getType(ELContext context, Object base, Object property) {
            return null;
        }

        @Override
        public void setValue(ELContext context, Object base, Object property, Object value) {
            // reads and writes are left to the other resolvers
        }

        @Override
        public boolean isReadOnly(ELContext context, Object base, Object property) {
            return false;
        }

        @Override
        public Class<?> getCommonPropertyType(ELContext context, Object base) {
            return null;
        }
    }
}

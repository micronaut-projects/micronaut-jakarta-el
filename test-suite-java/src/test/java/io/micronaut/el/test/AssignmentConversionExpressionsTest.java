package io.micronaut.el.test;

import io.micronaut.el.CompiledELContext;
import jakarta.el.ELContext;
import jakarta.el.ELResolver;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Asserts what {@code AssignmentConversionTest} asserts for the interpreted expressions: the converter of the
 * context runs once per assignment, for an introspected bean property and for an array element alike.
 */
class AssignmentConversionExpressionsTest {

    @Test
    void anIntrospectedPropertyIsConvertedOncePerAssignment() {
        ConversionCounter counter = new ConversionCounter();
        CompiledELContext context = new CompiledELContext(new CountingConverter()).setBean("counter", counter);

        assertEquals((Object) 6, AssignmentConversionExpressions$ELExpressions.ASSIGN_INTROSPECTED_PROPERTY.getValue(context));
        assertEquals(6, counter.getCount());
    }

    @Test
    void anElementConvertedToNullIsStoredAsNull() {
        String[] names = {"a", "b"};
        CompiledELContext context = new CompiledELContext(new CountingConverter()).setBean("names", names);

        assertNull(AssignmentConversionExpressions$ELExpressions.ASSIGN_NULL_CONVERTED_ELEMENT.getValue(context));
        assertNull(names[0]);
    }

    @Test
    void aValueOfThePropertyTypeIsStillConvertedOnce() {
        ConversionCounter counter = new ConversionCounter();
        TrimmingConverter converter = new TrimmingConverter();
        CompiledELContext context = new CompiledELContext(converter).setBean("counter", counter);

        assertEquals("x", AssignmentConversionExpressions$ELExpressions.ASSIGN_SAME_TYPE_CONVERTED.getValue(context));
        assertEquals("x", counter.getName());
        assertEquals(1, converter.conversions);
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

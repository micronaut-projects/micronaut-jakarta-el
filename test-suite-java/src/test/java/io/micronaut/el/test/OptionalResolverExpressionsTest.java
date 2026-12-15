package io.micronaut.el.test;

import io.micronaut.el.CompiledELContext;
import jakarta.el.ELContext;
import jakarta.el.ELResolver;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static io.micronaut.el.test.OptionalResolverExpressions$ELExpressions.OPTIONAL_LABEL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Asserts what {@code OptionalResolverTest} asserts for the interpreted expression of the same text.
 */
class OptionalResolverExpressionsTest {

    private final Optional<Map<String, String>> opt = Optional.of(Map.of("label", "contained"));

    @Test
    void aResolverOfTheApplicationResolvesThePropertyOfTheOptionalFirst() {
        CompiledELContext context = new CompiledELContext(new WrapperLabelResolver()).setBean("opt", opt);

        assertEquals("wrapper", OPTIONAL_LABEL.getValue(context));
    }

    @Test
    void otherwiseThePropertyIsTheOneOfTheValue() {
        assertEquals("contained", OPTIONAL_LABEL.getValue(new CompiledELContext().setBean("opt", opt)));
        assertNull(OPTIONAL_LABEL.getValue(new CompiledELContext().setBean("opt", Optional.empty())));
    }

    /**
     * A resolver of the application that resolves the property {@code label} of an {@link Optional} itself.
     */
    static final class WrapperLabelResolver extends ELResolver {

        @Override
        public Object getValue(ELContext context, Object base, Object property) {
            if (base instanceof Optional<?> && "label".equals(property)) {
                context.setPropertyResolved(base, property);
                return "wrapper";
            }
            return null;
        }

        @Override
        public Class<?> getType(ELContext context, Object base, Object property) {
            return null;
        }

        @Override
        public void setValue(ELContext context, Object base, Object property, Object value) {
            // read only
        }

        @Override
        public boolean isReadOnly(ELContext context, Object base, Object property) {
            return true;
        }

        @Override
        public Class<?> getCommonPropertyType(ELContext context, Object base) {
            return null;
        }
    }
}

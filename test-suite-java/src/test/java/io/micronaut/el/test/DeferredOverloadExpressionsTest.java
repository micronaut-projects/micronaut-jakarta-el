package io.micronaut.el.test;

import io.micronaut.el.CompiledELContext;
import jakarta.el.ELContext;
import jakarta.el.ELException;
import jakarta.el.MethodNotFoundException;
import jakarta.el.ValueExpression;
import org.junit.jupiter.api.Test;

import static io.micronaut.el.test.DeferredOverloadExpressions$ELExpressions.MISSING_METHOD;
import static io.micronaut.el.test.DeferredOverloadExpressions$ELExpressions.ONE_BOOK;
import static io.micronaut.el.test.DeferredOverloadExpressions$ELExpressions.OVER_NULL;
import static io.micronaut.el.test.DeferredOverloadExpressions$ELExpressions.OVER_TITLE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Asserts the overload each deferred selection makes at runtime, or how it fails, as
 * {@code DeferredOverloadInterpretedTest} asserts it for the interpreted expressions.
 */
class DeferredOverloadExpressionsTest {

    private final ELContext context = new CompiledELContext().setBean("book", new DeferredOverloadBook());

    @Test
    void aDeferredSelectionIsMadeAtRuntime() {
        assertThrows(MethodNotFoundException.class, () -> value(OVER_NULL));
        assertEquals("string", value(OVER_TITLE));
        assertThrows(ELException.class, () -> value(ONE_BOOK));
        assertThrows(MethodNotFoundException.class, () -> value(MISSING_METHOD));
    }

    private Object value(ValueExpression expression) {
        return expression.getValue(context);
    }
}

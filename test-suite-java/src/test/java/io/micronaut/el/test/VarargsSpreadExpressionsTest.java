package io.micronaut.el.test;

import io.micronaut.el.CompiledELContext;
import jakarta.el.ELContext;
import jakarta.el.ValueExpression;
import org.junit.jupiter.api.Test;

import static io.micronaut.el.test.VarargsSpreadExpressions$ELExpressions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The compile-time generated expressions that spread an array into a variable arity parameter. Every expression
 * here has an interpreted counterpart with the same text and result in
 * {@code io.micronaut.el.interpreter.VarargsSpreadInterpretedTest}.
 */
class VarargsSpreadExpressionsTest {

    private final ELContext context = new CompiledELContext()
        .setBean("bean", new VarargsSpreadBean())
        .setBean("strings", new String[]{"a", "b"})
        .setBean("objects", new Object[]{"a", "b"})
        .setBean("numbers", new int[]{1, 2})
        .setBean("matrix", new String[][]{{"a"}, {"b", "c"}})
        .setBean("grid", new int[][]{{1}, {2, 3}});

    private Object value(ValueExpression expression) {
        return expression.getValue(context);
    }

    @Test
    void anInstanceMethodSpreadsTheArray() {
        assertEquals("2:java.lang.String", value(INSTANCE_SUBTYPE_ARRAY));
        assertEquals("a-b", value(INSTANCE_JOIN));
    }

    @Test
    void aStaticMethodSpreadsTheArray() {
        assertEquals("2:java.lang.String", value(STATIC_THROUGH_CLASS));
        assertEquals("2:java.lang.String", value(STATIC_THROUGH_INSTANCE));
    }

    @Test
    void aStaticallyImportedMethodSpreadsTheArray() {
        assertEquals("2:java.lang.String", value(STATIC_IMPORT));
    }

    @Test
    void anArrayOfTheParameterTypeIsSpreadAndAPrimitiveArrayIsPacked() {
        assertEquals("2:java.lang.String", value(SAME_TYPE_ARRAY));
        assertEquals("1:int[]", value(PRIMITIVE_ARRAY));
    }

    @Test
    void anArrayOfMoreDimensionsIsSpreadAsAnArrayOfObjects() {
        assertEquals("2:java.lang.String[]", value(NESTED_ARRAY));
        assertEquals("2:int[]", value(NESTED_PRIMITIVE_ARRAY));
    }

    @Test
    void anArrayParameterIsNotTheParameterOfItsComponent() {
        assertEquals("int[2]", value(ARRAY_OVERLOAD));
        assertEquals("int", value(PRIMITIVE_OVERLOAD));
    }

    @Test
    void theSingleArgumentIsPackedByItsRuntimeValue() {
        assertEquals("1:null", value(NULL_ARRAY_ARGUMENT));
        assertEquals("2:java.lang.String", value(OBJECT_HOLDING_ARRAY));
    }
}

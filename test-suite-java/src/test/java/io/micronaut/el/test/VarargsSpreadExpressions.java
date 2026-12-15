package io.micronaut.el.test;

import io.micronaut.el.annotation.ELEnvironment;
import io.micronaut.el.annotation.ELExpression;
import io.micronaut.el.annotation.ELVariable;

/**
 * An array passed as the single argument of a variable arity parameter {@code T...}, to which it is assignable,
 * is the array of the parameter, not its one element: section 1.2.1.2 of the specification follows section
 * 15.12.2 of the JLS, where such an invocation is applicable in the first phase. Every kind of invocation spreads
 * it alike. The interpreted counterparts, with the same text and results, are in
 * {@code io.micronaut.el.interpreter.VarargsSpreadInterpretedTest}.
 *
 * <p>Unlike {@code RuntimeVarargsSpreadExpressions}, whose receivers are undeclared and resolved at runtime, the
 * receiver here is declared, so the compiler selects the instance and static methods statically; the JDK static
 * method, the function and the constructor that both would share are only in {@code RuntimeVarargsSpreadExpressions}.</p>
 */
@ELEnvironment(
    variables = {
        @ELVariable(name = "bean", type = VarargsSpreadBean.class),
        @ELVariable(name = "strings", type = String[].class),
        @ELVariable(name = "objects", type = Object[].class),
        @ELVariable(name = "numbers", type = int[].class),
        @ELVariable(name = "matrix", type = String[][].class),
        @ELVariable(name = "grid", type = int[][].class)
    },
    imports = VarargsSpreadBean.class,
    staticImports = VarargsSpreadFunctions.class
)
// an instance method, alone and after a fixed parameter
@ELExpression(value = "${bean.argumentType(strings)}", expectedType = Object.class, name = "instanceSubtypeArray")
@ELExpression(value = "${bean.join('-', strings)}", expectedType = Object.class, name = "instanceJoin")
// a static method, through its class and through an instance
@ELExpression(value = "${VarargsSpreadBean.staticCount(strings)}", expectedType = Object.class, name = "staticThroughClass")
@ELExpression(value = "${bean.staticCount(strings)}", expectedType = Object.class, name = "staticThroughInstance")
// a statically imported method
@ELExpression(value = "${count(strings)}", expectedType = Object.class, name = "staticImport")
// an array of the very type of the parameter, and one of a primitive component, which is not assignable to Object[]
@ELExpression(value = "${bean.argumentType(objects)}", expectedType = Object.class, name = "sameTypeArray")
@ELExpression(value = "${bean.argumentType(numbers)}", expectedType = Object.class, name = "primitiveArray")
// an array of more dimensions is an array of arrays, which are objects, so it is spread like any Object[]
@ELExpression(value = "${bean.argumentType(matrix)}", expectedType = Object.class, name = "nestedArray")
@ELExpression(value = "${bean.argumentType(grid)}", expectedType = Object.class, name = "nestedPrimitiveArray")
// an int and an int[] are different parameter types, though both are named after int
@ELExpression(value = "${bean.shape(numbers)}", expectedType = Object.class, name = "arrayOverload")
@ELExpression(value = "${bean.shape(7)}", expectedType = Object.class, name = "primitiveOverload")
// a null array is the single element of the variable arity array, and an object holding an array is the array
@ELExpression(value = "${bean.describe(bean.noStrings)}", expectedType = Object.class, name = "nullArrayArgument")
@ELExpression(value = "${bean.describe(bean.hiddenStrings)}", expectedType = Object.class, name = "objectHoldingArray")
public final class VarargsSpreadExpressions {

    private VarargsSpreadExpressions() {
    }
}

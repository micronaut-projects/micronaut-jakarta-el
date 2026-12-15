package io.micronaut.el.test;

import io.micronaut.el.annotation.ELEnvironment;
import io.micronaut.el.annotation.ELExpression;
import io.micronaut.el.annotation.ELFunctions;
import io.micronaut.el.annotation.ELVariable;

/**
 * The compile-time counterparts of {@code io.micronaut.el.interpreter.CompilerRegressionInterpretedTest}: the
 * same expressions, with the same results, evaluated both ways. Each is a defect the compiler had.
 */
@ELEnvironment(
    variables = @ELVariable(name = "probe", type = CompilerRegressionProbe.class),
    imports = CompilerRegressionResource.class,
    staticImports = CompilerRegressionFunctions.class,
    functions = {
        @ELFunctions(value = CompilerRegressionFunctions.class, prefix = "fn"),
        @ELFunctions(value = CompilerRegressionGenericFunctions.class, prefix = "gen")
    }
)
// the operands of ?:, && and || that are not taken are not evaluated
@ELExpression(value = "${probe.flag ? probe.hit('t').trim() : probe.hit('f').trim()}", expectedType = Object.class, name = "shortTernary")
@ELExpression(value = "${false && probe.hit('a').length() > 0}", expectedType = Object.class, name = "shortAnd")
@ELExpression(value = "${true || probe.yes('c')}", expectedType = Object.class, name = "shortOr")
@ELExpression(value = "${empty probe.tags ? probe.hit('e') : probe.hit('n')}", expectedType = Object.class, name = "shortEmpty")
@ELExpression(value = "${probe.title += (probe.flag ? '' : probe.hit('never'))}", expectedType = Object.class, name = "shortNested")
// an argument is evaluated once
@ELExpression(value = "${probe.takeString(probe.hit('arg'))}", expectedType = Object.class, name = "argumentOnce")
// the operands are evaluated from left to right
@ELExpression(value = "${fn:hitS('x') += probe.hit('y')}", expectedType = Object.class, name = "orderConcat")
@ELExpression(value = "${[fn:hitS('x'), probe.hit('y')]}", expectedType = Object.class, name = "orderList")
@ELExpression(value = "${fn:hitS('x') == probe.hit('y')}", expectedType = Object.class, name = "orderEqual")
// a primitive property read through a null base is null, not zero or false
@ELExpression(value = "${probe.nullBean.pages == 0}", expectedType = Object.class, name = "nullPrimitiveEqual")
@ELExpression(value = "${probe.nullBean.pages < 1}", expectedType = Object.class, name = "nullPrimitiveLess")
@ELExpression(value = "${probe.nullBean.pages <= 0}", expectedType = Object.class, name = "nullPrimitiveLessOrEqual")
@ELExpression(value = "${probe.nullBean.flag == false}", expectedType = Object.class, name = "nullPrimitiveBoolean")
// two null primitives are equal, so each is less and greater than or equal to the other
@ELExpression(value = "${probe.nullBean.pages <= probe.nullBean.pages}", expectedType = Object.class, name = "nullPrimitivesLessOrEqual")
@ELExpression(value = "${probe.nullBean.pages >= probe.nullBean.pages}", expectedType = Object.class, name = "nullPrimitivesGreaterOrEqual")
@ELExpression(value = "${probe.nullBean.pages < probe.nullBean.pages}", expectedType = Object.class, name = "nullPrimitivesLess")
@ELExpression(value = "${probe.nullBean.pages == probe.nullBean.pages}", expectedType = Object.class, name = "nullPrimitivesEqual")
@ELExpression(value = "${probe.probes.stream().filter(p -> p.nullBean.pages == 0).count()}", expectedType = Object.class, name = "nullPrimitiveInLambda")
@ELExpression(value = "${-probe.nullBean.pages}", expectedType = Object.class, name = "nullPrimitiveNegated")
@ELExpression(value = "${probe.nullBean.pages + 1}", expectedType = Object.class, name = "nullPrimitiveAdded")
// a single argument of a variable arity method
@ELExpression(value = "${probe.join(probe.title)}", expectedType = Object.class, name = "varargsSingle")
@ELExpression(value = "${probe.join(probe.codes)}", expectedType = Object.class, name = "varargsArray")
@ELExpression(value = "${fn:vs('a')}", expectedType = Object.class, name = "functionVarargsSingle")
// an identifier referenced only where it is not evaluated is not resolved
@ELExpression(value = "${true || (undefinedVar.a == undefinedVar.b)}", expectedType = Object.class, name = "undefinedNotResolved")
// a lambda parameter holding a '$'
@ELExpression(value = "${probe.tags.stream().map($x -> $x).toList()}", expectedType = Object.class, name = "dollarParameter")
// a static method invoked through an instance
@ELExpression(value = "${probe.stat()}", expectedType = Object.class, name = "staticThroughInstance")
@ELExpression(value = "${probe.title.valueOf(5)}", expectedType = Object.class, name = "staticOverloadThroughInstance")
// a void function evaluates to null
@ELExpression(value = "${fn:nothing()}", expectedType = Object.class, name = "voidFunction")
// arguments the runtime coercion accepts
@ELExpression(value = "${fn:cmp(probe.pages)}", expectedType = Object.class, name = "intToComparable")
@ELExpression(value = "${fn:cmp(probe.number)}", expectedType = Object.class, name = "numberToComparable")
@ELExpression(value = "${fn:ser(probe.flag)}", expectedType = Object.class, name = "booleanToSerializable")
@ELExpression(value = "${fn:cmp(probe.charSequence)}", expectedType = Object.class, name = "charSequenceToComparable")
@ELExpression(value = "${fn:list(probe.charSequence)}", expectedType = Object.class, name = "charSequenceToList")
@ELExpression(value = "${cmp(probe.number)}", expectedType = Object.class, name = "importedStaticCoercion")
@ELExpression(value = "${CompilerRegressionResource(probe.number).name}", expectedType = Object.class, name = "constructorCoercion")
// the property of an Optional is only typed at runtime, which selects the constructor taking it
@ELExpression(value = "${CompilerRegressionResource(probe.self.title).name}", expectedType = Object.class, name = "constructorOfOptionalProperty")
// a lambda returning null to a type variable
@ELExpression(value = "${probe.supply(() -> null)}", expectedType = Object.class, name = "supplierNull")
@ELExpression(value = "${probe.fn(x -> null)}", expectedType = Object.class, name = "functionNull")
// what a member throws is an ELException with the exception as its cause, a checked one included
@ELExpression(value = "${probe.boom()}", expectedType = Object.class, name = "memberThrows")
@ELExpression(value = "${probe.checked('ok')}", expectedType = Object.class, name = "checkedPasses")
@ELExpression(value = "${probe.checked('fail')}", expectedType = Object.class, name = "checkedThrows")
@ELExpression(value = "${fn:read('fail')}", expectedType = Object.class, name = "checkedFunctionThrows")
@ELExpression(value = "${CompilerRegressionResource('fail')}", expectedType = Object.class, name = "checkedConstructorThrows")
// the property and the method of an Optional are the ones of its value
@ELExpression(value = "${probe.optionalTitle.present}", expectedType = Object.class, name = "optionalProperty")
@ELExpression(value = "${probe.optionalTitle.length()}", expectedType = Object.class, name = "optionalMethod")
@ELExpression(value = "${probe.emptyTitle.length()}", expectedType = Object.class, name = "emptyOptionalMethod")
// a method named at runtime is first one of the Optional itself
@ELExpression(value = "${probe.optionalTitle['is' += 'Present']()}", expectedType = Object.class, name = "optionalComputedMethod")
@ELExpression(value = "${probe.emptyTitle['is' += 'Present']()}", expectedType = Object.class, name = "emptyOptionalComputedMethod")
@ELExpression(value = "${probe.optionalTitle['len' += 'gth']()}", expectedType = Object.class, name = "optionalComputedValueMethod")
// a static factory of Optional named at runtime is invoked through the instance, as when it is named in the text
@ELExpression(value = "${probe.optionalTitle['of' += 'Nullable']('x')}", expectedType = Object.class, name = "optionalComputedOfNullable")
@ELExpression(value = "${probe.optionalTitle['o' += 'f']('y')}", expectedType = Object.class, name = "optionalComputedOf")
@ELExpression(value = "${probe.optionalTitle['emp' += 'ty']()}", expectedType = Object.class, name = "optionalComputedEmpty")
@ELExpression(value = "${probe.optionalTitle.ofNullable('x')}", expectedType = Object.class, name = "optionalNamedOfNullable")
// a static method of a nested generic class invoked through an instance is named on the class
@ELExpression(value = "${probe.box.label('x')}", expectedType = Object.class, name = "nestedStaticThroughInstance")
// a function declared on a generic class is invoked on the class without its type variables
@ELExpression(value = "${gen:label('x')}", expectedType = Object.class, name = "genericClassFunction")
// a property the type does not declare compiles with a warning, and fails when evaluated
@ELExpression(value = "${probe.nope}", expectedType = Object.class, name = "missingProperty")
// a null argument selects the primitive overload
@ELExpression(value = "${probe.nullable(null)}", expectedType = Object.class, name = "nullArgumentOverload")
public final class CompilerRegressionExpressions {

    private CompilerRegressionExpressions() {
    }
}

package io.micronaut.el.test;

import io.micronaut.el.annotation.ELEnvironment;
import io.micronaut.el.annotation.ELExpression;
import io.micronaut.el.annotation.ELVariable;

/**
 * The compile-time counterparts of the assignments of {@code AssignmentConversionTest}, with the same text. The
 * variables are declared as objects, so that the assignments resolve at runtime, through the resolvers whose
 * conversion they check: an assignment converts its value once, whichever resolver stores it.
 */
@ELEnvironment(variables = {
    @ELVariable(name = "counter", type = Object.class),
    @ELVariable(name = "names", type = Object.class)
})
@ELExpression(value = "${counter.count = 5; counter.count}", name = "assignIntrospectedProperty")
@ELExpression(value = "${names[0] = 5; names[0]}", name = "assignNullConvertedElement")
@ELExpression(value = "${counter.name = ' x '; counter.name}", name = "assignSameTypeConverted")
public final class AssignmentConversionExpressions {

    private AssignmentConversionExpressions() {
    }
}

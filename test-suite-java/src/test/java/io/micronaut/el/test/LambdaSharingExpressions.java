package io.micronaut.el.test;

import io.micronaut.el.annotation.ELEnvironment;
import io.micronaut.el.annotation.ELExpression;
import io.micronaut.el.annotation.ELVariable;
import jakarta.el.LambdaExpression;

/**
 * The generated counterparts of {@code aSharedLambdaIsInvokedConcurrentlyWithTheContextOfEachEvaluation} and of the
 * shadowing case of {@code anEscapingLambdaKeepsTheVariablesOfTheExpressionCreatingIt}, both of
 * {@code io.micronaut.el.interpreter.InterpreterRegressionTest}, with the same text: a lambda expression created by
 * one expression is held by a variable and invoked by another, each evaluation with a context of its own, and a
 * lambda parameter shadows a variable of the same name.
 */
@ELEnvironment(variables = {
    @ELVariable(name = "f", type = LambdaExpression.class),
    @ELVariable(name = "i", type = Long.class),
    @ELVariable(name = "s", type = String.class)
})
@ELExpression(value = "${x -> x + 1}", name = "increment")
@ELExpression(value = "${f(i)}", name = "callShared")
@ELExpression(value = "${s -> s += 1}", name = "shadowing")
public final class LambdaSharingExpressions {

    private LambdaSharingExpressions() {
    }
}

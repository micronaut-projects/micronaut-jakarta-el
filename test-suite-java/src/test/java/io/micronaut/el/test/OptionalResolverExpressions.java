package io.micronaut.el.test;

import io.micronaut.el.annotation.ELEnvironment;
import io.micronaut.el.annotation.ELExpression;
import io.micronaut.el.annotation.ELVariable;

import java.util.Optional;

/**
 * A property of a statically typed {@link Optional} is resolved with the Optional as its base, so that a resolver of
 * the application before the OptionalELResolver of the specification resolves it on the wrapper, as when the
 * expression is interpreted; the interpreted counterpart is {@code io.micronaut.el.interpreter.OptionalResolverTest}.
 */
@ELEnvironment(variables = @ELVariable(name = "opt", type = Optional.class))
@ELExpression(value = "${opt.label}", expectedType = Object.class, name = "optionalLabel")
public final class OptionalResolverExpressions {

    private OptionalResolverExpressions() {
    }
}

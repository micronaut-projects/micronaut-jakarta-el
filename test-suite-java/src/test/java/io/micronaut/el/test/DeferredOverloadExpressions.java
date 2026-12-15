package io.micronaut.el.test;

import io.micronaut.el.annotation.ELEnvironment;
import io.micronaut.el.annotation.ELExpression;
import io.micronaut.el.annotation.ELVariable;

/**
 * The expressions of {@code CompilerRegressionProcessorTest.aMethodWhoseSelectionIsDeferredIsNotReportedAsUndeclared},
 * which compile with the selection deferred to runtime, or a warning for the method no type declares, evaluated.
 * The interpreted counterparts, with the same text and results, are in
 * {@code io.micronaut.el.interpreter.DeferredOverloadInterpretedTest}.
 */
@ELEnvironment(variables = @ELVariable(name = "book", type = DeferredOverloadBook.class))
@ELExpression(value = "${book.over(null)}", expectedType = Object.class, name = "overNull")
@ELExpression(value = "${book.over(book.title)}", expectedType = Object.class, name = "overTitle")
@ELExpression(value = "${book.one(book)}", expectedType = Object.class, name = "oneBook")
@ELExpression(value = "${book.missing(1)}", expectedType = Object.class, name = "missingMethod")
public final class DeferredOverloadExpressions {

    private DeferredOverloadExpressions() {
    }
}

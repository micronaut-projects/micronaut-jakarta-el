/*
 * Copyright 2017-2026 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.el.interpreter;

import io.micronaut.el.CompiledELContext;
import io.micronaut.el.CompiledExpressionFactory;
import io.micronaut.el.ELSandbox;
import jakarta.el.ELContext;
import jakarta.el.ELException;
import jakarta.el.ExpressionFactory;
import jakarta.el.MethodNotFoundException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The expressions of {@code CompilerRegressionProcessorTest.aMethodWhoseSelectionIsDeferredIsNotReportedAsUndeclared}
 * interpreted: the overload each one selects at runtime, or how it fails, which their generated counterparts in
 * {@code io.micronaut.el.test.DeferredOverloadExpressions} assert too.
 */
class DeferredOverloadInterpretedTest {

    private final ExpressionFactory factory = new CompiledExpressionFactory(List.of(),
        new InterpretingELExpressionParser());

    @Test
    void aDeferredSelectionIsMadeAtRuntime() {
        assertThrows(MethodNotFoundException.class, () -> value("${book.over(null)}"));
        assertEquals("string", value("${book.over(book.title)}"));
        assertThrows(ELException.class, () -> value("${book.one(book)}"));
        assertThrows(MethodNotFoundException.class, () -> value("${book.missing(1)}"));
    }

    private Object value(String expression) {
        CompiledELContext context = new CompiledELContext().setBean("book", new DeferredOverloadBook());
        // the sandbox is a policy of the interpreted path, not a difference of selection
        context.putContext(io.micronaut.el.ELSandbox.class, ELSandbox.UNRESTRICTED);
        ELContext own = context;
        return factory.createValueExpression(own, expression, Object.class).getValue(own);
    }
}

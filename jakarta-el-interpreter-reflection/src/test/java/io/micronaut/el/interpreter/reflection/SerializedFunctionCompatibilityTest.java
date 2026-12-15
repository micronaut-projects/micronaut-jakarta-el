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
package io.micronaut.el.interpreter.reflection;

import io.micronaut.el.CompiledELContext;
import io.micronaut.el.ELSandbox;
import io.micronaut.el.ELSandboxException;
import jakarta.el.ValueExpression;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.ObjectInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Interpreted expressions serialized by the 1.1 release, each holding a function of the {@code FunctionMapper}
 * that the reflective executor bound: {@code ${fn:abs(-3)}} mapped to {@code Math.abs(int)} and
 * {@code ${fn:spin()}} mapped to {@code Thread.onSpinWait()}. The streams were written by that release, so they
 * carry neither the parser limits nor the fields the methods dropped since; they are restored, parsed again with
 * the default limits, and their functions invoked under the sandbox of this release, which checks the class
 * declaring a function before it runs.
 *
 * <p>Only an interpreted expression holds a function bound at runtime, so there is no generated counterpart.</p>
 */
class SerializedFunctionCompatibilityTest {

    @Test
    void aFunctionOfAnAllowedClassIsRestoredAndInvoked() throws Exception {
        ValueExpression expression = read("abs-function-1.1.ser");

        assertEquals((Object) 3, expression.getValue(new CompiledELContext()));
    }

    @Test
    void aFunctionOfADeniedClassIsRestoredUnderTheSandbox() throws Exception {
        ValueExpression expression = read("spin-function-1.1.ser");

        assertThrows(ELSandboxException.class, () -> expression.getValue(new CompiledELContext()));
        CompiledELContext unrestricted = new CompiledELContext();
        unrestricted.putContext(ELSandbox.class, ELSandbox.UNRESTRICTED);
        assertNull(expression.getValue(unrestricted));
    }

    private static ValueExpression read(String name) throws Exception {
        try (InputStream stream = SerializedFunctionCompatibilityTest.class.getResourceAsStream(name)) {
            assertNotNull(stream, name);
            try (ObjectInputStream in = new ObjectInputStream(stream)) {
                return (ValueExpression) in.readObject();
            }
        }
    }
}

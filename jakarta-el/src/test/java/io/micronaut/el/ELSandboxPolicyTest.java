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
package io.micronaut.el;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ELSandboxPolicyTest {

    private final ELSandbox sandbox = ELSandbox.standard();

    @Test
    void aSubtypeOfADeniedTypeIsDeniedWhereverItImplementsIt() {
        // the check compares with the denied types rather than walking the interfaces of the class, so an
        // interface a superclass implements is found as surely as one the class names itself
        assertFalse(sandbox.allowsType(AbstractPath.class));
        assertFalse(sandbox.allowsType(ExtendsAbstractPath.class));
        assertFalse(sandbox.allowsType(SecureLoader.class));
        assertFalse(sandbox.allowsType(ExtendsAbstractPath[][].class));
        assertTrue(sandbox.allowsType(String.class));
        assertTrue(sandbox.allowsType(int[].class));
    }

    @Test
    void aClassImplementingAnInterfaceOfADeniedPackageIsDenied() throws Exception {
        // the platform MBean server is an unexported class whose only exported superclass is Object
        Class<?> mbeanServer = java.lang.management.ManagementFactory.getPlatformMBeanServer().getClass();
        assertFalse(mbeanServer.getModule().isExported(mbeanServer.getPackageName()));
        assertFalse(sandbox.allowsType(mbeanServer));
        // a class of the classpath, whose own package is allowed, is denied as the interface it implements
        assertFalse(sandbox.allowsType(DriverConnection.class));
        assertFalse(sandbox.allowsType(ScriptingEngine.class));
        assertFalse(sandbox.allowsType(ExtendsScriptingEngine.class));
        assertFalse(sandbox.allowsType(ScriptingEngine[].class));
        // and so is a subinterface of a denied interface declared outside the denied package
        assertFalse(sandbox.allowsType(ConnectionAlias.class));
    }

    @Test
    void theMarkerInterfacesOfADeniedPackageDoNotDenyTheirImplementations() {
        assertTrue(sandbox.allowsType(Value.class));
        assertTrue(sandbox.allowsType(Named.class));
        assertTrue(sandbox.allowsType(java.util.ArrayList.class));
        assertTrue(sandbox.allowsType(java.time.LocalDate.class));
        assertTrue(sandbox.allowsType(java.io.UncheckedIOException.class));
        assertTrue(sandbox.allowsType(Thread.State.class));
    }

    @Test
    void theFactoriesOfContextsAndExpressionsAreDenied() {
        assertFalse(sandbox.allowsType(jakarta.el.ELProcessor.class));
        assertFalse(sandbox.allowsType(jakarta.el.ELManager.class));
        assertFalse(sandbox.allowsType(jakarta.el.ExpressionFactory.class));
        assertFalse(sandbox.allowsType(Factory.class));
    }

    @Test
    void aMethodIsDeniedWithItsTypeOrByName() {
        // a method of a denied type is denied whatever its name
        assertFalse(sandbox.allowsMethod(SecureLoader.class, "toString"));
        // the methods reading or changing the global state of an allowed type are denied by name
        assertFalse(sandbox.allowsMethod(Integer.class, "getInteger"));
        assertFalse(sandbox.allowsMethod(java.util.Locale.class, "setDefault"));
        assertTrue(sandbox.allowsMethod(Integer.class, "valueOf"));
        assertTrue(sandbox.allowsMethod(java.util.Locale.class, "getDefault"));
    }

    @Test
    void aSandboxOfTypesAllowsTheMethodsOfTheTypesItAllows() {
        ELSandbox types = type -> type != Integer.class;

        assertTrue(types.allowsMethod(String.class, "length"));
        // the default allows every method of an allowed type, getInteger included
        assertTrue(types.allowsMethod(Long.class, "getLong"));
        assertFalse(types.allowsMethod(Integer.class, "valueOf"));
    }

    private abstract static class AbstractPath implements Path {
    }

    private abstract static class ExtendsAbstractPath extends AbstractPath {
    }

    private abstract static class DriverConnection implements java.sql.Connection {
    }

    private interface ConnectionAlias extends java.sql.Connection {
    }

    private abstract static class ScriptingEngine implements javax.script.ScriptEngine {
    }

    private abstract static class ExtendsScriptingEngine extends ScriptingEngine {
    }

    private abstract static class Factory extends jakarta.el.ExpressionFactory {
    }

    private static final class Value implements java.io.Serializable, java.io.Closeable, Comparable<Value> {
        @Override
        public void close() {
        }

        @Override
        public int compareTo(Value o) {
            return 0;
        }
    }

    private static final class Named implements java.security.Principal {
        @Override
        public String getName() {
            return "n";
        }
    }

    private static final class SecureLoader extends java.security.SecureClassLoader {
    }
}

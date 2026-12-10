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
package io.micronaut.el.runtime;

import jakarta.el.ELException;
import org.junit.jupiter.api.Test;

import java.beans.PropertyEditorManager;
import java.beans.PropertyEditorSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A property editor of the application that misses a class of its own fails the coercion to its type only: the
 * editors of the other types stay usable, unlike when the JavaBeans API itself is missing, which
 * {@link ELSupportWithoutDesktopTest} covers.
 *
 * <p>This is a contract of the runtime API with no expression, so it has no generated counterpart.</p>
 */
class ELSupportEditorLinkageTest {

    @Test
    void anEditorMissingAClassLeavesTheOtherEditorsUsable() {
        PropertyEditorManager.registerEditor(Broken.class, BrokenEditor.class);
        PropertyEditorManager.registerEditor(Working.class, WorkingEditor.class);
        try {
            assertThrows(ELException.class, () -> ELSupport.coerce("x", Broken.class));
            assertEquals("y", ELSupport.coerce("y", Working.class).value());
            // and again, once the broken editor failed
            assertThrows(ELException.class, () -> ELSupport.coerce("x", Broken.class));
            assertEquals("z", ELSupport.coerce("z", Working.class).value());
        } finally {
            PropertyEditorManager.registerEditor(Broken.class, null);
            PropertyEditorManager.registerEditor(Working.class, null);
        }
    }

    public static final class Broken {
    }

    public record Working(String value) {
    }

    public static final class BrokenEditor extends PropertyEditorSupport {
        @Override
        public void setAsText(String text) {
            throw new NoClassDefFoundError("com/example/MissingDependency");
        }
    }

    public static final class WorkingEditor extends PropertyEditorSupport {
        @Override
        public void setAsText(String text) {
            setValue(new Working(text));
        }
    }
}

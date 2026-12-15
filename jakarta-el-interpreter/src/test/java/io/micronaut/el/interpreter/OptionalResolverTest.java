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
import jakarta.el.ELContext;
import jakarta.el.ELResolver;
import jakarta.el.ExpressionFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * A property of an {@link Optional} is resolved with the Optional as its base, so that a resolver of the application
 * before the OptionalELResolver of the specification resolves it on the wrapper. The generated counterpart, with the
 * same text, is {@code io.micronaut.el.test.OptionalResolverExpressions}.
 */
class OptionalResolverTest {

    private final ExpressionFactory factory = new CompiledExpressionFactory(List.of(),
        new InterpretingELExpressionParser());
    private final Optional<Map<String, String>> opt = Optional.of(Map.of("label", "contained"));

    @Test
    void aResolverOfTheApplicationResolvesThePropertyOfTheOptionalFirst() {
        CompiledELContext context = new CompiledELContext(new WrapperLabelResolver()).setBean("opt", opt);

        assertEquals("wrapper", value(context));
    }

    @Test
    void otherwiseThePropertyIsTheOneOfTheValue() {
        assertEquals("contained", value(new CompiledELContext().setBean("opt", opt)));
        assertNull(value(new CompiledELContext().setBean("opt", Optional.empty())));
    }

    private Object value(ELContext context) {
        return factory.createValueExpression(context, "${opt.label}", Object.class).getValue(context);
    }

    /**
     * A resolver of the application that resolves the property {@code label} of an {@link Optional} itself.
     */
    static final class WrapperLabelResolver extends ELResolver {

        @Override
        public Object getValue(ELContext context, Object base, Object property) {
            if (base instanceof Optional<?> && "label".equals(property)) {
                context.setPropertyResolved(base, property);
                return "wrapper";
            }
            return null;
        }

        @Override
        public Class<?> getType(ELContext context, Object base, Object property) {
            return null;
        }

        @Override
        public void setValue(ELContext context, Object base, Object property, Object value) {
            // read only
        }

        @Override
        public boolean isReadOnly(ELContext context, Object base, Object property) {
            return true;
        }

        @Override
        public Class<?> getCommonPropertyType(ELContext context, Object base) {
            return null;
        }
    }
}

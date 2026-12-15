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

import io.micronaut.core.annotation.Internal;

/**
 * A method that knows the class declaring it, the one its invocation runs the code of. The interpreter checks the
 * class of a function a reflective executor bound against the sandbox through it, since a function is invoked
 * without a base object: the class is the one of the very method that runs, not one looked up again by name.
 *
 * @author Denis Stepanov
 * @since 1.2.0
 */
@Internal
public interface ELDeclaredMethod {

    /**
     * @return The class declaring the method that is invoked
     */
    Class<?> declaringType();
}

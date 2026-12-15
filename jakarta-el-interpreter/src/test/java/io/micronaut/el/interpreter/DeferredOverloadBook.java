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

/**
 * The book of the deferred overload selections of {@code CompilerRegressionProcessorTest}: overloads the static type
 * of an argument does not decide between, a method that takes no such argument, and no method of a name.
 */
public class DeferredOverloadBook {

    public String getTitle() {
        return "title";
    }

    public String over(Integer value) {
        return "integer";
    }

    public String over(String value) {
        return "string";
    }

    public String one(Number value) {
        return "number";
    }
}

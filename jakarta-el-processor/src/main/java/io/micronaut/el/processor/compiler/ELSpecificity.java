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
package io.micronaut.el.processor.compiler;

import io.micronaut.inject.ast.ClassElement;
import io.micronaut.inject.ast.MethodElement;
import io.micronaut.inject.ast.ParameterElement;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Orders two candidate methods by how specific their parameters are, which is how the compiler picks the
 * overload the section 1.6 of the specification asks for, and the section 15.12.2.5 of the Java Language
 * Specification defines.
 */
final class ELSpecificity {

    private ELSpecificity() {
    }

    // the specificity comparison of the section 15.12.2.5 of the JLS: one ordered sequence of tests
    @SuppressWarnings("java:S3776")
    static int compare(MethodElement first,
                                          MethodElement second,
                                          List<ClassElement> argumentTypes,
                                          boolean elSpecific) {
        int length = Math.max(Math.max(first.getParameters().length, second.getParameters().length), argumentTypes.size());
        int result = 0;
        for (int i = 0; i < length; i++) {
            ClassElement firstType = comparisonType(first, i);
            ClassElement secondType = comparisonType(second, i);
            if (sameBoxedType(firstType, secondType)) {
                continue;
            }
            int comparison = assignable(firstType, secondType) ? 1
                : assignable(secondType, firstType) ? -1
                : numericSpecificity(firstType, secondType,
                    i < argumentTypes.size() ? argumentTypes.get(i) : null, elSpecific);
            if (comparison == 0 || (result != 0 && result != comparison)) {
                return 0;
            }
            result = comparison;
        }
        return result;
    }

    /** Whether the first type is assignable to the second, a primitive compared as its wrapper. */
    private static boolean assignable(ClassElement first, ClassElement second) {
        if (first.isArray() || second.isArray()) {
            return ELTypeCompatibility.isAssignable(first, second);
        }
        if (first.isAssignable(second)) {
            return true;
        }
        if (first.isPrimitive() && !first.isArray()) {
            return second.getName().equals(Object.class.getName()) || ELTypeCompatibility.jdkAssignable(first, second);
        }
        return false;
    }

    static ClassElement comparisonType(MethodElement method, int index) {
        ParameterElement[] parameters = method.getParameters();
        if (method.isVarArgs() && index >= parameters.length - 1) {
            return parameters[parameters.length - 1].getType().fromArray();
        }
        return parameters[index].getType();
    }

    private static int numericSpecificity(ClassElement first,
                                          ClassElement second,
                                          @Nullable ClassElement argument,
                                          boolean elSpecific) {
        if (!elSpecific || argument == null || ELTypeCompatibility.numericRank(argument) < 0) {
            return 0;
        }
        boolean firstNumeric = !first.isArray()
            && (ELTypeCompatibility.numericRank(first) >= 0 || first.isAssignable(Number.class));
        boolean secondNumeric = !second.isArray()
            && (ELTypeCompatibility.numericRank(second) >= 0 || second.isAssignable(Number.class));
        return firstNumeric == secondNumeric ? 0 : firstNumeric ? 1 : -1;
    }

    static boolean sameBoxedType(ClassElement first, ClassElement second) {
        if (first.isArray() || second.isArray()) {
            // an array type is named after its component, and an array of a primitive is not boxed
            return ELTypeCompatibility.sameType(first, second);
        }
        return first.getName().equals(second.getName())
            || first.getName().equals(ELCompiler.wrapper(second.getName()))
            || ELCompiler.wrapper(first.getName()).equals(second.getName());
    }
}

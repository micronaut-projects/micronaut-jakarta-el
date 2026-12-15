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
import jakarta.el.LambdaExpression;
import org.jspecify.annotations.Nullable;

/**
 * Whether the static type of an argument fits a parameter: the same type, an assignable one, or one the coercion
 * of the section 1.23 of the specification converts, read from the model of the compiler and, for the types of
 * the platform, from their classes.
 */
final class ELTypeCompatibility {

    private ELTypeCompatibility() {
    }

    /**
     * An argument whose static type cannot be coerced to the parameter, section 1.23 of the specification, is
     * an error: the invocation would fail on every evaluation.
     */
    static void requireCoercible(@Nullable ClassElement argument, ClassElement parameter, MethodElement method, int index) {
        if (argument == null || isCoercible(argument, parameter) || mayBeInstance(argument, parameter)) {
            return;
        }
        throw new ELCompilationException("The argument " + (index + 1) + " of "
            + method.getDeclaringType().getName() + "." + method.getName() + " is a " + argument.getName()
            + ", which cannot be coerced to the declared " + parameter.getName()
            + ". Pass a compatible value, or change the signature of the method.");
    }

    /**
     * Whether a value of the type can be coerced to the parameter type: assignable, or one of the coercions of
     * the section 1.23. A string coerces to almost anything, including through a {@code PropertyEditor}, so a
     * string argument is never rejected.
     */
    static boolean isCoercible(ClassElement argument, ClassElement parameter) {
        if (parameter.isArray()) {
            // a variable arity parameter, or an array the runtime coercion of the section 1.23.6 fills
            return true;
        }
        if (isDirectlyCoercible(argument, parameter)) {
            return true;
        }
        boolean argumentNumeric = isNumeric(argument);
        boolean parameterNumeric = isNumeric(parameter);
        if (argumentNumeric || parameterNumeric) {
            return argumentNumeric && parameterNumeric;
        }
        boolean argumentBoolean = isBooleanType(argument);
        boolean parameterBoolean = isBooleanType(parameter);
        if (argumentBoolean || parameterBoolean) {
            return argumentBoolean && parameterBoolean;
        }
        if (parameter.isEnum()) {
            // only a string, handled above, coerces to an enum
            return false;
        }
        // an unrelated reference type: the coercion of the section 1.23.10 requires an instance of the type, but
        // a lambda expression coerces to a functional interface
        return parameter.isInterface() && argument.isAssignable(LambdaExpression.class);
    }

    /**
     * Whether a value of the type is coerced without converting it: either type is unknown, the types are
     * assignable, or one of them is a string.
     */
    private static boolean isDirectlyCoercible(ClassElement argument, ClassElement parameter) {
        if (ELCompiler.isUnknown(parameter) || ELCompiler.isUnknown(argument)) {
            return true;
        }
        if (argument.isArray() || parameter.isArray()) {
            // an array type is named after its component, which says nothing of the array: an array is passed
            // as it is to a parameter of its own type or of a supertype of every array, and coerced to a string
            return sameType(argument, parameter) || isArrayAssignable(argument, parameter)
                || !parameter.isArray() && (parameter.getName().equals(String.class.getName())
                    || isArraySupertype(parameter.getName()));
        }
        return argument.getName().equals(parameter.getName())
            || argument.isAssignable(parameter.getName())
            || argument.getName().equals(String.class.getName())
            || parameter.getName().equals(String.class.getName())
            || parameter.isAssignable(argument.getName())
            || jdkAssignable(argument, parameter);
    }

    /** Whether the type is a number or a character, which the section 1.23.3 coerces between. */
    private static boolean isNumeric(ClassElement type) {
        return !type.isArray() && numericRank(type) >= 0 || type.isAssignable(Number.class)
            || type.getName().equals("char") || type.isAssignable(Character.class);
    }

    private static boolean isBooleanType(ClassElement type) {
        return !type.isArray() && (type.getName().equals("boolean") || type.isAssignable(Boolean.class));
    }

    /**
     * Whether a value of the static type of the argument may be an instance of the parameter type at runtime,
     * which the coercion of the section 1.23.10 then passes as it is: the static type of the argument is not
     * the type of the value. An interface and a class that is not final, or two interfaces, may well describe
     * the same instance; only two unrelated classes, or a final class and an interface it does not implement,
     * never do.
     */
    static boolean mayBeInstance(ClassElement argument, ClassElement parameter) {
        if (argument.isArray() || parameter.isArray()) {
            return false;
        }
        Class<?> argumentClass = jdkClass(argument.isPrimitive() ? ELCompiler.wrapper(argument.getName()) : argument.getName());
        Class<?> parameterClass = jdkClass(parameter.getName());
        if (argumentClass != null && parameterClass != null) {
            return parameterClass.isAssignableFrom(argumentClass) || argumentClass.isAssignableFrom(parameterClass)
                || parameterClass.isInterface() && !java.lang.reflect.Modifier.isFinal(argumentClass.getModifiers())
                || argumentClass.isInterface() && !java.lang.reflect.Modifier.isFinal(parameterClass.getModifiers());
        }
        if (argument.isPrimitive()) {
            return false;
        }
        if (parameter.isInterface()) {
            return !argument.isFinal() || argument.isAssignable(parameter.getName());
        }
        return argument.isInterface() && !parameter.isFinal();
    }

    /**
     * Whether a type of the platform, a primitive as its wrapper, is assignable to another type of the platform,
     * read from the classes themselves: the elements of a wrapper built from its class do not always report the
     * interfaces it implements, {@code Comparable} and {@code Serializable} among them.
     */
    static boolean jdkAssignable(ClassElement argument, ClassElement parameter) {
        if (argument.isArray() || parameter.isArray()) {
            return false;
        }
        Class<?> argumentClass = jdkClass(argument.isPrimitive() ? ELCompiler.wrapper(argument.getName()) : argument.getName());
        Class<?> parameterClass = jdkClass(parameter.getName());
        return argumentClass != null && parameterClass != null && !parameterClass.isPrimitive()
            && parameterClass.isAssignableFrom(argumentClass);
    }

    @Nullable
    static Class<?> jdkClass(String name) {
        if (!name.startsWith("java.")) {
            return null;
        }
        try {
            return Class.forName(name, false, ClassLoader.getPlatformClassLoader());
        } catch (ClassNotFoundException | LinkageError _) {
            return null;
        }
    }

    /**
     * @return Whether the types are the same, or a primitive and its wrapper
     */
    static boolean isSameOrBoxed(ClassElement type, ClassElement other) {
        if (type.isArray() || other.isArray()) {
            return sameType(type, other);
        }
        return type.getName().equals(other.getName())
            || other.isPrimitive() && ELCompiler.wrapper(other.getName()).equals(type.getName())
            || type.isPrimitive() && ELCompiler.wrapper(type.getName()).equals(other.getName());
    }

    /** Whether two types are the same, an array type being named after its component. */
    static boolean sameType(ClassElement first, ClassElement second) {
        return first.getName().equals(second.getName()) && first.isArray() == second.isArray()
            && first.getArrayDimensions() == second.getArrayDimensions();
    }

    /**
     * Whether an argument is itself the array a variable arity parameter takes, which is whether the array is
     * assignable to the parameter, as the runtime decides it: an array of more dimensions is an array of arrays,
     * and so an array of {@code Object}, {@code Cloneable} or {@code Serializable}.
     */
    static boolean isArrayArgument(ClassElement argument, ClassElement arrayParameter) {
        return isArrayAssignable(argument, arrayParameter);
    }

    /** Whether an array of the type is assignable to the array type of the parameter. */
    private static boolean isArrayAssignable(ClassElement argument, ClassElement arrayParameter) {
        if (!argument.isArray() || !arrayParameter.isArray()) {
            return false;
        }
        if (argument.getArrayDimensions() > arrayParameter.getArrayDimensions()) {
            return isArraySupertype(arrayParameter.getName());
        }
        if (argument.getArrayDimensions() != arrayParameter.getArrayDimensions()) {
            return false;
        }
        ClassElement component = argument.fromArray();
        ClassElement parameterComponent = arrayParameter.fromArray();
        if (component.getName().equals(parameterComponent.getName())) {
            return true;
        }
        // the array of a subtype is assignable to the array of its supertype, so it is the array the parameter takes,
        // for every kind of invocation: an instance or a static method, a function and a constructor alike
        return !component.isPrimitive() && !parameterComponent.isPrimitive()
            && (component.isAssignable(parameterComponent) || jdkAssignable(component, parameterComponent));
    }

    /** Whether the type, named without its dimensions, is a supertype of every array. */
    private static boolean isArraySupertype(String name) {
        return name.equals(Object.class.getName()) || name.equals(Cloneable.class.getName())
            || name.equals(java.io.Serializable.class.getName());
    }

    static boolean isAssignable(ClassElement argument, ClassElement parameter) {
        if (argument.isArray() || parameter.isArray()) {
            // an array type is named after its component, which the assignability of the elements compares
            return sameType(argument, parameter) || isArrayAssignable(argument, parameter)
                || argument.isArray() && !parameter.isArray() && isArraySupertype(parameter.getName());
        }
        return argument.isAssignable(parameter)
            || parameter.getName().equals(Object.class.getName())
            || (numericRank(argument) >= 0 && parameter.getName().equals(Number.class.getName()));
    }

    /**
     * @return The width of a numeric type, so that a wider parameter accepts a narrower argument, or -1
     */
    static int numericRank(ClassElement type) {
        if (type.isArray()) {
            return -1;
        }
        return switch (type.getName()) {
            case "byte", ELTypeNames.JAVA_LANG_BYTE -> 0;
            case "short", ELTypeNames.JAVA_LANG_SHORT -> 1;
            case "int", ELTypeNames.JAVA_LANG_INTEGER -> 2;
            case "long", ELTypeNames.JAVA_LANG_LONG -> 3;
            case "float", ELTypeNames.JAVA_LANG_FLOAT -> 4;
            case "double", ELTypeNames.JAVA_LANG_DOUBLE -> 5;
            default -> -1;
        };
    }
}

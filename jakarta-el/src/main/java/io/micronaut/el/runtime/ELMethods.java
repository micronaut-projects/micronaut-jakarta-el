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
import io.micronaut.core.reflect.ReflectionUtils;
import jakarta.el.ELContext;
import jakarta.el.ELException;
import jakarta.el.MethodNotFoundException;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * Selects the method a method expression refers to, as described in the section 1.6 of the Jakarta
 * Expression Language specification.
 *
 * <p>When the parameter types are provided at parse time they select the method on their own. Otherwise the
 * evaluated arguments are used: an exact match is preferred over an assignable one, an assignable one over a
 * coercible one, and a method with a fixed arity over a variable arity method. A tie makes the reference
 * ambiguous, which is an error.</p>
 *
 * @author Denis Stepanov
 * @since 1.0
 */
@Internal
public final class ELMethods {

    /**
     * The categories a candidate falls in, in the order the section 1.6 of the specification prefers them:
     * a method whose every parameter matches exactly is selected outright, and otherwise the best category
     * holding at least one candidate is reduced to its most specific member.
     */
    private static final int NO_MATCH = 0;
    private static final int EXACT = 1;
    private static final int ASSIGNABLE = 2;
    private static final int COERCIBLE = 3;
    private static final int VARIABLE_ARITY = 4;

    private ELMethods() {
    }

    /**
     * Prepares the arguments of a call for the declared parameters, as described in the section 1.23 of the
     * specification: every argument is coerced to its parameter type, and the arguments a variable arity
     * parameter takes are packed into an array of its component type.
     *
     * <p>A single array assignable to the variable arity parameter, a {@code String[]} for an {@code Object...}
     * as much as an {@code Object[]}, is passed through as the variable arity array itself rather than becoming
     * its single element: the section 1.2.1.2 of the specification defers to the section 15.12.2 of the Java
     * Language Specification, whose first phase finds the method applicable by subtyping with the array as its
     * last argument, without any variable arity invocation. This is the one implementation of that rule, so a
     * caller that dispatches directly prepares its arguments exactly as the reflective invocation does.</p>
     *
     * @param context        The context
     * @param name           The name of the method, for the error message
     * @param parameterTypes The declared parameter types
     * @param varArgs        Whether the last parameter is of variable arity
     * @param values         The evaluated arguments, can be {@code null}
     * @return The arguments to pass, one per declared parameter
     * @throws IllegalArgumentException when the number of arguments does not fit the parameters
     */
    // the coercion of the section 1.23 for every parameter, with the variable arity ones packed: one pass
    // over the arguments, whose branches are the cases the specification distinguishes
    @SuppressWarnings("java:S3776")
    public static Object[] coerceArguments(ELContext context,
                                           String name,
                                           Class<?>[] parameterTypes,
                                           boolean varArgs,
                                           Object @Nullable [] values) {
        Object[] parameters = new Object[parameterTypes.length];
        Object[] arguments = values == null ? new Object[0] : values;
        int count = arguments.length;
        int fixed = varArgs ? parameterTypes.length - 1 : parameterTypes.length;
        if (varArgs ? count < fixed : count != fixed) {
            throw new IllegalArgumentException("The method '" + name + "' expects "
                + (varArgs ? "at least " + fixed : fixed) + " argument(s) but " + count + " were provided");
        }
        for (int i = 0; i < fixed && i < count; i++) {
            parameters[i] = ELSupport.coerceToType(context, arguments[i], parameterTypes[i]);
        }
        if (varArgs) {
            Class<?> componentType = parameterTypes[fixed].getComponentType();
            if (count == parameterTypes.length && passesArray(arguments[fixed], parameterTypes[fixed])) {
                parameters[fixed] = arguments[fixed];
            } else {
                Object varargs = ELArray.newInstance(componentType, Math.max(0, count - fixed));
                for (int i = fixed; i < count; i++) {
                    ELArray.set(varargs, i - fixed, ELSupport.coerceToType(context, arguments[i], componentType));
                }
                parameters[fixed] = varargs;
            }
        }
        return parameters;
    }

    /**
     * Selects the method the section 1.6 of the specification prefers among the candidates of a name.
     *
     * <p>This is the one implementation of the selection rules: a caller that dispatches directly, without
     * reflection, describes its methods as {@link Candidate candidates} and gets the selected one back.</p>
     *
     * @param type       The type of the base object, or the class declaring a static method
     * @param name       The name of the method, for the error messages
     * @param candidates The methods of that name
     * @param paramTypes The parameter types provided at parse time, can be {@code null}
     * @param arguments  The evaluated arguments, can be {@code null}
     * @param isStatic   Whether to look for a static method
     * @param <T>        The type of the method the candidates stand for
     * @return The selected method
     * @throws MethodNotFoundException when no candidate accepts the arguments, or several are equally specific
     */
    public static <T> T select(Class<?> type,
                               String name,
                               List<Candidate<T>> candidates,
                               Class<?> @Nullable [] paramTypes,
                               Object @Nullable [] arguments,
                               boolean isStatic) {
        T selected = selectOrNull(type, name, candidates, paramTypes, arguments, isStatic);
        if (selected == null) {
            Object[] values = arguments == null ? new Object[0] : arguments;
            throw notFound(type, name, paramTypes == null ? values.length : paramTypes.length);
        }
        return selected;
    }

    /**
     * Selects the method as {@link #select} does, returning {@code null} rather than failing when no candidate
     * accepts the arguments, so that a caller describing only some of the methods of a type can leave the
     * others to the next executor. Several equally specific candidates still make the reference ambiguous.
     *
     * @param type       The type of the base object, or the class declaring a static method
     * @param name       The name of the method, for the error messages
     * @param candidates The methods of that name
     * @param paramTypes The parameter types provided at parse time, can be {@code null}
     * @param arguments  The evaluated arguments, can be {@code null}
     * @param isStatic   Whether to look for a static method
     * @param <T>        The type of the method the candidates stand for
     * @return The selected method, or {@code null} when no candidate accepts the arguments
     * @throws MethodNotFoundException when several candidates are equally specific
     */
    @Nullable
    public static <T> T selectOrNull(Class<?> type,
                                     String name,
                                     List<Candidate<T>> candidates,
                                     Class<?> @Nullable [] paramTypes,
                                     Object @Nullable [] arguments,
                                     boolean isStatic) {
        Object[] values = arguments == null ? new Object[0] : arguments;
        Class<?>[] matchingTypes = paramTypes == null ? typesOf(values) : paramTypes;
        List<Candidate<T>> assignable = new ArrayList<>(1);
        List<Candidate<T>> coercible = new ArrayList<>(1);
        List<Candidate<T>> variableArity = new ArrayList<>(1);
        for (Candidate<T> candidate : candidates) {
            if (isStatic && !candidate.isStatic()) {
                continue;
            }
            // a variable arity method whose last parameter takes the single array argument as it is applies by
            // subtyping in the first phase of the section 15.12.2 of the Java Language Specification, as a fixed
            // arity method, and is compared with the other candidates as one
            Candidate<T> applicable = spreadsArray(candidate, matchingTypes) ? candidate.fixedArity() : candidate;
            switch (match(applicable, matchingTypes, values)) {
                // a method whose every parameter matches exactly is the method, section 1.6
                case EXACT -> {
                    return candidate.value();
                }
                case ASSIGNABLE -> assignable.add(applicable);
                case COERCIBLE -> coercible.add(candidate);
                case VARIABLE_ARITY -> variableArity.add(candidate);
                default -> {
                    // the candidate does not accept the arguments
                }
            }
        }
        if (!assignable.isEmpty()) {
            return mostSpecific(type, name, assignable, matchingTypes, false);
        }
        if (!coercible.isEmpty()) {
            return mostSpecific(type, name, coercible, matchingTypes, true);
        }
        if (!variableArity.isEmpty()) {
            return mostSpecific(type, name, variableArity, matchingTypes, true);
        }
        return null;
    }

    /**
     * The category a candidate falls in for the given arguments, as the section 1.6 of the specification
     * classifies it: the worst of its parameters decides, and a variable arity method is only considered once
     * every fixed arity method has been ruled out.
     */
    // the category a candidate falls in, section 1.6: the worst of its parameters decides, so every
    // parameter is examined in one pass and the branches are the categories themselves
    @SuppressWarnings("java:S3776")
    private static int match(Candidate<?> candidate, Class<?>[] argumentTypes, Object[] values) {
        Class<?>[] parameterTypes = candidate.parameterTypes();
        int parameterCount = parameterTypes.length;
        int argumentCount = argumentTypes.length;
        if (argumentCount != parameterCount && !(candidate.varArgs() && argumentCount >= parameterCount - 1)) {
            return NO_MATCH;
        }
        boolean assignable = false;
        boolean coercible = false;
        boolean varArgs = false;
        for (int i = 0; i < parameterCount; i++) {
            if (i == parameterCount - 1 && candidate.varArgs()) {
                varArgs = true;
                Class<?> componentType = parameterTypes[i].getComponentType();
                for (int j = i; j < argumentCount; j++) {
                    if (!isAssignable(argumentTypes[j], componentType)
                        && !isCoercible(argumentTypes[j], argument(values, j), componentType)) {
                        return NO_MATCH;
                    }
                }
            } else if (parameterTypes[i].equals(argumentTypes[i])) {
                continue;
            } else if (isAssignable(argumentTypes[i], parameterTypes[i])) {
                assignable = true;
            } else if (isCoercible(argumentTypes[i], argument(values, i), parameterTypes[i])) {
                coercible = true;
            } else {
                return NO_MATCH;
            }
        }
        if (varArgs) {
            return VARIABLE_ARITY;
        }
        if (coercible) {
            return COERCIBLE;
        }
        return assignable ? ASSIGNABLE : EXACT;
    }

    /**
     * Reduces the candidates of one category to the most specific one, as the section 1.6 of the specification
     * and the section 15.12.2.5 of the Java Language Specification define it, leaving the reference ambiguous
     * when two candidates are equally specific.
     */
    private static <T> T mostSpecific(Class<?> type,
                                      String name,
                                      List<Candidate<T>> candidates,
                                      Class<?>[] argumentTypes,
                                      boolean elSpecific) {
        List<Candidate<T>> best = new ArrayList<>(1);
        for (Candidate<T> candidate : candidates) {
            boolean lessSpecific = false;
            Iterator<Candidate<T>> iterator = best.iterator();
            while (iterator.hasNext()) {
                int comparison = compareSpecificity(candidate, iterator.next(), argumentTypes, elSpecific);
                if (comparison > 0) {
                    iterator.remove();
                } else if (comparison < 0) {
                    lessSpecific = true;
                }
            }
            if (!lessSpecific) {
                best.add(candidate);
            }
        }
        if (best.size() > 1) {
            throw new MethodNotFoundException("The reference to the method '" + name + "' of " + type.getName()
                + " is ambiguous, " + best.size() + " methods match the arguments");
        }
        return best.get(0).value();
    }

    private static int compareSpecificity(Candidate<?> left,
                                          Candidate<?> right,
                                          Class<?>[] argumentTypes,
                                          boolean elSpecific) {
        Class<?>[] leftTypes = left.parameterTypes();
        Class<?>[] rightTypes = right.parameterTypes();
        Class<?>[] matching = argumentTypes;
        if (left.varArgs() || right.varArgs()) {
            int length = Math.max(Math.max(leftTypes.length, rightTypes.length), argumentTypes.length);
            leftTypes = spread(leftTypes, length, left.varArgs());
            rightTypes = spread(rightTypes, length, right.varArgs());
            if (length > argumentTypes.length) {
                matching = Arrays.copyOf(argumentTypes, length);
            }
        }
        if (leftTypes.length != rightTypes.length) {
            return 0;
        }
        int result = 0;
        boolean sameSignature = true;
        for (int i = 0; i < leftTypes.length; i++) {
            if (leftTypes[i] == rightTypes[i]) {
                continue;
            }
            sameSignature = false;
            int comparison = compareSpecificity(leftTypes[i], rightTypes[i], matching[i], elSpecific);
            if (comparison == 0 || (result != 0 && comparison == -result)) {
                return 0;
            }
            result = comparison;
        }
        if (sameSignature) {
            // the same method reached through two supertypes, or a bridge and the method it bridges to:
            // invoking either dispatches to the same implementation, so the reference is not ambiguous. The
            // one that is not a bridge is preferred, and otherwise the first one found is the method.
            int bridge = Boolean.compare(right.bridge(), left.bridge());
            return bridge == 0 ? 1 : bridge;
        }
        return result;
    }

    private static int compareSpecificity(Class<?> left, Class<?> right, @Nullable Class<?> argumentType,
                                          boolean elSpecific) {
        Class<?> boxedLeft = ReflectionUtils.getWrapperType(left);
        Class<?> boxedRight = ReflectionUtils.getWrapperType(right);
        if (boxedRight.isAssignableFrom(boxedLeft)) {
            return 1;
        }
        if (boxedLeft.isAssignableFrom(boxedRight)) {
            return -1;
        }
        // the coercions of the section 1.25 make unrelated types interchangeable, so a numeric argument
        // selects the numeric parameter rather than making the reference ambiguous
        if (elSpecific && argumentType != null && Number.class.isAssignableFrom(argumentType)) {
            boolean leftNumeric = Number.class.isAssignableFrom(boxedLeft);
            boolean rightNumeric = Number.class.isAssignableFrom(boxedRight);
            if (leftNumeric != rightNumeric) {
                return leftNumeric ? 1 : -1;
            }
        }
        return 0;
    }

    /**
     * The parameter types of a candidate as they compare against a call of the given arity, the variable
     * arity parameter repeated for every argument it takes.
     */
    private static Class<?>[] spread(Class<?>[] parameterTypes, int length, boolean varArgs) {
        if (!varArgs) {
            return parameterTypes;
        }
        Class<?>[] spread = new Class<?>[length];
        System.arraycopy(parameterTypes, 0, spread, 0, parameterTypes.length - 1);
        Class<?> componentType = parameterTypes[parameterTypes.length - 1].getComponentType();
        Arrays.fill(spread, parameterTypes.length - 1, length, componentType);
        return spread;
    }

    /**
     * Whether the single argument a variable arity parameter takes is an array assignable to the parameter, which
     * the first phase of the section 15.12.2 of the Java Language Specification passes as the array itself. A
     * {@code null} is not: the section 1.23 of the specification makes it the single element of the array.
     */
    private static boolean spreadsArray(Candidate<?> candidate, Class<?>[] argumentTypes) {
        Class<?>[] parameterTypes = candidate.parameterTypes();
        int last = parameterTypes.length - 1;
        return candidate.varArgs() && argumentTypes.length == parameterTypes.length
            && argumentTypes[last] != null && argumentTypes[last].isArray()
            && parameterTypes[last].isAssignableFrom(argumentTypes[last]);
    }

    /**
     * The variable arity parameter of a call whose single argument in its position is decided by its value, as
     * {@link #coerceArguments} decides it: an array assignable to the parameter is the array itself, and anything
     * else, a null included, is the single element of a new array. A compiled call uses this where the static type of
     * the argument may hold either, so that it packs the argument as an interpreted call does.
     *
     * @param context       The context
     * @param argument      The argument
     * @param parameterType The array type of the variable arity parameter
     * @return The array passed as the parameter
     * @since 1.2.0
     */
    public static Object varargsArgument(ELContext context, @Nullable Object argument, Class<?> parameterType) {
        if (argument != null && passesArray(argument, parameterType)) {
            return argument;
        }
        Class<?> componentType = parameterType.getComponentType();
        Object varargs = ELArray.newInstance(componentType, 1);
        ELArray.set(varargs, 0, ELSupport.coerceToType(context, argument, componentType));
        return varargs;
    }

    /**
     * Whether an argument is passed as the variable arity array itself, as {@link #spreadsArray} selects it.
     *
     * @param argument      The single argument of the variable arity parameter
     * @param parameterType The variable arity parameter, an array type
     * @return Whether the argument is an array assignable to the parameter
     */
    public static boolean passesArray(@Nullable Object argument, Class<?> parameterType) {
        return argument != null && argument.getClass().isArray() && parameterType.isInstance(argument);
    }

    private static Class<?>[] typesOf(Object[] values) {
        Class<?>[] types = new Class<?>[values.length];
        for (int i = 0; i < values.length; i++) {
            types[i] = values[i] == null ? null : values[i].getClass();
        }
        return types;
    }

    @Nullable
    private static Object argument(Object[] arguments, int index) {
        return index < arguments.length ? arguments[index] : null;
    }

    /**
     * Whether an argument of the given type can be passed as is, a null argument being assignable to
     * anything: the section 1.25 coerces it to the default value of a primitive.
     *
     * <p>Java would rule a primitive parameter out for a null and prefer the reference overload. Expressly
     * and the Jasper implementation both select the primitive one, so this does too: the differential fuzz
     * test holds the three to the same answer.</p>
     */
    private static boolean isAssignable(@Nullable Class<?> argumentType, Class<?> parameterType) {
        return argumentType == null
            || ReflectionUtils.getWrapperType(parameterType).isAssignableFrom(argumentType);
    }

    private static boolean isCoercible(@Nullable Class<?> argumentType,
                                       @Nullable Object argument,
                                       Class<?> parameterType) {
        return argumentType == null || argument != null && isCoercible(argument, parameterType);
    }

    /**
     * Whether the coercions of the section 1.25 of the specification can turn the argument into the parameter
     * type. The value decides, not only its type: {@code Boolean.valueOf(1)} has one candidate, not two,
     * because a number is not coercible to a boolean.
     */
    private static boolean isCoercible(@Nullable Object argument, Class<?> parameterType) {
        if (argument == null) {
            return true;
        }
        try {
            ELSupport.coerce(argument, parameterType);
            return true;
        } catch (ELException | IllegalArgumentException | ClassCastException | ArithmeticException _) {
            return false;
        }
    }

    /**
     * The failure reported when a type declares no method of the given name and arity.
     *
     * @param type  The type declaring the method
     * @param name  The name of the method
     * @param count The number of arguments
     * @return The failure
     */
    public static MethodNotFoundException notFound(Class<?> type, String name, int count) {
        return new MethodNotFoundException("Cannot find the method '" + name + "' of " + type.getName()
            + " accepting " + count + " argument(s)");
    }

    /**
     * Compares parameter types, treating a primitive and its wrapper as the same type.
     *
     * @param declared The declared parameter types
     * @param provided The parameter types to match
     * @return Whether every declared type matches its provided counterpart
     */
    public static boolean sameTypes(Class<?>[] declared, Class<?>[] provided) {
        if (declared.length != provided.length) {
            return false;
        }
        for (int i = 0; i < declared.length; i++) {
            if (declared[i] != provided[i] && ReflectionUtils.getWrapperType(declared[i]) != ReflectionUtils.getWrapperType(provided[i])) {
                return false;
            }
        }
        return true;
    }

    /**
     * A method the selection of the section 1.6 can choose between, with what the selection needs read once.
     *
     * <p>The selection is defined by the parameter types alone, so a candidate carries whatever the caller
     * wants back: the reflective resolvers select a {@code java.lang.reflect.Method}, while a registry of
     * directly dispatched methods selects its own descriptor.</p>
     *
     * @param value          The method this candidate stands for
     * @param parameterTypes Its parameter types
     * @param varArgs        Whether it is of variable arity
     * @param isStatic       Whether it is static
     * @param bridge         Whether it is a bridge method, which loses a tie against the method it bridges to
     * @param <T>            The type of the method the candidate stands for
     */
    // the parameter types are compared with Arrays.equals where it matters, never through the
    // record's own equals, which is identity for an array and is what these are indexed by
    @SuppressWarnings("java:S6218")
    public record Candidate<T>(T value, Class<?>[] parameterTypes, boolean varArgs, boolean isStatic,
                               boolean bridge) {

        /**
         * A candidate for a method that is neither of variable arity, nor static, nor a bridge.
         *
         * @param value          The method this candidate stands for
         * @param parameterTypes Its parameter types
         */
        public Candidate(T value, Class<?>[] parameterTypes) {
            this(value, parameterTypes, false, false, false);
        }

        /**
         * @return This candidate as a fixed arity method, whose last parameter takes an array as it is
         */
        Candidate<T> fixedArity() {
            return new Candidate<>(value, parameterTypes, false, isStatic, bridge);
        }
    }

}

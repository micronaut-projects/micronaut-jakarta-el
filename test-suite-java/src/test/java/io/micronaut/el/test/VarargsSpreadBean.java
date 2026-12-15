package io.micronaut.el.test;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * The instance methods with a variable arity parameter that an array argument is spread into, section 1.2.1.2 of
 * the specification and section 15.12.2 of the JLS. Kept identical to
 * {@code io.micronaut.el.interpreter.VarargsSpreadBean}.
 */
public class VarargsSpreadBean {

    public String argumentType(Object... values) {
        return values.length + ":" + values[0].getClass().getTypeName();
    }

    public String join(String separator, Object... parts) {
        return Arrays.stream(parts).map(String::valueOf).collect(Collectors.joining(separator));
    }

    // the single argument of a variable arity parameter is packed by its runtime value
    public String describe(Object... values) {
        if (values == null) {
            return "null array";
        }
        return values.length + ":" + (values[0] == null ? "null" : values[0].getClass().getTypeName());
    }

    public String[] getNoStrings() {
        return null;
    }

    public Object getHiddenStrings() {
        return new String[]{"a", "b"};
    }

    // overloads whose parameter types share the name of their component
    public String shape(int value) {
        return "int";
    }

    public String shape(int[] values) {
        return "int[" + values.length + "]";
    }

    public static String staticCount(Object... values) {
        return values.length + ":" + values[0].getClass().getTypeName();
    }
}

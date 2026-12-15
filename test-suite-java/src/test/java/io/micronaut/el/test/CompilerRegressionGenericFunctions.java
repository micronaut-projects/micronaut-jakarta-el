package io.micronaut.el.test;

/**
 * Functions declared on a generic class, which a static invocation names without its type variables.
 *
 * @param <T> A type variable of the class, unused by its static methods
 */
public final class CompilerRegressionGenericFunctions<T> {

    private CompilerRegressionGenericFunctions() {
    }

    public static String label(String value) {
        return "gen:" + value;
    }
}

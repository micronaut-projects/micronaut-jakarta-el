package io.micronaut.el.test;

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

package io.micronaut.el.test;

import io.micronaut.core.annotation.Introspected;

/**
 * A bean whose property an assignment sets through its bean introspection.
 */
@Introspected
public class ConversionCounter {

    private int count;
    private String name;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }
}

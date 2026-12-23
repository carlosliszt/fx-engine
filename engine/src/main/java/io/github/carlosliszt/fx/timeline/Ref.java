package io.github.carlosliszt.fx.timeline;

import lombok.Getter;
import lombok.experimental.Accessors;

import java.util.function.UnaryOperator;

/**
 * Valor compartilhado entre os passos da cena, visível no {@code /fx stats}.
 */
public final class Ref<T> {

    @Getter
    @Accessors(fluent = true)
    private final String name;
    private T value;

    public Ref(String name, T initial) {
        this.name = name;
        this.value = initial;
    }

    public T get() {
        return value;
    }

    public T getOr(T fallback) {
        return value != null ? value : fallback;
    }

    public void set(T value) {
        this.value = value;
    }

    public T update(UnaryOperator<T> change) {
        value = change.apply(value);
        return value;
    }

    public boolean isSet() {
        return value != null;
    }

    public void clear() {
        value = null;
    }

    @Override
    public String toString() {
        return name + "=" + value;
    }
}

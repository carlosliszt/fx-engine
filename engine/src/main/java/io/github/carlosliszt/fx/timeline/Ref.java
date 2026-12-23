package io.github.carlosliszt.fx.timeline;

import lombok.Getter;
import lombok.experimental.Accessors;

import java.util.function.UnaryOperator;

/**
 * Valor com nome guardado na cena, para os passos da linha do tempo trocarem informação sem arrays de um elemento
 * ({@code Location[] origin = new Location[1]}): um passo grava ({@code origin.set(...)}) e os seguintes leem
 * ({@code origin.get()}). Criado por {@link Timeline#ref(String)} ou pela própria cena; o nome e o valor aparecem
 * no {@code /fx stats}.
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

    /**
     * Valor atual; {@code null} enquanto ninguém gravou.
     */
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

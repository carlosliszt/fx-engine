package com.mojang.authlib.properties;

/** Substituto da classe da Mojang, que só vem com o servidor. */
public class Property {

    private final String value;

    public Property(String name, String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public String getSignature() {
        return null;
    }
}

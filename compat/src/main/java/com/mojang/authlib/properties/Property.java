/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package com.mojang.authlib.properties;

/**
 * Stand-in for the Mojang class, which only ships with the server.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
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

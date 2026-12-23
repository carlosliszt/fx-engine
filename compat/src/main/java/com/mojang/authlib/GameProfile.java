/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package com.mojang.authlib;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.properties.Property;

import java.util.UUID;

/**
 * Stand-in for the Mojang class, which only ships with the server.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public class GameProfile {

    private final Multimap<String, Property> properties = HashMultimap.create();

    public GameProfile(UUID id, String name) {
    }

    public Multimap<String, Property> getProperties() {
        return properties;
    }
}

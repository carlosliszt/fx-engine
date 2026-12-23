package com.mojang.authlib;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.properties.Property;

import java.util.UUID;

/** Stand-in for the Mojang class, which only ships with the server. */
public class GameProfile {

    private final Multimap<String, Property> properties = HashMultimap.create();

    public GameProfile(UUID id, String name) {
    }

    public Multimap<String, Property> getProperties() {
        return properties;
    }
}

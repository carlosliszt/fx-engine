package com.mojang.authlib;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.properties.Property;

import java.util.UUID;

/** Substituto da classe da Mojang, que só vem com o servidor. */
public class GameProfile {

    private final Multimap<String, Property> properties = HashMultimap.create();

    public GameProfile(UUID id, String name) {
    }

    public Multimap<String, Property> getProperties() {
        return properties;
    }
}

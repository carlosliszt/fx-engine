/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Looks up materials by their names in each version.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class FxMaterials {

    private static final Map<String, Material> BY_NAME = new HashMap<>();

    static {
        for (Material material : Material.class.getEnumConstants()) BY_NAME.put(material.name(), material);
    }

    private FxMaterials() {
    }

    /**
     * First name that exists on this server.
     *
     * @throws IllegalArgumentException if none exists
     */
    public static Material of(String... names) {
        for (String name : names) {
            Material material = BY_NAME.get(name);
            if (material != null) return material;
        }
        throw new IllegalArgumentException("none of these materials exist on this server: " + Arrays.toString(names));
    }

    /**
     * Returns {@code null} if none exists.
     */
    public static Material find(String name) {
        return BY_NAME.get(name);
    }
}

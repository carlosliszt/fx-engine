package io.github.carlosliszt.fx;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Busca materiais pelos nomes de cada versão. */
public final class FxMaterials {

    private static final Map<String, Material> BY_NAME = new HashMap<>();

    static {
        for (Material material : Material.class.getEnumConstants()) BY_NAME.put(material.name(), material);
    }

    private FxMaterials() {
    }

    /**
     * Primeiro nome que existir no servidor.
     *
     * @throws IllegalArgumentException se nenhum existir
     */
    public static Material of(String... names) {
        for (String name : names) {
            Material material = BY_NAME.get(name);
            if (material != null) return material;
        }
        throw new IllegalArgumentException("nenhum destes materiais existe neste servidor: " + Arrays.toString(names));
    }

    /**
     * Devolve {@code null} se nenhum existir.
     */
    public static Material find(String name) {
        return BY_NAME.get(name);
    }
}

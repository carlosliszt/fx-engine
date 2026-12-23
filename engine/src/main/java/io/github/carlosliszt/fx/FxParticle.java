/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Particle with its names in each version. The first one the server knows is used.
 *
 * <pre>{@code
 * FxParticle SOUL = FxParticle.of("SOUL_FIRE_FLAME", "FLAME");
 * }</pre>
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class FxParticle {

    public static final FxParticle EXPLOSION_NORMAL = of("EXPLOSION_NORMAL", "POOF");
    public static final FxParticle EXPLOSION_LARGE = of("EXPLOSION_LARGE", "EXPLOSION");
    public static final FxParticle EXPLOSION_HUGE = of("EXPLOSION_HUGE", "EXPLOSION_EMITTER");
    public static final FxParticle FIREWORKS_SPARK = of("FIREWORKS_SPARK", "FIREWORK");
    public static final FxParticle WATER_BUBBLE = of("WATER_BUBBLE", "BUBBLE");
    public static final FxParticle WATER_SPLASH = of("WATER_SPLASH", "SPLASH");
    public static final FxParticle WATER_WAKE = of("WATER_WAKE", "FISHING");
    public static final FxParticle WATER_DROP = of("WATER_DROP", "RAIN");
    public static final FxParticle CRIT = of("CRIT");
    public static final FxParticle CRIT_MAGIC = of("CRIT_MAGIC", "ENCHANTED_HIT");
    public static final FxParticle SMOKE_NORMAL = of("SMOKE_NORMAL", "SMOKE");
    public static final FxParticle SMOKE_LARGE = of("SMOKE_LARGE", "LARGE_SMOKE");
    public static final FxParticle SPELL = of("SPELL", "EFFECT");
    public static final FxParticle SPELL_INSTANT = of("SPELL_INSTANT", "INSTANT_EFFECT");
    public static final FxParticle SPELL_MOB = of("SPELL_MOB", "ENTITY_EFFECT");
    public static final FxParticle SPELL_WITCH = of("SPELL_WITCH", "WITCH");
    public static final FxParticle DRIP_WATER = of("DRIP_WATER", "DRIPPING_WATER");
    public static final FxParticle DRIP_LAVA = of("DRIP_LAVA", "DRIPPING_LAVA");
    public static final FxParticle VILLAGER_ANGRY = of("VILLAGER_ANGRY", "ANGRY_VILLAGER");
    public static final FxParticle VILLAGER_HAPPY = of("VILLAGER_HAPPY", "HAPPY_VILLAGER");
    public static final FxParticle TOWN_AURA = of("TOWN_AURA", "MYCELIUM");
    public static final FxParticle NOTE = of("NOTE");
    public static final FxParticle PORTAL = of("PORTAL");
    public static final FxParticle ENCHANTMENT_TABLE = of("ENCHANTMENT_TABLE", "ENCHANT");
    public static final FxParticle FLAME = of("FLAME");
    public static final FxParticle LAVA = of("LAVA");
    public static final FxParticle CLOUD = of("CLOUD");
    public static final FxParticle REDSTONE = of("REDSTONE", "DUST");
    public static final FxParticle SNOWBALL = of("SNOWBALL", "ITEM_SNOWBALL", "SNOWFLAKE");
    public static final FxParticle SNOW_SHOVEL = of("SNOW_SHOVEL", "ITEM_SNOWBALL", "SNOWFLAKE");
    public static final FxParticle SLIME = of("SLIME", "ITEM_SLIME");
    public static final FxParticle HEART = of("HEART");
    /** Item pieces; {@code data} = numeric item id and data. */
    public static final FxParticle ITEM_CRACK = of("ITEM_CRACK", "ITEM");
    /** Block pieces; {@code data} = {@link FxBlock#particleData()}. */
    public static final FxParticle BLOCK_CRACK = of("BLOCK_CRACK", "BLOCK");
    /** Block dust; {@code data} = {@link FxBlock#particleData()}. */
    public static final FxParticle BLOCK_DUST = of("BLOCK_DUST", "BLOCK");

    private final List<String> names;

    private FxParticle(List<String> names) {
        this.names = names;
    }

    /**
     * @param names particle names ({@code org.bukkit.Particle}, or {@code EnumParticle} on 1.8), in order of
     *              preference; later names also act as fallbacks on servers without the first one
     */
    public static FxParticle of(String... names) {
        if (names.length == 0) throw new IllegalArgumentException("FxParticle requires a name");
        return new FxParticle(Collections.unmodifiableList(Arrays.asList(names.clone())));
    }

    public List<String> names() {
        return names;
    }

    @Override
    public String toString() {
        return names.get(0);
    }
}

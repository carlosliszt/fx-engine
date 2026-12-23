/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxMaterials;
import io.github.carlosliszt.fx.platform.BlockKey;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.MaterialData;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Uses {@code BlockData} since 1.13 and {@link LegacyState} before that.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@SuppressWarnings("deprecation")
final class ModernBlocks {

    private static final String LEGACY = "LEGACY_";

    private static final Class<?> BLOCK_DATA = Api.type("org.bukkit.block.data.BlockData");
    private static final Class<?> UNSAFE = Api.type("org.bukkit.UnsafeValues");
    private static final Api.Call CREATE = Api.method(Bukkit.class, "createBlockData", Material.class);
    private static final Api.Call GET = Api.method(Block.class, "getBlockData");
    private static final Api.Call MATERIAL = Api.method(BLOCK_DATA, "getMaterial");
    private static final Api.Call BLOCK_FROM_LEGACY = Api.method(UNSAFE, "fromLegacy", Material.class, byte.class);
    private static final Api.Call ITEM_FROM_LEGACY = Api.method(UNSAFE, "fromLegacy", MaterialData.class);
    private static final Api.Call IS_ITEM = Api.method(Material.class, "isItem");
    private static final Api.Call SEND = Api.method(Player.class, "sendBlockChange", Location.class, BLOCK_DATA);
    private static final Api.Call SEND_LEGACY = Api.method(Player.class, "sendBlockChange", Location.class, Material.class, byte.class);

    static final boolean FLATTENED = CREATE.exists();

    private static Map<Integer, Material> byId;

    private ModernBlocks() {
    }

    /**
     * On 1.13+, returns the {@code LEGACY_} material.
     */
    static Material byId(int id) {
        if (byId == null) {
            byId = new HashMap<>();
            for (Material material : Material.class.getEnumConstants()) {
                if (!FLATTENED || material.name().startsWith(LEGACY)) byId.put(material.getId(), material);
            }
        }
        return byId.get(id);
    }

    static Object state(FxBlock block) {
        Material material = block.material() == null ? byId(block.id()) : block.material();
        if (material == null || !material.isBlock()) return null;
        byte data = (byte) block.data();
        if (!FLATTENED) return new LegacyState(material, data);
        if (material.name().startsWith(LEGACY)) return BLOCK_FROM_LEGACY.on(Bukkit.getUnsafe(), material, data);
        if (data != 0) {
            Material legacy = FxMaterials.find(LEGACY + material.name());
            if (legacy != null && legacy.isBlock()) return BLOCK_FROM_LEGACY.on(Bukkit.getUnsafe(), legacy, data);
        }
        return CREATE.on(null, material);
    }

    static Object state(Block block) {
        return FLATTENED ? GET.on(block) : new LegacyState(block.getType(), block.getData());
    }

    private static Material material(Object state) {
        return state instanceof LegacyState legacy ? legacy.material() : (Material) MATERIAL.on(state);
    }

    static boolean occluding(FxBlock block) {
        Object state = state(block);
        return state != null && material(state).isOccluding();
    }

    static ItemStack item(FxBlock block) {
        Object state = state(block);
        if (state == null || material(state) == Material.AIR) return null;
        if (state instanceof LegacyState legacy) return new ItemStack(legacy.material(), 1, legacy.data());
        Material material = material(state);
        return IS_ITEM.exists() && Boolean.FALSE.equals(IS_ITEM.on(material)) ? null : new ItemStack(material);
    }

    static ItemStack item(int id, int data) {
        Material material = byId(id);
        if (material == null || material == Material.AIR) return null;
        if (!FLATTENED) return new ItemStack(material, 1, (short) data);
        Material modern = (Material) ITEM_FROM_LEGACY.on(Bukkit.getUnsafe(), new MaterialData(material, (byte) data));
        return modern == null || modern == Material.AIR ? null : new ItemStack(modern);
    }

    static void send(World world, Collection<Player> viewers, Map<Long, Object> states) {
        states.forEach((key, state) -> {
            Location location = new Location(world, BlockKey.x(key), BlockKey.y(key), BlockKey.z(key));
            for (Player viewer : viewers) {
                if (state instanceof LegacyState legacy) {
                    SEND_LEGACY.on(viewer, location, legacy.material(), legacy.data());
                } else {
                    SEND.on(viewer, location, state);
                }
            }
        });
    }
}

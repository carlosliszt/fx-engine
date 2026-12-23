/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import net.minecraft.server.v1_8_R3.Block;
import net.minecraft.server.v1_8_R3.BlockPosition;
import net.minecraft.server.v1_8_R3.Blocks;
import net.minecraft.server.v1_8_R3.GameProfileSerializer;
import net.minecraft.server.v1_8_R3.ItemStack;
import net.minecraft.server.v1_8_R3.Items;
import net.minecraft.server.v1_8_R3.NBTTagCompound;
import net.minecraft.server.v1_8_R3.PacketPlayOutBlockAction;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;

import java.util.UUID;

/**
 * Items and block actions that need NMS on 1.8.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class LegacyItems {

    private LegacyItems() {
    }

    static CraftItemStack skull(String texture) {
        ItemStack item = new ItemStack(Items.SKULL, 1, 3);
        GameProfile profile = new GameProfile(UUID.randomUUID(), null);
        profile.getProperties().put("textures", new Property("textures", texture));
        NBTTagCompound owner = new NBTTagCompound(), tag = new NBTTagCompound();
        GameProfileSerializer.serialize(owner, profile);
        tag.set("SkullOwner", owner);
        item.setTag(tag);
        return CraftItemStack.asCraftMirror(item);
    }

    static CraftItemStack block(int id, int data) {
        Block block = Block.getById(id);
        return block == null || block == Blocks.AIR ? null : CraftItemStack.asCraftMirror(new ItemStack(block, 1, data));
    }

    static PacketPlayOutBlockAction action(BlockPosition position, int id, int action, int value) {
        return new PacketPlayOutBlockAction(position, Block.getById(id), action, value);
    }
}

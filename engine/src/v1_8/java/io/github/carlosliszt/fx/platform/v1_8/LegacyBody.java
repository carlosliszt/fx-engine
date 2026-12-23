/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import io.github.carlosliszt.fx.FxSkin;
import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.platform.FakeBody;
import net.minecraft.server.v1_8_R3.BlockBed;
import net.minecraft.server.v1_8_R3.BlockPosition;
import net.minecraft.server.v1_8_R3.Blocks;
import net.minecraft.server.v1_8_R3.ChatComponentText;
import net.minecraft.server.v1_8_R3.EntityPlayer;
import net.minecraft.server.v1_8_R3.EnumDirection;
import net.minecraft.server.v1_8_R3.MinecraftServer;
import net.minecraft.server.v1_8_R3.PacketPlayOutAnimation;
import net.minecraft.server.v1_8_R3.PacketPlayOutBed;
import net.minecraft.server.v1_8_R3.PacketPlayOutBlockChange;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityHeadRotation;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityStatus;
import net.minecraft.server.v1_8_R3.PacketPlayOutNamedEntitySpawn;
import net.minecraft.server.v1_8_R3.PacketPlayOutPlayerInfo;
import net.minecraft.server.v1_8_R3.PacketPlayOutPlayerInfo.EnumPlayerInfoAction;
import net.minecraft.server.v1_8_R3.PlayerInteractManager;
import net.minecraft.server.v1_8_R3.WorldServer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.v1_8_R3.CraftServer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.UUID;

/**
 * Dead player, sent as a player entity with its own profile.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class LegacyBody extends LegacyEntity<EntityPlayer> implements FakeBody {

    /** In packet order. */
    private final ItemStack[] equipment = new ItemStack[5];
    private Location location;
    /**
     * Position of the fake bed.
     */
    private BlockPosition sleepBed;
    /**
     * {@code null} if the body is standing.
     */
    private EnumDirection facing;

    LegacyBody(Location location, FxVictim victim, ItemStack[] armor) {
        super(create(location, victim));
        this.location = location.clone();
        place(location, 0F);
        // All skin layers.
        handle.getDataWatcher().watch(10, (byte) 0x7F);

        for (int i = 0; i < armor.length && i < 4; i++) equipment[i + 1] = item(armor[i]);
        equipment[0] = item(victim.hand());
    }

    private static EntityPlayer create(Location location, FxVictim victim) {
        WorldServer world = (WorldServer) Packets.world(location);
        MinecraftServer server = ((CraftServer) Bukkit.getServer()).getServer();
        GameProfile profile = new GameProfile(UUID.randomUUID(), victim.nameTag());
        FxSkin skin = victim.skin();
        if (skin != null) {
            profile.getProperties().put("textures", new Property("textures", skin.value(), skin.signature()));
        }
        EntityPlayer entity = new EntityPlayer(server, world, profile, new PlayerInteractManager(world));
        entity.listName = new ChatComponentText("");
        return entity;
    }

    private static ItemStack item(ItemStack item) {
        return item == null || item.getType() == Material.AIR ? null : item;
    }

    @Override
    public Location location() {
        return location.clone();
    }

    @Override
    public void show(Collection<Player> players) {
        Packets.send(players,
                new PacketPlayOutPlayerInfo(EnumPlayerInfoAction.ADD_PLAYER, handle),
                new PacketPlayOutNamedEntitySpawn(handle),
                new PacketPlayOutEntityHeadRotation(handle, (byte) (location.getYaw() * 256F / 360F)));
        for (int slot : new int[]{1, 2, 3, 4, 0}) {
            if (equipment[slot] != null) equip(players, slot, equipment[slot]);
        }
    }

    private void equip(Collection<Player> players, int slot, ItemStack item) {
        Packets.send(players, Packets.equipment(handle.getId(), slot, item));
    }

    @Override
    public void unlist(Collection<Player> viewers) {
        Packets.send(viewers, new PacketPlayOutPlayerInfo(EnumPlayerInfoAction.REMOVE_PLAYER, handle));
    }

    @Override
    public void move(Collection<Player> viewers, Location target) {
        location = target.clone();
        // Makes up for the 1.8 block offset the client applies to sleeping players.
        double dx = facing == null ? 0 : facing.getAdjacentX() * 1.8, dz = facing == null ? 0 : facing.getAdjacentZ() * 1.8;
        super.move(viewers, target.clone().add(dx, 0, dz));
    }

    @Override
    public void helmet(Collection<Player> viewers, Material material) {
        equip(viewers, 4, new ItemStack(material));
    }

    @Override
    public void hurt(Collection<Player> viewers) {
        Packets.send(viewers, new PacketPlayOutAnimation(handle, 1));
    }

    @Override
    public void swing(Collection<Player> viewers) {
        Packets.send(viewers, new PacketPlayOutAnimation(handle, 0));
    }

    @Override
    public void fall(Collection<Player> viewers) {
        // The equipment doesn't follow the animation.
        for (int slot = 0; slot < equipment.length; slot++) equip(viewers, slot, null);
        Packets.send(viewers, new PacketPlayOutEntityStatus(handle, (byte) 3));
    }

    /**
     * The client only lays players down on a bed. It is sent at y = 0 and has to stay until the body is
     * removed.
     */
    @Override
    public void sleep(Collection<Player> viewers) {
        BlockPosition bed = new BlockPosition(location.getBlockX(), 0, location.getBlockZ());
        facing = EnumDirection.fromAngle(location.getYaw());

        PacketPlayOutBlockChange fakeBed = new PacketPlayOutBlockChange(Packets.world(location), bed);
        fakeBed.block = Blocks.BED.getBlockData().set(BlockBed.FACING, facing).set(BlockBed.PART, BlockBed.EnumBedPart.HEAD);
        Packets.send(viewers, fakeBed, new PacketPlayOutBed(handle, bed));

        move(viewers, location);
        sleepBed = bed;
    }

    @Override
    public void ignite(Collection<Player> viewers) {
        handle.getDataWatcher().watch(0, (byte) 0x01);
        Packets.send(viewers, metadata());
    }

    @Override
    public void remove(Collection<Player> viewers) {
        Packets.send(viewers,
                new PacketPlayOutPlayerInfo(EnumPlayerInfoAction.REMOVE_PLAYER, handle),
                new PacketPlayOutEntityDestroy(handle.getId()));
        if (sleepBed != null) {
            Packets.send(viewers, new PacketPlayOutBlockChange(Packets.world(location), sleepBed));
            sleepBed = null;
        }
    }
}

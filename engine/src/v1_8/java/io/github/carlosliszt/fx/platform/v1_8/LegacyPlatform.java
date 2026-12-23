/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.FxParticle;
import io.github.carlosliszt.fx.FxSkin;
import io.github.carlosliszt.fx.FxSound;
import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.backend.FxBackend;
import io.github.carlosliszt.fx.platform.FakeBody;
import io.github.carlosliszt.fx.platform.FakeEntity;
import io.github.carlosliszt.fx.platform.FakeItem;
import io.github.carlosliszt.fx.platform.FakeStand;
import io.github.carlosliszt.fx.platform.Platform;
import net.minecraft.server.v1_8_R3.BlockPosition;
import net.minecraft.server.v1_8_R3.EntityFireworks;
import net.minecraft.server.v1_8_R3.EntityLightning;
import net.minecraft.server.v1_8_R3.EnumParticle;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityMetadata;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityStatus;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntity;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntityWeather;
import net.minecraft.server.v1_8_R3.PacketPlayOutUpdateTime;
import net.minecraft.server.v1_8_R3.PacketPlayOutWorldParticles;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftFirework;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;

import java.util.Collection;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Packet implementation for v1_8_R3.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@SuppressWarnings("deprecation")
public final class LegacyPlatform implements Platform {

    @Override
    public FxBackend createBackend() {
        return new PacketBackend();
    }

    @Override
    public FxSkin skin(Player player) {
        GameProfile profile = ((CraftPlayer) player).getProfile();
        for (Property property : profile.getProperties().get("textures")) {
            return new FxSkin(property.getValue(), property.getSignature());
        }
        return null;
    }

    @Override
    public Consumer<Player> particle(Location location, FxParticle particle, int count, float spreadX, float spreadY,
                                     float spreadZ, float speed, int... data) {
        EnumParticle type = particle(particle);
        return type == null ? null : particle(location, type, count, spreadX, spreadY, spreadZ, speed, data);
    }

    private static EnumParticle particle(FxParticle particle) {
        for (String name : particle.names()) {
            for (EnumParticle type : EnumParticle.values()) {
                if (type.name().equals(name)) return type;
            }
        }
        return null;
    }

    private static Consumer<Player> particle(Location location, EnumParticle type, int count, float x, float y, float z,
                                             float speed, int... data) {
        PacketPlayOutWorldParticles packet = new PacketPlayOutWorldParticles(type, true,
                (float) location.getX(), (float) location.getY(), (float) location.getZ(), x, y, z, speed, count, data);
        return player -> FxEngine.backend().send(player, packet);
    }

    @Override
    public Consumer<Player> dust(Location location, Color color) {
        // With red at 0, the client uses the default color.
        float red = Math.max(0.001F, color.getRed() / 255F);
        return particle(location, EnumParticle.REDSTONE, 0, red, color.getGreen() / 255F, color.getBlue() / 255F, 1F);
    }

    @Override
    public String soundKey(FxSound sound) {
        return sound.legacy();
    }

    @Override
    public void blockAction(Collection<Player> viewers, Location location, Material block, int action, int value) {
        Packets.send(viewers, LegacyItems.action(
                new BlockPosition(location.getBlockX(), location.getBlockY(), location.getBlockZ()),
                block.getId(), action, value));
    }

    @Override
    public void lightning(Collection<Player> viewers, Location location) {
        Packets.send(viewers, new PacketPlayOutSpawnEntityWeather(new EntityLightning(Packets.world(location),
                location.getX(), location.getY(), location.getZ(), true)));
    }

    @Override
    public void firework(Collection<Player> viewers, Location location, FireworkEffect effect) {
        if (viewers == null) {
            Firework firework = location.getWorld().spawn(location, Firework.class);
            firework.setFireworkMeta(meta(firework.getFireworkMeta(), effect));
            Runnable explode = () -> {
                if (!firework.isDead()) {
                    ((CraftWorld) firework.getWorld()).getHandle().broadcastEntityEffect(((CraftFirework) firework).getHandle(), (byte) 17);
                    firework.remove();
                }
            };
            // The entity is real: it must be removed even if the scene stops.
            Bukkit.getScheduler().runTaskLater(FxEngine.plugin(), explode, 1L);
            return;
        }

        ItemStack item = new ItemStack(Material.FIREWORK);
        item.setItemMeta(meta((FireworkMeta) item.getItemMeta(), effect));
        EntityFireworks firework = new EntityFireworks(Packets.world(location),
                location.getX(), location.getY(), location.getZ(), CraftItemStack.asNMSCopy(item));
        Packets.send(viewers,
                new PacketPlayOutSpawnEntity(firework, 76),
                new PacketPlayOutEntityMetadata(firework.getId(), firework.getDataWatcher(), true),
                new PacketPlayOutEntityStatus(firework, (byte) 17),
                new PacketPlayOutEntityDestroy(firework.getId()));
    }

    private static FireworkMeta meta(FireworkMeta meta, FireworkEffect effect) {
        meta.addEffect(effect);
        meta.setPower(0);
        return meta;
    }

    @Override
    public void syncTime(Collection<Player> viewers, World world, long time) {
        Packets.send(viewers, new PacketPlayOutUpdateTime(world.getFullTime(), time, false));
    }

    @Override
    public FakeStand stand(Location location) {
        return new LegacyStand(location);
    }

    @Override
    public FakeEntity mob(Location location, EntityType type) {
        return LegacyMob.create(location, type);
    }

    @Override
    public FakeItem item(Location location, ItemStack item) {
        return new LegacyItem(location, item);
    }

    @Override
    public FakeEntity block(Location base, FxBlock block) {
        return new LegacyBlock(base, combined(block));
    }

    @Override
    public FakeBody body(Location location, FxVictim victim, ItemStack[] armor) {
        return new LegacyBody(location, victim, armor);
    }

    @Override
    public void remove(Collection<Player> viewers, Collection<? extends FakeEntity> entities) {
        Packets.send(viewers, new PacketPlayOutEntityDestroy(entities.stream().mapToInt(FakeEntity::entityId).toArray()));
    }

    @Override
    public ItemStack skull(String texture) {
        return LegacyItems.skull(texture);
    }

    @Override
    public ItemStack blockItem(FxBlock block) {
        int combined = combined(block);
        return LegacyItems.block(combined & 0xFFF, combined >> 12);
    }

    @Override
    public boolean occluding(FxBlock block) {
        Material material = Material.getMaterial(combined(block) & 0xFFF);
        return material != null && material.isOccluding();
    }

    private static int combined(FxBlock block) {
        return (block.material() == null ? block.id() : block.material().getId()) | (block.data() << 12);
    }

    @Override
    public Object blockState(FxBlock block) {
        int combined = combined(block);
        return Material.getMaterial(combined & 0xFFF) == null ? null : combined;
    }

    @Override
    public Object blockState(Block block) {
        return block.getTypeId() | (block.getData() << 12);
    }

    @Override
    public int minHeight(World world) {
        return 0;
    }

    @Override
    public void sendBlocks(World world, Collection<Player> viewers, int chunkX, int chunkZ, Map<Long, Object> states) {
        LegacySections.sendBlocks(viewers, chunkX, chunkZ, states);
    }

    @Override
    public boolean supportsSections() {
        return true;
    }

    @Override
    public boolean sendSections(World world, Collection<Player> viewers, int chunkX, int chunkZ, int mask,
                                Map<Long, Object> fakes, boolean withTiles) {
        return LegacySections.sendSections(world, viewers, chunkX, chunkZ, mask, fakes, withTiles);
    }
}

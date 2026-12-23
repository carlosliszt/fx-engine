/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.testing;

import net.minecraft.server.v1_8_R3.Block;
import net.minecraft.server.v1_8_R3.BlockPosition;
import net.minecraft.server.v1_8_R3.IBlockData;
import net.minecraft.server.v1_8_R3.IChunkProvider;
import net.minecraft.server.v1_8_R3.World;
import net.minecraft.server.v1_8_R3.WorldData;
import net.minecraft.server.v1_8_R3.WorldProviderNormal;
import net.minecraft.server.v1_8_R3.WorldServer;
import net.minecraft.server.v1_8_R3.WorldSettings;
import net.minecraft.server.v1_8_R3.WorldType;
import org.spigotmc.SpigotWorldConfig;

import java.lang.reflect.Proxy;
import java.util.Random;

/**
 * The minimum needed to create NMS entities.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class HeadlessWorldServer extends WorldServer {

    private HeadlessWorldServer() {
        super(null, null, null, 0, null, null, null);
    }

    static WorldServer create() throws ReflectiveOperationException {
        WorldServer server = (WorldServer) Headless.allocate(HeadlessWorldServer.class);
        server.worldData = new WorldData(new WorldSettings(1, WorldSettings.EnumGamemode.ADVENTURE,
                false, false, WorldType.NORMAL), "headless");
        Headless.set(World.class, server, "worldProvider", Headless.allocate(WorldProviderNormal.class));
        Headless.set(World.class, server, "spigotConfig", Headless.allocate(SpigotWorldConfig.class));
        Headless.set(World.class, server, "random", new Random(1));
        Headless.set(World.class, server, "chunkProvider", Proxy.newProxyInstance(Headless.class.getClassLoader(),
                new Class<?>[]{IChunkProvider.class}, (proxy, method, args) ->
                        method.getName().equals("isChunkLoaded") ? Boolean.TRUE : Headless.defaultValue(method)));
        return server;
    }

    @Override
    public BlockPosition getSpawn() {
        return new BlockPosition(0, Headless.GROUND + 1, 0);
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockData getType(BlockPosition position) {
        return Block.getById(Headless.typeAt(position.getX(), position.getY(), position.getZ()).getId()).getBlockData();
    }

    @Override
    public IBlockData getType(BlockPosition position, boolean load) {
        return getType(position);
    }
}

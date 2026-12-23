/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.testing;

import net.minecraft.server.v1_8_R3.DedicatedServer;
import net.minecraft.server.v1_8_R3.EntityHuman;
import net.minecraft.server.v1_8_R3.MinecraftServer;
import net.minecraft.server.v1_8_R3.PlayerList;
import net.minecraft.server.v1_8_R3.ServerStatisticManager;
import org.bukkit.craftbukkit.v1_8_R3.CraftServer;
import org.bukkit.plugin.PluginManager;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Creates a {@code CraftServer} with only the fields that effects use.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class HeadlessServer {

    private static final Logger LOGGER = Logger.getLogger("headless");
    // Used by CraftEntity while loading.
    private static final PluginManager PLUGINS = (PluginManager) Proxy.newProxyInstance(
            HeadlessServer.class.getClassLoader(), new Class<?>[]{PluginManager.class},
            (manager, method, args) -> Headless.defaultValue(method));

    private HeadlessServer() {
    }

    static CraftServer create() {
        CraftServer server = (CraftServer) Headless.blank(CraftServer.class);
        Handle handle = (Handle) Headless.blank(Handle.class);
        handle.players = (Players) Headless.blank(Players.class);
        try {
            Headless.set(MinecraftServer.class, handle, "primaryThread", Thread.currentThread());
            Headless.set(CraftServer.class, server, "console", handle);
            Headless.set(CraftServer.class, server, "serverVersion", "headless");
            Headless.set(CraftServer.class, server, "bukkitVersion", "headless");
            Headless.set(CraftServer.class, server, "logger", LOGGER);
            Headless.set(CraftServer.class, server, "pluginManager", PLUGINS);
            Headless.set(CraftServer.class, server, "playerView", List.of());
            Headless.set(CraftServer.class, server, "worlds", Map.of());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("could not create the test CraftServer", exception);
        }
        return server;
    }

    private static final class Handle extends DedicatedServer {
        private PlayerList players;

        private Handle() {
            super(null);
        }

        @Override
        public PlayerList getPlayerList() {
            return players;
        }
    }

    private static final class Players extends PlayerList {
        private Players() {
            super(null);
        }

        @Override
        public ServerStatisticManager a(EntityHuman player) {
            return null;
        }
    }
}

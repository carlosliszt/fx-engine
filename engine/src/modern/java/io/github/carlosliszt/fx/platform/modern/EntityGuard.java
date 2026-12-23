/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

import java.util.Arrays;

/**
 * Keeps players, hoppers and damage from affecting effect entities.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class EntityGuard implements Listener {

    private final EntityRegistry registry;

    EntityGuard(EntityRegistry registry) {
        this.registry = registry;
    }

    private void protect(Entity entity, Cancellable event) {
        if (registry.owns(entity)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onManipulate(PlayerArmorStandManipulateEvent event) {
        protect(event.getRightClicked(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEntityEvent event) {
        protect(event.getRightClicked(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractAt(PlayerInteractAtEntityEvent event) {
        protect(event.getRightClicked(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onHopper(InventoryPickupItemEvent event) {
        protect(event.getItem(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent event) {
        protect(event.getEntity(), event);
        if (event instanceof EntityDamageByEntityEvent byEntity) protect(byEntity.getDamager(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCombust(EntityCombustEvent event) {
        protect(event.getEntity(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLand(EntityChangeBlockEvent event) {
        protect(event.getEntity(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPortal(EntityPortalEvent event) {
        protect(event.getEntity(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        if (Visibility.hidesFromNewcomers()) registry.hideFromNewcomer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        registry.unload(event.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (EntityRegistry.savesEntities()) registry.removeLeftovers(Arrays.asList(event.getChunk().getEntities()));
    }
}

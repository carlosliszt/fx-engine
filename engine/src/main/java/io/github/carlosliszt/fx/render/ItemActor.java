package io.github.carlosliszt.fx.render;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import io.github.carlosliszt.fx.actor.Actor;
import net.minecraft.server.v1_8_R3.EntityItem;
import net.minecraft.server.v1_8_R3.PacketPlayOutAttachEntity;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityMetadata;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntity;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.inventory.ItemStack;

/**
 * Item no chão do cliente que não cai nem pode ser pego: ele vai montado num armor stand marcador invisível
 * (o cliente não aplica gravidade em quem está montado). Mover o ator move o suporte.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class ItemActor implements Actor {

    private final Effects effects;
    private final StandActor holder;
    private final EntityItem item;
    private boolean removed;

    static ItemActor spawn(Effects effects, Location location, ItemStack stack) {
        // O suporte é contado junto com o item no Effects.item (2 entidades); não passa pelo orçamento de novo.
        StandActor holder = StandActor.spawn(effects, location);
        holder.small(true).marker(true);

        EntityItem item = new EntityItem(((CraftWorld) location.getWorld()).getHandle(),
                location.getX(), location.getY(), location.getZ(), CraftItemStack.asNMSCopy(stack));
        ItemActor actor = new ItemActor(effects, holder, item);

        effects.sendTo(holder.viewers(),
                new PacketPlayOutSpawnEntity(item, 2, 1),
                new PacketPlayOutEntityMetadata(item.getId(), item.getDataWatcher(), true),
                new PacketPlayOutAttachEntity(0, item, holder.handle()));
        return actor;
    }

    public ItemActor setItem(ItemStack stack) {
        if (removed) return this;
        item.setItemStack(CraftItemStack.asNMSCopy(stack));
        effects.sendTo(holder.viewers(), new PacketPlayOutEntityMetadata(item.getId(), item.getDataWatcher(), true));
        return this;
    }

    public ItemActor moveTo(Location location) {
        holder.moveTo(location);
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.sendTo(holder.viewers(), new PacketPlayOutEntityDestroy(item.getId()));
        // O suporte devolve 1 entidade; o item devolve a outra.
        effects.releaseEntities(1);
        holder.despawn();
    }
}

package io.github.carlosliszt.fx.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import io.github.carlosliszt.fx.actor.Actor;
import net.minecraft.server.v1_8_R3.Block;
import net.minecraft.server.v1_8_R3.EntityFallingBlock;
import net.minecraft.server.v1_8_R3.PacketPlayOutAttachEntity;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntity;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Bloco em tamanho real flutuando (uma cama, um baú, qualquer bloco com o desenho de verdade, inclusive a direção).
 * É um bloco "em queda" montado num armor stand marcador invisível: montado, o cliente não aplica gravidade, então
 * ele fica onde o suporte estiver. A posição é a base do bloco (o centro da face de baixo).
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class BlockActor implements Actor, Persistent {

    private final Effects effects;
    private final StandActor holder;
    private final EntityFallingBlock block;
    private final int combined;
    @Getter(onMethod_ = @Override)
    private boolean removed;

    /**
     * @param base centro da face de baixo do bloco
     */
    static BlockActor spawn(Effects effects, Location base, int id, int data) {
        // O suporte é contado junto no Effects.block (2 entidades); não passa pelo orçamento de novo.
        StandActor holder = StandActor.spawn(effects, base);
        holder.small(true).marker(true);

        int combined = id | (data << 12);
        EntityFallingBlock block = new EntityFallingBlock(((CraftWorld) base.getWorld()).getHandle(),
                base.getX(), base.getY(), base.getZ(), Block.getByCombinedId(combined));
        BlockActor actor = new BlockActor(effects, holder, block, combined);

        effects.sendTo(holder.viewers(),
                new PacketPlayOutSpawnEntity(block, 70, combined),
                new PacketPlayOutAttachEntity(0, block, holder.handle()));
        return actor;
    }

    /**
     * Leva a base do bloco para {@code base}.
     */
    public BlockActor moveTo(Location base) {
        holder.moveTo(base);
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.sendTo(holder.viewers(), new PacketPlayOutEntityDestroy(block.getId()));
        effects.releaseEntities(1);
        holder.despawn();
    }

    /* Persistente ----------------------------------------------------------------------------------------- */

    @Override
    public Location where() {
        return holder.where();
    }

    @Override
    public boolean shownTo(Player player) {
        return holder.shownTo(player);
    }

    @Override
    public void showTo(Player player) {
        if (removed || holder.shownTo(player)) return;
        holder.showTo(player);
        // O bloco nasce onde o suporte está agora e é montado nele de novo.
        Location at = holder.where();
        block.setLocation(at.getX(), at.getY(), at.getZ(), 0F, 0F);
        effects.sendTo(List.of(player), new PacketPlayOutSpawnEntity(block, 70, combined),
                new PacketPlayOutAttachEntity(0, block, holder.handle()));
    }

    @Override
    public void hideFrom(Player player) {
        if (!holder.shownTo(player)) return;
        effects.sendTo(List.of(player), new PacketPlayOutEntityDestroy(block.getId()));
        holder.hideFrom(player);
    }

    @Override
    public void forget(Player player) {
        holder.forget(player);
    }
}

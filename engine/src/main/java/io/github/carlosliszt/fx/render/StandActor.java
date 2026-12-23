package io.github.carlosliszt.fx.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

import io.github.carlosliszt.fx.actor.Actor;
import net.minecraft.server.v1_8_R3.EntityArmorStand;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityEquipment;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityMetadata;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityTeleport;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntityLiving;
import net.minecraft.server.v1_8_R3.Vector3f;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.List;

/**
 * Armor stand que só existe no cliente de quem vê: base para modelos com pose (bonecos, braços segurando
 * itens, cabeças). Nasce invisível e sem gravidade; os métodos de pose e aparência mandam a mudança na hora.
 * Ângulos em graus.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class StandActor implements Actor, Persistent {

    /**
     * Partes que aceitam pose.
     */
    public enum Part {
        HEAD, BODY, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG
    }

    /**
     * Espaços de equipamento, na ordem do pacote.
     */
    public enum Slot {
        HAND, BOOTS, LEGGINGS, CHESTPLATE, HELMET
    }

    private final Effects effects;
    @Getter(AccessLevel.PACKAGE)
    @Accessors(fluent = true)
    private final Collection<Player> viewers;
    private final EntityArmorStand stand;
    /**
     * O que o stand veste agora, na ordem de {@link Slot}, para mandar de novo a quem o recebe depois.
     */
    private final ItemStack[] equipment = new ItemStack[Slot.values().length];
    @Getter(onMethod_ = @Override)
    private boolean removed;

    static StandActor spawn(Effects effects, Location location) {
        return spawn(effects, location, location);
    }

    /**
     * @param audienceAt quem estiver perto deste ponto vê o stand (para modelos que nascem longe, no céu)
     */
    static StandActor spawn(Effects effects, Location location, Location audienceAt) {
        EntityArmorStand stand = new EntityArmorStand(((CraftWorld) location.getWorld()).getHandle());
        stand.setInvisible(true);
        stand.setGravity(false);
        stand.setLocation(location.getX(), location.getY(), location.getZ(), location.getYaw(), 0F);

        StandActor actor = new StandActor(effects, effects.audience(audienceAt), stand);
        effects.sendTo(actor.viewers, new PacketPlayOutSpawnEntityLiving(stand));
        return actor;
    }

    public int entityId() {
        return stand.getId();
    }

    EntityArmorStand handle() {
        return stand;
    }

    public StandActor pose(Part part, double x, double y, double z) {
        Vector3f angle = new Vector3f((float) x, (float) y, (float) z);
        switch (part) {
            case HEAD -> stand.setHeadPose(angle);
            case BODY -> stand.setBodyPose(angle);
            case LEFT_ARM -> stand.setLeftArmPose(angle);
            case RIGHT_ARM -> stand.setRightArmPose(angle);
            case LEFT_LEG -> stand.setLeftLegPose(angle);
            case RIGHT_LEG -> stand.setRightLegPose(angle);
        }
        return updateMetadata();
    }

    public StandActor equip(Slot slot, ItemStack item) {
        if (removed) return this;
        equipment[slot.ordinal()] = item == null ? null : item.clone();
        effects.sendTo(viewers, new PacketPlayOutEntityEquipment(stand.getId(), slot.ordinal(),
                item == null ? null : CraftItemStack.asNMSCopy(item)));
        return this;
    }

    public StandActor visible(boolean visible) {
        stand.setInvisible(!visible);
        return updateMetadata();
    }

    public StandActor small(boolean small) {
        stand.setSmall(small);
        return updateMetadata();
    }

    public StandActor arms(boolean arms) {
        stand.setArms(arms);
        return updateMetadata();
    }

    public StandActor basePlate(boolean basePlate) {
        stand.setBasePlate(basePlate);
        return updateMetadata();
    }

    /**
     * Marcador: caixa de colisão zero (o nome fica na altura dos pés). Usado por hologramas.
     */
    public StandActor marker(boolean marker) {
        stand.n(marker);
        return updateMetadata();
    }

    /**
     * Nome flutuante; {@code null} esconde.
     */
    public StandActor name(String name) {
        stand.setCustomName(name == null ? "" : name);
        stand.setCustomNameVisible(name != null && !name.isEmpty());
        return updateMetadata();
    }

    /**
     * Move (e gira, pelo yaw da posição).
     */
    public StandActor moveTo(Location location) {
        if (removed) return this;
        stand.setLocation(location.getX(), location.getY(), location.getZ(), location.getYaw(), 0F);
        effects.sendTo(viewers, new PacketPlayOutEntityTeleport(stand));
        return this;
    }

    private StandActor updateMetadata() {
        if (!removed) {
            effects.sendTo(viewers, new PacketPlayOutEntityMetadata(stand.getId(), stand.getDataWatcher(), true));
        }
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(1);
        effects.sendTo(viewers, new PacketPlayOutEntityDestroy(stand.getId()));
    }

    /* Persistente ----------------------------------------------------------------------------------------- */

    @Override
    public Location where() {
        return new Location(stand.world.getWorld(), stand.locX, stand.locY, stand.locZ);
    }

    @Override
    public boolean shownTo(Player player) {
        return viewers.contains(player);
    }

    @Override
    public void showTo(Player player) {
        if (removed || viewers.contains(player)) return;
        viewers.add(player);
        List<Player> one = List.of(player);
        effects.sendTo(one, new PacketPlayOutSpawnEntityLiving(stand),
                new PacketPlayOutEntityMetadata(stand.getId(), stand.getDataWatcher(), true));
        for (int slot = 0; slot < equipment.length; slot++) {
            if (equipment[slot] != null) {
                effects.sendTo(one, new PacketPlayOutEntityEquipment(stand.getId(), slot, CraftItemStack.asNMSCopy(equipment[slot])));
            }
        }
    }

    @Override
    public void hideFrom(Player player) {
        if (viewers.remove(player)) effects.sendTo(List.of(player), new PacketPlayOutEntityDestroy(stand.getId()));
    }

    @Override
    public void forget(Player player) {
        viewers.remove(player);
    }
}

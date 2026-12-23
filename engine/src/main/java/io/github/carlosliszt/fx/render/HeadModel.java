package io.github.carlosliszt.fx.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import io.github.carlosliszt.fx.actor.Actor;
import net.minecraft.server.v1_8_R3.*;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Modelo feito de várias cabeças com textura, cada uma no capacete de um armor stand invisível que só existe no
 * cliente de quem vê o efeito. As cabeças formam um corpo rígido: ao mover, todas giram juntas em volta do centro.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class HeadModel implements Actor, Persistent {

    /**
     * Altura do centro da cabeça (capacete) em relação aos pés de um armor stand de tamanho normal.
     */
    private static final double HEAD_HEIGHT = 1.7;

    private final Effects effects;
    private final Collection<Player> viewers;
    private final EntityArmorStand[] stands;
    private final double[][] offsets;
    private final ItemStack head;
    @Getter(onMethod_ = @Override)
    private boolean removed;

    /**
     * @param anchor  onde o efeito acontece: define quem vê o modelo.
     * @param center  posição inicial do centro do modelo.
     * @param texture valor base64 da textura das cabeças.
     * @param offsets posição de cada cabeça (x, y, z) em relação ao centro.
     */
    static HeadModel spawn(Effects effects, Location anchor, Location center, String texture, double[][] offsets) {
        return spawn(effects, anchor, center, skull(texture), offsets);
    }

    /**
     * Mesmo modelo, com um bloco na cabeça de cada armor stand no lugar da cabeça com textura: cada peça vira um
     * cubo de {@link #CUBE} m com o desenho do bloco, e cubos a essa distância se encaixam sem fresta.
     */
    static HeadModel spawnBlocks(Effects effects, Location anchor, Location center, int id, int data, double[][] offsets) {
        return spawn(effects, anchor, center, new ItemStack(Block.getById(id), 1, data), offsets);
    }

    /**
     * Aresta de um bloco usado como capacete (o jogo o desenha com 10/16 do tamanho).
     */
    public static final double CUBE = 0.625;

    private static HeadModel spawn(Effects effects, Location anchor, Location center, ItemStack head, double[][] offsets) {
        WorldServer world = ((CraftWorld) center.getWorld()).getHandle();

        Collection<Player> viewers = effects.audience(anchor);
        EntityArmorStand[] stands = new EntityArmorStand[offsets.length];

        for (int i = 0; i < offsets.length; i++) {
            EntityArmorStand stand = new EntityArmorStand(world);
            stand.setInvisible(true);
            stand.setGravity(false);
            stands[i] = stand;
        }

        HeadModel model = new HeadModel(effects, viewers, stands, offsets, head);
        model.position(center, 0F);

        for (EntityArmorStand stand : stands) {
            effects.sendTo(viewers,
                    new PacketPlayOutSpawnEntityLiving(stand),
                    new PacketPlayOutEntityEquipment(stand.getId(), 4, head));
        }
        return model;
    }

    /**
     * Cabeça de jogador com a textura em base64, já como item NMS.
     */
    static ItemStack skull(String texture) {
        ItemStack item = new ItemStack(Items.SKULL, 1, 3);
        NBTTagCompound tag = new NBTTagCompound();
        GameProfile profile = new GameProfile(UUID.randomUUID(), null);
        profile.getProperties().put("textures", new Property("textures", texture));
        NBTTagCompound owner = new NBTTagCompound();
        GameProfileSerializer.serialize(owner, profile);
        tag.set("SkullOwner", owner);
        item.setTag(tag);
        return item;
    }

    /**
     * Move o centro do modelo e gira todas as cabeças em volta dele ({@code yaw} em graus).
     */
    public void moveTo(Location center, float yaw) {
        if (removed) return;
        position(center, yaw);
        for (EntityArmorStand stand : stands) {
            effects.sendTo(viewers, new PacketPlayOutEntityTeleport(stand));
        }
    }

    private void position(Location center, float yaw) {
        double radians = Math.toRadians(yaw), cos = Math.cos(radians), sin = Math.sin(radians);
        for (int i = 0; i < stands.length; i++) {
            double[] offset = offsets[i];
            double x = offset[0] * cos - offset[2] * sin;
            double z = offset[0] * sin + offset[2] * cos;
            stands[i].setLocation(center.getX() + x, center.getY() + offset[1] - HEAD_HEIGHT, center.getZ() + z, yaw, 0F);
        }
    }

    @Override
    public void despawn() {
        remove();
    }

    public void remove() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(stands.length);
        int[] ids = new int[stands.length];
        for (int i = 0; i < stands.length; i++) ids[i] = stands[i].getId();
        effects.sendTo(viewers, new PacketPlayOutEntityDestroy(ids));
    }

    /* Persistente ----------------------------------------------------------------------------------------- */

    @Override
    public Location where() {
        EntityArmorStand first = stands[0];
        return new Location(first.world.getWorld(), first.locX, first.locY + HEAD_HEIGHT, first.locZ);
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
        for (EntityArmorStand stand : stands) {
            effects.sendTo(one, new PacketPlayOutSpawnEntityLiving(stand), new PacketPlayOutEntityEquipment(stand.getId(), 4, head));
        }
    }

    @Override
    public void hideFrom(Player player) {
        if (!viewers.remove(player)) return;
        int[] ids = new int[stands.length];
        for (int i = 0; i < stands.length; i++) ids[i] = stands[i].getId();
        effects.sendTo(List.of(player), new PacketPlayOutEntityDestroy(ids));
    }

    @Override
    public void forget(Player player) {
        viewers.remove(player);
    }
}

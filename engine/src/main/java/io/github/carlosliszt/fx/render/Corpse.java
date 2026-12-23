package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.FxVictim;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.v1_8_R3.*;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.v1_8_R3.CraftServer;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.Collection;
import java.util.UUID;

/**
 * Modelo da vítima que fica no lugar da morte durante um efeito de kill final. Só existe no cliente de quem vê
 * o efeito: é um jogador falso com a skin da vítima e armadura de couro na cor do time.
 */
public final class Corpse implements io.github.carlosliszt.fx.actor.Actor {

    private final Effects effects;
    private final EntityPlayer entity;
    private final Collection<Player> viewers;
    private Location location;
    private boolean removed;
    /**
     * A cama falsa embaixo do mundo enquanto o corpo dorme ({@link #sleep()}).
     */
    private BlockPosition sleepBed;
    /**
     * Compensação (x, z) do desenho de quem dorme; {@code null} acordado.
     */
    private double[] sleepShift;

    private Corpse(Effects effects, EntityPlayer entity, Location location) {
        this.effects = effects;
        this.entity = entity;
        this.location = location.clone();
        this.viewers = effects.audience(location);
    }

    /**
     * Mostra o modelo com a skin e o equipamento que a vítima tinha ao morrer. Sem armadura registrada, veste
     * couro na cor do time.
     */
    static Corpse spawn(Effects effects, FxVictim victim, Location location, Color teamColor) {
        WorldServer world = ((CraftWorld) location.getWorld()).getHandle();
        MinecraftServer server = ((CraftServer) Bukkit.getServer()).getServer();

        GameProfile profile = new GameProfile(UUID.randomUUID(), victim.nameTag());
        if (victim.textures() != null) {
            profile.getProperties().put("textures", victim.textures());
        }

        EntityPlayer entity = new EntityPlayer(server, world, profile, new PlayerInteractManager(world));
        entity.listName = new ChatComponentText("");
        entity.setLocation(location.getX(), location.getY(), location.getZ(), location.getYaw(), 0F);
        // Mostra todas as camadas da skin (chapéu, jaqueta, mangas...).
        entity.getDataWatcher().watch(10, (byte) 0x7F);

        Corpse corpse = new Corpse(effects, entity, location);

        effects.sendTo(corpse.viewers,
                new PacketPlayOutPlayerInfo(PacketPlayOutPlayerInfo.EnumPlayerInfoAction.ADD_PLAYER, entity),
                new PacketPlayOutNamedEntitySpawn(entity),
                new PacketPlayOutEntityHeadRotation(entity, (byte) (location.getYaw() * 256F / 360F)));

        org.bukkit.inventory.ItemStack[] armor = victim.armor();
        boolean dressed = armor != null && java.util.Arrays.stream(armor).anyMatch(item -> item != null && item.getType() != Material.AIR);
        if (dressed || (armor != null && !victim.nameTag().isEmpty())) {
            // getArmorContents(): botas, calças, peitoral, capacete -> slots 1 a 4 do pacote.
            for (int i = 0; i < armor.length && i < 4; i++) {
                if (armor[i] != null && armor[i].getType() != Material.AIR) {
                    effects.send(location, new PacketPlayOutEntityEquipment(entity.getId(), i + 1, CraftItemStack.asNMSCopy(armor[i])));
                }
            }
        } else {
            effects.send(location,
                    equipment(entity, 1, Material.LEATHER_BOOTS, teamColor),
                    equipment(entity, 2, Material.LEATHER_LEGGINGS, teamColor),
                    equipment(entity, 3, Material.LEATHER_CHESTPLATE, teamColor));
        }
        if (victim.hand() != null && victim.hand().getType() != Material.AIR) {
            effects.send(location, new PacketPlayOutEntityEquipment(entity.getId(), 0, CraftItemStack.asNMSCopy(victim.hand())));
        }

        // Tira da lista de jogadores depois que o cliente carregou a skin.
        effects.later(20, () -> effects.sendTo(corpse.viewers,
                new PacketPlayOutPlayerInfo(PacketPlayOutPlayerInfo.EnumPlayerInfoAction.REMOVE_PLAYER, entity)));

        return corpse;
    }

    private static PacketPlayOutEntityEquipment equipment(EntityPlayer entity, int slot, Material material, Color color) {
        org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(material);
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        meta.setColor(color);
        item.setItemMeta(meta);
        return new PacketPlayOutEntityEquipment(entity.getId(), slot, CraftItemStack.asNMSCopy(item));
    }

    /**
     * Distância padrão, no chão, entre os pés e a cabeça do corpo deitado.
     */
    public static final double SLEEPING_HEAD_DISTANCE = 1.55;

    public Location getLocation() {
        return location.clone();
    }

    /**
     * Onde está a cabeça do modelo agora: acima dos pés em pé; deitado ({@link #sleep()}), rente ao chão e a
     * {@link #SLEEPING_HEAD_DISTANCE} blocos dos pés, para o lado da cama (o cliente desenha os pés no lugar e a
     * cabeça para a cabeceira).
     */
    public Location head() {
        return head(SLEEPING_HEAD_DISTANCE);
    }

    /**
     * Como {@link #head()}, com a distância entre os pés e a cabeça do corpo deitado escolhida por quem chama.
     */
    public Location head(double sleepingDistance) {
        if (sleepShift == null) return location.clone().add(0, 1.62, 0);
        double scale = sleepingDistance / 1.8;
        return location.clone().add(sleepShift[0] * scale, 0.25, sleepShift[1] * scale);
    }

    /**
     * Move o modelo (para afundar, flutuar...).
     */
    public void moveTo(Location target) {
        if (removed) return;
        location = target.clone();
        double dx = sleepShift == null ? 0 : sleepShift[0], dz = sleepShift == null ? 0 : sleepShift[1];
        entity.setLocation(target.getX() + dx, target.getY(), target.getZ() + dz, target.getYaw(), 0F);
        effects.send(location, new PacketPlayOutEntityTeleport(entity));
    }

    /**
     * Troca o que o modelo usa na cabeça (uma abóbora, por exemplo).
     */
    public void helmet(Material material) {
        if (removed) return;
        effects.send(location, new PacketPlayOutEntityEquipment(entity.getId(), 4,
                CraftItemStack.asNMSCopy(new org.bukkit.inventory.ItemStack(material))));
    }

    /**
     * Animação de dano (pisca vermelho).
     */
    public void hurt() {
        if (removed) return;
        effects.send(location, new PacketPlayOutAnimation(entity, 1));
    }

    /**
     * Balança o braço (golpe, aceno).
     */
    public void swing() {
        if (removed) return;
        effects.send(location, new PacketPlayOutAnimation(entity, 0));
    }

    /**
     * Animação de morte do cliente: o modelo tomba.
     */
    public void fall() {
        if (removed) return;
        effects.send(location,
                new PacketPlayOutEntityEquipment(entity.getId(), 0, null), //workaround for now.
                new PacketPlayOutEntityEquipment(entity.getId(), 1, null), // TODO find a better solution.
                new PacketPlayOutEntityEquipment(entity.getId(), 2, null),
                new PacketPlayOutEntityEquipment(entity.getId(), 3, null),
                new PacketPlayOutEntityEquipment(entity.getId(), 4, null));
        effects.send(location, new PacketPlayOutEntityStatus(entity, (byte) 3));
    }


    /**
     * Deita o corpo dormindo, no lugar onde ele está, sem a animação de morte. Truque do 1.8: o cliente só deita um
     * jogador em cima de uma cama, então ele recebe uma cama falsa no fundo do mundo (y = 0), o pacote de deitar e
     * logo depois o corpo é teleportado de volta (continua deitado). A cama falsa fica lá até o corpo sumir.
     */
    public void sleep() {
        if (removed) return;
        WorldServer world = ((CraftWorld) location.getWorld()).getHandle();
        BlockPosition bed = new BlockPosition(location.getBlockX(), 0, location.getBlockZ());
        EnumDirection facing = EnumDirection.fromAngle(location.getYaw());

        PacketPlayOutBlockChange fakeBed = new PacketPlayOutBlockChange(world, bed);
        fakeBed.block = Blocks.BED.getBlockData().set(BlockBed.FACING, facing).set(BlockBed.PART, BlockBed.EnumBedPart.HEAD);
        effects.sendTo(viewers, fakeBed, new PacketPlayOutBed(entity, bed));

        // De volta ao lugar de verdade, já deitado. O cliente desenha quem dorme 1,8 bloco deslocado para o lado
        // contrário da cama (o "renderOffset" do 1.8); a posição compensa isso para o corpo deitar onde está.
        sleepShift = new double[]{facing.getAdjacentX() * 1.8, facing.getAdjacentZ() * 1.8};
        entity.setLocation(location.getX() + sleepShift[0], location.getY(), location.getZ() + sleepShift[1], location.getYaw(), 0F);
        effects.sendTo(viewers, new PacketPlayOutEntityTeleport(entity));
        effects.later(2, () -> {
            if (!removed) effects.sendTo(viewers, new PacketPlayOutEntityTeleport(entity));
        });
        // A cama falsa tem que ficar enquanto ele dorme: o cliente lê o bloco dela a cada quadro para saber para
        // que lado desenhar o corpo deitado (sem ela, o modelo some). Ela é desfeita junto com o corpo.
        sleepBed = bed;
    }

    /**
     * Coloca o modelo em chamas (só visual).
     */
    public void ignite() {
        if (removed) return;
        entity.getDataWatcher().watch(0, (byte) 0x01);
        effects.send(location, new PacketPlayOutEntityMetadata(entity.getId(), entity.getDataWatcher(), true));
    }

    @Override
    public void despawn() {
        remove();
    }

    public void remove() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(1);
        effects.sendTo(viewers,
                new PacketPlayOutPlayerInfo(PacketPlayOutPlayerInfo.EnumPlayerInfoAction.REMOVE_PLAYER, entity),
                new PacketPlayOutEntityDestroy(entity.getId()));
        if (sleepBed != null) {
            effects.sendTo(viewers, new PacketPlayOutBlockChange(((CraftWorld) location.getWorld()).getHandle(), sleepBed));
            sleepBed = null;
        }
    }
}

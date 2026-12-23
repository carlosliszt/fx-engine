package io.github.carlosliszt.fx.testing;

import com.mojang.authlib.GameProfile;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.WeatherType;
import org.bukkit.World;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.UUID;

/**
 * Jogador de {@link Headless#player}: um {@link CraftPlayer} de verdade (há código que faz o cast, como o que lê o
 * perfil da skin) criado sem construtor, sem entidade nem conexão por trás. Fica parado onde foi posto (ou para
 * onde foi teletransportado), sem nada nas mãos, e ignora mensagens, sons e velocidade.
 */
final class HeadlessPlayer extends CraftPlayer {

    Location position;
    UUID id;
    GameProfile profile;
    Vector velocity;

    private HeadlessPlayer() {
        super(null, null);
    }

    static HeadlessPlayer create(Location at) {
        HeadlessPlayer player = (HeadlessPlayer) Headless.blank(HeadlessPlayer.class);
        player.position = at.clone();
        player.id = UUID.randomUUID();
        player.profile = new GameProfile(player.id, "tester");
        player.velocity = new Vector();
        return player;
    }

    @Override
    public Location getLocation() {
        return position.clone();
    }

    @Override
    public Location getLocation(Location target) {
        if (target == null) return null;
        target.setWorld(position.getWorld());
        target.setX(position.getX());
        target.setY(position.getY());
        target.setZ(position.getZ());
        target.setYaw(position.getYaw());
        target.setPitch(position.getPitch());
        return target;
    }

    @Override
    public Location getEyeLocation() {
        return position.clone().add(0, getEyeHeight(), 0);
    }

    @Override
    public double getEyeHeight() {
        return 1.62;
    }

    @Override
    public double getEyeHeight(boolean ignoreSneaking) {
        return 1.62;
    }

    @Override
    public World getWorld() {
        return position.getWorld();
    }

    @Override
    public boolean teleport(Location location) {
        position = location.clone();
        return true;
    }

    @Override
    public boolean teleport(Location location, PlayerTeleportEvent.TeleportCause cause) {
        return teleport(location);
    }

    @Override
    public boolean teleport(Entity destination) {
        return teleport(destination.getLocation());
    }

    @Override
    public boolean isOnline() {
        return true;
    }

    @Override
    public boolean isValid() {
        return true;
    }

    @Override
    public boolean isDead() {
        return false;
    }

    @Override
    public boolean isSneaking() {
        return false;
    }

    @Override
    public boolean isFlying() {
        return false;
    }

    @Override
    public void setFlying(boolean value) {
    }

    @Override
    public boolean getAllowFlight() {
        return false;
    }

    @Override
    public void setAllowFlight(boolean flight) {
    }

    @Override
    public UUID getUniqueId() {
        return id;
    }

    @Override
    public int getEntityId() {
        return id.hashCode();
    }

    @Override
    public String getName() {
        return "tester";
    }

    @Override
    public String getDisplayName() {
        return "tester";
    }

    @Override
    public GameProfile getProfile() {
        return profile;
    }

    @Override
    public GameMode getGameMode() {
        return GameMode.SURVIVAL;
    }

    @Override
    public boolean isOp() {
        return false;
    }

    @Override
    public boolean hasPermission(String permission) {
        return false;
    }

    @Override
    public double getHealth() {
        return 20;
    }

    @Override
    public double getMaxHealth() {
        return 20;
    }

    @Override
    public Vector getVelocity() {
        return velocity.clone();
    }

    @Override
    public void setVelocity(Vector velocity) {
        this.velocity = velocity.clone();
    }

    @Override
    public float getFallDistance() {
        return 0;
    }

    @Override
    public void setFallDistance(float distance) {
    }

    @Override
    public void sendMessage(String message) {
    }

    @Override
    public void sendMessage(String[] messages) {
    }

    @Override
    public void playSound(Location location, Sound sound, float volume, float pitch) {
    }

    @Override
    public void setPlayerTime(long time, boolean relative) {
    }

    @Override
    public void resetPlayerTime() {
    }

    @Override
    public long getPlayerTime() {
        return 6000;
    }

    @Override
    public long getPlayerTimeOffset() {
        return 0;
    }

    @Override
    public boolean isPlayerTimeRelative() {
        return true;
    }

    @Override
    public void setPlayerWeather(WeatherType type) {
    }

    @Override
    public void resetPlayerWeather() {
    }

    @Override
    public boolean hasPotionEffect(PotionEffectType type) {
        return false;
    }

    @Override
    public boolean addPotionEffect(PotionEffect effect) {
        return true;
    }

    @Override
    public boolean addPotionEffect(PotionEffect effect, boolean force) {
        return true;
    }

    @Override
    public void removePotionEffect(PotionEffectType type) {
    }

    @Override
    public boolean canSee(Player player) {
        return true;
    }

    @Override
    public List<Entity> getNearbyEntities(double x, double y, double z) {
        return List.of();
    }

    @Override
    public ItemStack getItemInHand() {
        return null;
    }

    @Override
    public PlayerInventory getInventory() {
        return (PlayerInventory) Proxy.newProxyInstance(HeadlessPlayer.class.getClassLoader(), new Class<?>[]{PlayerInventory.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getArmorContents" -> new ItemStack[4];
                    case "getContents" -> new ItemStack[36];
                    case "getSize" -> 36;
                    case "getHeldItemSlot" -> 0;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> Headless.defaultValue(method);
                });
    }

    @Override
    public EntityEquipment getEquipment() {
        return (EntityEquipment) Proxy.newProxyInstance(HeadlessPlayer.class.getClassLoader(), new Class<?>[]{EntityEquipment.class},
                (proxy, method, args) -> method.getName().equals("getArmorContents") ? new ItemStack[4] : Headless.defaultValue(method));
    }

    @Override
    public boolean equals(Object other) {
        return this == other;
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "HeadlessPlayer";
    }
}

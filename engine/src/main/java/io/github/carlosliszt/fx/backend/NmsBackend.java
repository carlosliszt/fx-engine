package io.github.carlosliszt.fx.backend;

import net.minecraft.server.v1_8_R3.Packet;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;

/**
 * Backend real: pacotes pela conexão do jogador (1.8 R3).
 */
public final class NmsBackend implements FxBackend {

    @Override
    public void send(Player player, Object packet) {
        if (player instanceof CraftPlayer craft && craft.getHandle().playerConnection != null) {
            craft.getHandle().playerConnection.sendPacket((Packet<?>) packet);
        }
    }

    @Override
    public void sound(Player player, Location location, Sound sound, float volume, float pitch) {
        player.playSound(location, sound, volume, pitch);
    }
}

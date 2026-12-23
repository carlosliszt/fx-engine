package io.github.carlosliszt.fx.backend;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Ponto único por onde a engine fala com o cliente. Em produção é o {@link NmsBackend} (pacotes do 1.8); nos
 * testes, o {@link RecordingBackend} só anota o que seria enviado.
 */
public interface FxBackend {

    /**
     * Envia um pacote do servidor (um {@code net.minecraft.server...Packet}) para o jogador.
     */
    void send(Player player, Object packet);

    void sound(Player player, Location location, Sound sound, float volume, float pitch);
}

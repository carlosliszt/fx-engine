package io.github.carlosliszt.fx.backend;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Backend de teste: não envia nada, só guarda o que seria enviado, na ordem.
 */
public final class RecordingBackend implements FxBackend {

    public record Sent(Player player, Object packet, Sound sound, Location location, float volume, float pitch) {
    }

    private final List<Sent> sent = new ArrayList<>();

    @Override
    public void send(Player player, Object packet) {
        sent.add(new Sent(player, packet, null, null, 0, 0));
    }

    @Override
    public void sound(Player player, Location location, Sound sound, float volume, float pitch) {
        sent.add(new Sent(player, null, sound, location.clone(), volume, pitch));
    }

    public List<Sent> sent() {
        return Collections.unmodifiableList(sent);
    }

    public long packets(Class<?> type) {
        return sent.stream().filter(entry -> type.isInstance(entry.packet())).count();
    }

    public long sounds() {
        return sent.stream().filter(entry -> entry.sound() != null).count();
    }

    public void clear() {
        sent.clear();
    }
}

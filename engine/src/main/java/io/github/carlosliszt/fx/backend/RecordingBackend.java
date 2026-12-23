package io.github.carlosliszt.fx.backend;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Guarda os envios em vez de mandá-los. Para testes.
 */
public final class RecordingBackend implements FxBackend {

    /**
     * @param sound o {@link Sound} ou a chave do som; {@code null} para pacotes
     */
    @Desugar
    public record Sent(Player player, Object packet, Object sound, Location location, float volume, float pitch) {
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

    @Override
    public void sound(Player player, Location location, String key, float volume, float pitch) {
        sent.add(new Sent(player, null, key, location.clone(), volume, pitch));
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

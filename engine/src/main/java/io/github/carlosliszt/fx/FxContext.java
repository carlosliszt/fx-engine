package io.github.carlosliszt.fx;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Onde, para quem e com o quê um efeito toca. Não sabe de onde vem: um minigame, um
 * lobby ou um comando de teste montam o mesmo contexto.
 *
 * @param anchor  ponto de referência (um bloco, uma vítima, um vencedor); {@link #anchor()} sempre devolve uma cópia
 * @param owner   dono do efeito; pode ser nulo
 * @param color   cor do time envolvido
 * @param viewers quem vê; {@code null} para todos perto do efeito (partida real)
 * @param victim  aparência da vítima, nos abates finais; pode ser nulo
 * @param hooks   o que fazer quando o efeito dispara cada sinal (qualquer texto, como {@code "meteor.impact"})
 */
public record FxContext(Location anchor, Player owner, Color color, Collection<Player> viewers,
                        FxVictim victim, Map<String, Runnable> hooks) {

    public FxContext {
        if (anchor == null || anchor.getWorld() == null) {
            throw new IllegalArgumentException("FxContext precisa de uma posição com mundo");
        }
        anchor = anchor.clone();
        color = color == null ? Color.WHITE : color;
        viewers = viewers == null ? null : List.copyOf(viewers);
        hooks = hooks == null ? Map.of() : Map.copyOf(hooks);
    }

    public FxContext(Location anchor, Player owner, Color color, Collection<Player> viewers) {
        this(anchor, owner, color, viewers, null, null);
    }

    @Override
    public Location anchor() {
        return anchor.clone();
    }

    /* Pontos do corpo ----------------------------------------------------------------------------------------- */
    // Do dono agora (o efeito acompanha quem anda); sem dono (testes, cenas sem jogador), saem da âncora.

    /**
     * Pés do dono, ou a âncora.
     */
    public Location feet() {
        return owner != null ? owner.getLocation() : anchor();
    }

    /**
     * Olhos do dono, ou 1,62 bloco acima da âncora (com a direção dela).
     */
    public Location eye() {
        return owner != null ? owner.getEyeLocation() : anchor().add(0, 1.62, 0);
    }

    /**
     * Meio do peito: um pouco abaixo dos olhos, com a mesma direção.
     */
    public Location chest() {
        return eye().subtract(0, 0.42, 0);
    }

    /**
     * Um pouco à frente e à direita dos olhos, na altura da mão (só o giro horizontal do olhar conta).
     */
    public Location hand() {
        Location eye = eye();
        double yaw = Math.toRadians(eye.getYaw());
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        return eye.add(forwardX * 0.8 - forwardZ * 0.35, -0.45, forwardZ * 0.8 + forwardX * 0.35);
    }

    public FxContext withVictim(FxVictim victim) {
        return new FxContext(anchor, owner, color, viewers, victim, hooks);
    }

    public FxContext withHook(String signal, Runnable hook) {
        Map<String, Runnable> copy = new HashMap<>(hooks);
        copy.put(signal, hook);
        return new FxContext(anchor, owner, color, viewers, victim, copy);
    }
}

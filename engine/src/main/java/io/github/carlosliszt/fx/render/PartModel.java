package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.actor.Actor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * Modelo montado com peças no capacete de armor stands invisíveis: blocos (que aparecem como cubos de 0,625) ou
 * cabeças com textura, cada peça com o seu item e tamanho (stand normal ou pequeno, com peças pela metade).
 * <p>
 * O modelo é um corpo rígido com eixos locais <b>direita</b>, <b>cima</b> e <b>frente</b>. {@link #place} gira tudo
 * pelo yaw (em volta do eixo vertical) e pela inclinação (em volta do eixo da direita: positivo leva o topo para a
 * frente): a posição de cada peça e a pose da cabeça do stand giram juntas, então os cubos inclinam de verdade.
 */
public final class PartModel implements Actor {

    /**
     * Altura do pescoço (pivô da pose da cabeça) acima dos pés do stand normal; o pequeno tem a metade.
     */
    private static final double NECK = 1.44;

    /**
     * Uma peça: posição no espaço do modelo e o item do capacete.
     *
     * @param right posição no eixo da direita
     * @param up    posição no eixo de cima
     * @param front posição no eixo da frente
     * @param small stand pequeno (peça com metade do tamanho)
     */
    public record Part(double right, double up, double front, ItemStack item, boolean small) {

        public static Part block(double right, double up, double front, Material material, int data) {
            return new Part(right, up, front, new ItemStack(material, 1, (short) data), false);
        }

        public static Part smallBlock(double right, double up, double front, Material material, int data) {
            return new Part(right, up, front, new ItemStack(material, 1, (short) data), true);
        }

        /**
         * Distância do pescoço até o centro do item no capacete (cabeças ficam um pouco mais altas que blocos).
         */
        double lift() {
            double lift = item.getType() == Material.SKULL_ITEM ? 0.3 : 0.25;
            return small ? lift / 2 : lift;
        }
    }

    private final List<Part> parts = new ArrayList<>();
    private final List<StandActor> stands = new ArrayList<>();
    private double lastPitch = Double.NaN;
    private boolean removed;

    private PartModel() {
    }

    /**
     * Monta o modelo em {@code origin} (sem giro). Peças que não couberem no orçamento de entidades da cena ficam
     * de fora; o modelo segue com o resto.
     */
    public static PartModel spawn(Effects effects, Location origin, List<Part> parts) {
        return spawn(effects, origin, origin, parts);
    }

    /**
     * Como {@link #spawn(Effects, Location, List)}, mas quem vê o modelo é decidido por {@code anchor} (o lugar do
     * efeito, como a cama), não pelo ponto onde ele nasce: um modelo que nasce muito alto continua visível para
     * quem está perto do efeito.
     */
    public static PartModel spawn(Effects effects, Location anchor, Location origin, List<Part> parts) {
        PartModel model = new PartModel();
        for (Part part : parts) {
            StandActor stand = effects.stand(origin, anchor);
            if (stand == null) break;
            stand.small(part.small()).equip(StandActor.Slot.HELMET, part.item());
            model.parts.add(part);
            model.stands.add(stand);
        }
        model.place(origin, origin.getYaw(), 0);
        return model;
    }

    public int size() {
        return stands.size();
    }

    /**
     * Põe o modelo com o ponto (0, 0, 0) em {@code origin}, virado para {@code yaw} (graus, como o do jogo) e
     * inclinado {@code pitch} radianos em volta do eixo da direita.
     */
    public PartModel place(Location origin, double yaw, double pitch) {
        if (removed) return this;
        double radians = Math.toRadians(yaw);
        Vector forward = new Vector(-Math.sin(radians), 0, Math.cos(radians));
        Vector right = new Vector(-Math.cos(radians), 0, -Math.sin(radians));
        double cos = Math.cos(pitch), sin = Math.sin(pitch);
        // O "cima" de cada peça depois de inclinar (é para onde o item sai do pescoço).
        Vector tiltedUp = new Vector(0, cos, 0).add(forward.clone().multiply(sin));

        boolean poseChanged = Double.isNaN(lastPitch) || Math.abs(lastPitch - pitch) > 1.0E-3;
        lastPitch = pitch;
        float degrees = (float) Math.toDegrees(pitch);

        for (int i = 0; i < stands.size(); i++) {
            Part part = parts.get(i);
            double up = part.up() * cos - part.front() * sin;
            double front = part.up() * sin + part.front() * cos;
            Location center = origin.clone()
                    .add(right.clone().multiply(part.right()))
                    .add(0, up, 0)
                    .add(forward.clone().multiply(front));
            Location feet = center.subtract(tiltedUp.clone().multiply(part.lift()))
                    .subtract(0, part.small() ? NECK / 2 : NECK, 0);
            feet.setYaw((float) yaw);
            StandActor stand = stands.get(i);
            if (poseChanged) stand.pose(StandActor.Part.HEAD, degrees, 0, 0);
            stand.moveTo(feet);
        }
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        for (StandActor stand : stands) stand.despawn();
    }
}

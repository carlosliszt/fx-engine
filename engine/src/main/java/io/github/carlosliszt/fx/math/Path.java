package io.github.carlosliszt.fx.math;

import org.bukkit.Location;
import org.bukkit.util.Vector;

/**
 * Caminho percorrido de {@code t = 0} até {@code t = 1}.
 */
@FunctionalInterface
public interface Path {

    Location at(double t);

    /**
     * Reta de {@code from} até {@code to}.
     */
    static Path line(Location from, Location to) {
        Location a = from.clone(), b = to.clone();
        return t -> a.clone().add((b.getX() - a.getX()) * t, (b.getY() - a.getY()) * t, (b.getZ() - a.getZ()) * t);
    }

    /**
     * Arco (bézier quadrática) que sobe {@code height} blocos acima do ponto médio.
     */
    static Path arc(Location from, Location to, double height) {
        Location a = from.clone(), b = to.clone();
        Location control = a.clone().add(b).multiply(0.5).add(0, height, 0);
        return t -> {
            double u = 1 - t;
            return new Location(a.getWorld(),
                    u * u * a.getX() + 2 * u * t * control.getX() + t * t * b.getX(),
                    u * u * a.getY() + 2 * u * t * control.getY() + t * t * b.getY(),
                    u * u * a.getZ() + 2 * u * t * control.getZ() + t * t * b.getZ());
        };
    }

    /**
     * O mesmo caminho percorrido com outra aceleração.
     */
    default Path eased(Ease ease) {
        return t -> at(ease.apply(t));
    }

    /**
     * Vetor horizontal de tamanho {@code distance} no ângulo dado (radianos).
     */
    static Vector horizontal(double angle, double distance) {
        return new Vector(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
    }
}

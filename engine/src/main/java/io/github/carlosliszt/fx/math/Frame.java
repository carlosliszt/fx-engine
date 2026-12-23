package io.github.carlosliszt.fx.math;

import org.bukkit.Location;
import org.bukkit.util.Vector;

/**
 * Referencial deitado no chão: {@code forward} na horizontal, {@code right} à direita dele e {@code up} para
 * cima. Serve para desenhar formas viradas para alguém (um golpe vindo de quem matou, um vórtice de frente).
 */
public record Frame(Vector forward, Vector right, Vector up) {

    /**
     * A partir de uma direção qualquer (só a parte horizontal conta).
     */
    public static Frame facing(Vector direction) {
        Vector forward = direction.clone().setY(0);
        if (forward.lengthSquared() < 1e-6) forward = new Vector(0, 0, 1);
        forward.normalize();
        // Direita de quem olha para "forward" (x leste, z sul).
        Vector right = new Vector(-forward.getZ(), 0, forward.getX());
        return new Frame(forward, right, new Vector(0, 1, 0));
    }

    /**
     * Para onde o yaw (graus, como o do Minecraft) aponta.
     */
    public static Frame yaw(float yaw) {
        double radians = Math.toRadians(yaw);
        return facing(new Vector(-Math.sin(radians), 0, Math.cos(radians)));
    }

    /**
     * De {@code from} olhando para {@code to}.
     */
    public static Frame between(Location from, Location to) {
        return facing(to.toVector().subtract(from.toVector()));
    }

    /**
     * Ponto em coordenadas do referencial: {@code x} para a direita, {@code y} para cima, {@code z} para a frente.
     */
    public Location at(Location origin, double x, double y, double z) {
        return origin.clone().add(right.clone().multiply(x)).add(up.clone().multiply(y)).add(forward.clone().multiply(z));
    }

    /**
     * Vetor (sem posição) em coordenadas do referencial.
     */
    public Vector vector(double x, double y, double z) {
        return right.clone().multiply(x).add(up.clone().multiply(y)).add(forward.clone().multiply(z));
    }
}

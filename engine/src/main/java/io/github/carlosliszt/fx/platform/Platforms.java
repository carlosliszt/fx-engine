package io.github.carlosliszt.fx.platform;

public final class Platforms {

    private Platforms() {
    }

    public static Platform detect() {
        // Only loads the class for the running version.
        String here = Platforms.class.getPackage().getName();
        if (exists("net.minecraft.server.v1_8_R3.MinecraftServer")) return create(here + ".v1_8.LegacyPlatform");
        if (exists("org.bukkit.Particle")) return create(here + ".modern.ModernPlatform");
        throw new UnsupportedOperationException("a fx-engine precisa do Spigot 1.8.8 (v1_8_R3) ou da 1.9 em diante");
    }

    private static boolean exists(String name) {
        try {
            Class.forName(name, false, Platforms.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException exception) {
            return false;
        }
    }

    private static Platform create(String name) {
        try {
            return (Platform) Class.forName(name).getConstructor().newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("não deu para iniciar " + name, exception);
        }
    }
}

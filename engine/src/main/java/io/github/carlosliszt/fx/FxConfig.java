package io.github.carlosliszt.fx;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Configuração do {@code fx.yml}: orçamento e valores de cada efeito.
 *
 * <pre>
 * budget:
 *   particles-per-scene: 600
 *   particles-per-player: 1500
 *   entities-per-scene: 160
 *   blocks-per-scene: 6000
 * effects:
 *   meteor:
 *     height: 26.0
 *     fall-ticks: 20
 * </pre>
 */
public final class FxConfig {

    private static File file;
    /**
     * Última modificação já lida, para detectar edições feitas fora do plugin.
     */
    private static long knownModified;
    private static YamlConfiguration yaml = new YamlConfiguration();
    private static final Map<String, FxParams> params = new HashMap<>();

    private FxConfig() {
    }

    public static synchronized boolean load(File configFile) {
        file = configFile;
        YamlConfiguration loaded = new YamlConfiguration();
        if (file != null && file.exists()) {
            try {
                loaded.load(file);
            } catch (Exception exception) {
                // YAML inválido: mantém os valores atuais e não sobrescreve o arquivo.
                FxEngine.log(exception);
                knownModified = file.lastModified();
                return false;
            }
        }
        yaml = loaded;
        params.clear();
        applyBudget();
        save();
        return true;
    }

    /**
     * Devolve {@code false} se o arquivo não puder ser lido; os valores anteriores são mantidos.
     */
    public static synchronized boolean reload() {
        return load(file);
    }

    private static void applyBudget() {
        ConfigurationSection budget = section("budget");
        FxBudget.configure(
                integer(budget, "particles-per-scene", FxBudget.particlesPerScene()),
                integer(budget, "particles-per-player", FxBudget.particlesPerPlayer()),
                integer(budget, "entities-per-scene", FxBudget.entitiesPerScene()),
                integer(budget, "blocks-per-scene", FxBudget.blocksPerScene()));
    }

    private static int integer(ConfigurationSection section, String key, int fallback) {
        if (!section.contains(key)) section.set(key, fallback);
        return section.getInt(key, fallback);
    }

    static synchronized ConfigurationSection section(String path) {
        ConfigurationSection section = yaml.getConfigurationSection(path);
        return section != null ? section : yaml.createSection(path);
    }

    public static synchronized FxParams params(String effectId) {
        return params.computeIfAbsent(effectId, id -> new FxParams(id, section("effects." + id.replace('.', '_'))));
    }

    static synchronized void save() {
        if (file == null) return;
        try {
            if (file.getParentFile() != null) file.getParentFile().mkdirs();
            yaml.save(file);
            knownModified = file.lastModified();
        } catch (IOException exception) {
            FxEngine.log(exception);
        }
    }

    public static synchronized boolean changedOnDisk() {
        return file != null && file.exists() && file.lastModified() != knownModified;
    }

    public static File file() {
        return file;
    }
}

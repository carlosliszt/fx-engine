package io.github.carlosliszt.fx;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * O {@code fx.yml} (na pasta do plugin): tetos do orçamento e os números de cada efeito.
 *
 * <pre>
 * budget:
 *   particles-per-scene: 600
 *   particles-per-player: 1500
 *   entities-per-scene: 160
 *   blocks-per-scene: 6000
 * effects:
 *   bed_meteor:        # id do efeito com "_" no lugar de "."
 *     height: 26.0
 *     fall-ticks: 20
 * </pre>
 * <p>
 * Cada efeito lê seus valores por {@link FxParams}, sempre com um padrão no código. Um valor que ainda não está no
 * arquivo é escrito nele na primeira vez que o efeito toca, então o arquivo vai mostrando tudo o que dá para
 * ajustar. {@code /fx reload} relê o arquivo sem reiniciar; a próxima execução de cada efeito já usa os valores
 * novos.
 */
public final class FxConfig {

    private static File file;
    /**
     * Data do arquivo na última vez que ele foi lido ou gravado por aqui, para separar as edições de fora.
     */
    private static long knownModified;
    private static YamlConfiguration yaml = new YamlConfiguration();
    private static final Map<String, FxParams> params = new HashMap<>();

    private FxConfig() {
    }

    /**
     * Lê (ou cria) o arquivo. Sem arquivo (testes), fica só em memória.
     */
    public static synchronized boolean load(File configFile) {
        file = configFile;
        YamlConfiguration loaded = new YamlConfiguration();
        if (file != null && file.exists()) {
            try {
                loaded.load(file);
            } catch (Exception exception) {
                // Arquivo quebrado (salvo no meio de uma edição): mantém os valores atuais e não grava por cima,
                // para não apagar o que a pessoa escreveu.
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
     * Relê o arquivo atual. Devolve {@code false} se ele não pôde ser lido (os valores anteriores continuam).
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

    /**
     * Parâmetros de um efeito ({@code effects.<id>}).
     */
    public static synchronized FxParams params(String effectId) {
        return params.computeIfAbsent(effectId, id -> new FxParams(id, section("effects." + id.replace('.', '_'))));
    }

    /**
     * Grava o arquivo (quando há um). Chamado ao carregar e quando um efeito registra um valor novo.
     */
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

    /**
     * {@code true} quando alguém mudou o arquivo fora daqui (num editor) depois da última leitura ou gravação.
     */
    public static synchronized boolean changedOnDisk() {
        return file != null && file.exists() && file.lastModified() != knownModified;
    }

    public static File file() {
        return file;
    }
}

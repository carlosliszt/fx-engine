package io.github.carlosliszt.fx;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

/**
 * Valores ajustáveis de um efeito, lidos do {@code fx.yml}. Todo valor tem um padrão no código; se ainda não
 * estiver no arquivo, o padrão é escrito lá. Cores são texto {@code "#RRGGBB"}.
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class FxParams {

    @Getter
    @Accessors(fluent = true)
    private final String effectId;
    private final ConfigurationSection section;

    private void ensure(String key, Object fallback) {
        synchronized (FxConfig.class) {
            if (!section.contains(key)) {
                section.set(key, fallback);
                FxConfig.save();
            }
        }
    }

    public double num(String key, double fallback) {
        ensure(key, fallback);
        return section.getDouble(key, fallback);
    }

    public int integer(String key, int fallback) {
        ensure(key, fallback);
        return section.getInt(key, fallback);
    }

    public boolean bool(String key, boolean fallback) {
        ensure(key, fallback);
        return section.getBoolean(key, fallback);
    }

    public String text(String key, String fallback) {
        ensure(key, fallback);
        return section.getString(key, fallback);
    }

    public java.awt.Color color(String key, java.awt.Color fallback) {
        return FxColors.awt(color(key, FxColors.bukkit(fallback)));
    }

    public Color color(String key, Color fallback) {
        ensure(key, hex(fallback));
        String value = section.getString(key, hex(fallback)).trim();
        try {
            return Color.fromRGB(Integer.parseInt(value.startsWith("#") ? value.substring(1) : value, 16) & 0xFFFFFF);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    /**
     * Chaves que o efeito já registrou no arquivo, em ordem.
     */
    public List<String> keys() {
        synchronized (FxConfig.class) {
            return new ArrayList<>(section.getKeys(false));
        }
    }

    /**
     * Valor atual como texto, ou {@code null} se a chave não existe.
     */
    public String raw(String key) {
        synchronized (FxConfig.class) {
            Object value = section.get(key);
            return value == null ? null : String.valueOf(value);
        }
    }

    /**
     * Troca um valor que o efeito já registrou, no tipo do valor atual (número inteiro, decimal, sim/não ou texto;
     * cor em {@code #RRGGBB}), e grava o arquivo. A próxima execução do efeito já usa o valor novo.
     *
     * @throws IllegalArgumentException quando a chave não existe ou o valor não serve para o tipo dela
     */
    public void set(String key, String value) {
        synchronized (FxConfig.class) {
            Object current = section.get(key);
            if (current == null) throw new IllegalArgumentException("chave desconhecida: " + key);
            section.set(key, parse(current, value.trim()));
            FxConfig.save();
        }
    }

    private static Object parse(Object current, String value) {
        try {
            if (current instanceof Integer || current instanceof Long) return Integer.parseInt(value);
            if (current instanceof Number) return Double.parseDouble(value.replace(',', '.'));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("esperava um número, veio \"" + value + "\"");
        }
        if (current instanceof Boolean) {
            String lower = value.toLowerCase(java.util.Locale.ROOT);
            if (lower.equals("true") || lower.equals("sim")) return true;
            if (lower.equals("false") || lower.equals("nao") || lower.equals("não")) return false;
            throw new IllegalArgumentException("esperava true ou false, veio \"" + value + "\"");
        }
        String text = String.valueOf(current);
        if (text.matches("#[0-9A-Fa-f]{6}")) {
            String hex = value.startsWith("#") ? value.substring(1) : value;
            if (!hex.matches("[0-9A-Fa-f]{6}")) throw new IllegalArgumentException("esperava uma cor #RRGGBB, veio \"" + value + "\"");
            return "#" + hex.toUpperCase(java.util.Locale.ROOT);
        }
        return value;
    }

    private static String hex(Color color) {
        return String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
    }
}

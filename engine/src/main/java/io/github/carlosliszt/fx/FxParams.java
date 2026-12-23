/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Values of an effect in {@code fx.yml}. Defaults are written to the file when first read. Colors use {@code
 * "#RRGGBB"}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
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

    public Color color(String key, Color fallback) {
        ensure(key, hex(fallback));
        String value = section.getString(key, hex(fallback)).trim();
        try {
            return Color.fromRGB(Integer.parseInt(value.startsWith("#") ? value.substring(1) : value, 16) & 0xFFFFFF);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    public List<String> keys() {
        synchronized (FxConfig.class) {
            return new ArrayList<>(section.getKeys(false));
        }
    }

    public String raw(String key) {
        synchronized (FxConfig.class) {
            Object value = section.get(key);
            return value == null ? null : String.valueOf(value);
        }
    }

    /**
     * Changes a registered value and saves the file.
     *
     * @throws IllegalArgumentException if the key doesn't exist or the value doesn't match its type
     */
    public void set(String key, String value) {
        synchronized (FxConfig.class) {
            Object current = section.get(key);
            if (current == null) throw new IllegalArgumentException("unknown key: " + key);
            section.set(key, parse(current, value.trim()));
            FxConfig.save();
        }
    }

    private static Object parse(Object current, String value) {
        try {
            if (current instanceof Integer || current instanceof Long) return Integer.parseInt(value);
            if (current instanceof Number) return Double.parseDouble(value.replace(',', '.'));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("expected a number, got \"" + value + "\"");
        }
        if (current instanceof Boolean) {
            String lower = value.toLowerCase(Locale.ROOT);
            if (lower.equals("true") || lower.equals("sim")) return true;
            if (lower.equals("false") || lower.equals("nao") || lower.equals("não")) return false;
            throw new IllegalArgumentException("expected true or false, got \"" + value + "\"");
        }
        String text = String.valueOf(current);
        if (text.matches("#[0-9A-Fa-f]{6}")) {
            String hex = value.startsWith("#") ? value.substring(1) : value;
            if (!hex.matches("[0-9A-Fa-f]{6}")) throw new IllegalArgumentException("expected a #RRGGBB color, got \"" + value + "\"");
            return "#" + hex.toUpperCase(Locale.ROOT);
        }
        return value;
    }

    private static String hex(Color color) {
        return String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
    }
}

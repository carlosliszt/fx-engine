/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import org.bukkit.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Reading and writing {@code fx.yml}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class ConfigTest {

    @TempDir
    Path folder;

    @AfterEach
    void tearDown() {
        FxConfig.load(null);
        FxBudget.configure(600, 1500, 160, 6000);
    }

    @Test
    void defaultsAreWrittenAndValuesAreRead() throws Exception {
        File file = folder.resolve("fx.yml").toFile();
        FxConfig.load(file);

        FxParams params = FxConfig.params("demo.meteor");
        assertEquals(26, params.num("height", 26));
        assertEquals(Color.fromRGB(255, 110, 0), params.color("fire", Color.fromRGB(255, 110, 0)));

        String written = Files.readString(file.toPath());
        assertTrue(written.contains("demo_meteor"), written);
        assertTrue(written.contains("height: 26.0"), written);
        assertTrue(written.contains("particles-per-scene"), written);
    }

    @Test
    void reloadPicksUpEditedValues() throws Exception {
        File file = folder.resolve("fx.yml").toFile();
        FxConfig.load(file);
        assertEquals(20, FxConfig.params("demo.meteor").integer("fall-ticks", 20));

        Files.writeString(file.toPath(), """
                budget:
                  particles-per-scene: 123
                effects:
                  demo_meteor:
                    fall-ticks: 35
                    fire: '#00FF00'
                """);
        FxConfig.reload();

        assertEquals(35, FxConfig.params("demo.meteor").integer("fall-ticks", 20));
        assertEquals(Color.LIME, FxConfig.params("demo.meteor").color("fire", Color.RED));
        assertEquals(123, FxBudget.particlesPerScene());
    }

    @Test
    void setKeepsTheTypeOfEachValue() throws Exception {
        File file = folder.resolve("fx.yml").toFile();
        FxConfig.load(file);
        FxParams params = FxConfig.params("demo.meteor");
        params.num("height", 26);
        params.integer("fall-ticks", 20);
        params.bool("shake", true);
        params.color("fire", Color.RED);

        assertEquals(List.of("height", "fall-ticks", "shake", "fire"), params.keys());

        params.set("height", "30,5");
        params.set("fall-ticks", "12");
        params.set("shake", "false");
        params.set("fire", "00ff00");

        assertEquals(30.5, params.num("height", 0));
        assertEquals(12, params.integer("fall-ticks", 0));
        assertFalse(params.bool("shake", true));
        assertEquals(Color.LIME, params.color("fire", Color.RED));
        assertTrue(Files.readString(file.toPath()).contains("fall-ticks: 12"));

        assertThrows(IllegalArgumentException.class, () -> params.set("fall-ticks", "1.5"));
        assertThrows(IllegalArgumentException.class, () -> params.set("fire", "green"));
        assertThrows(IllegalArgumentException.class, () -> params.set("missing", "1"));
        assertFalse(FxConfig.changedOnDisk());
    }

    @Test
    void brokenFileKeepsPreviousValuesAndIsNotOverwritten() throws Exception {
        File file = folder.resolve("fx.yml").toFile();
        FxConfig.load(file);
        FxConfig.params("demo.meteor").integer("fall-ticks", 20);
        FxConfig.params("demo.meteor").set("fall-ticks", "35");

        String broken = "effects:\n  demo_meteor:\n    fall-ticks: [35\n";
        Files.writeString(file.toPath(), broken);
        file.setLastModified(file.lastModified() + 2000);
        assertTrue(FxConfig.changedOnDisk());

        assertFalse(FxConfig.reload());
        assertEquals(35, FxConfig.params("demo.meteor").integer("fall-ticks", 20));
        assertEquals(broken, Files.readString(file.toPath()));
        assertFalse(FxConfig.changedOnDisk());
    }

    @Test
    void invalidColorFallsBack() {
        FxConfig.load(null);
        FxParams params = FxConfig.params("test.color");
        params.text("bad", "nope");
        assertEquals(Color.RED, params.color("bad", Color.RED));
    }
}

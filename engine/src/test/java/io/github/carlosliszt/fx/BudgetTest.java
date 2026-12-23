/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.backend.RecordingBackend;
import net.minecraft.server.v1_8_R3.PacketPlayOutWorldParticles;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Particle and entity limits.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class BudgetTest {

    private RecordingBackend backend;
    private Location anchor;
    private Player viewer;

    @BeforeEach
    void setUp() {
        backend = new RecordingBackend();
        FxEngine.useBackend(backend);
        FxConfig.load(null);
        FxBudget.configure(50, 80, 10, 100);
        FxBudget.newTick();
        World world = Fakes.world();
        anchor = new Location(world, 0, 64, 0);
        viewer = Fakes.player(world, anchor.clone().add(3, 0, 0));
    }

    @AfterEach
    void tearDown() {
        FxBudget.configure(600, 1500, 160, 6000);
        FxEngine.useBackend(null);
    }

    private Scene scene(FxAnimation animation) {
        Scene scene = new Scene(animation, new FxContext(anchor, null, null, List.of(viewer), null, Map.of()));
        scene.build();
        return scene;
    }

    @Test
    void particlesAboveTheSceneLimitAreDropped() {
        Scene scene = scene(Fakes.animation("heavy", (t, c) -> t.during(0, 1, (s, p) -> {
            for (int i = 0; i < 100; i++) s.fx().dust(anchor, Color.RED);
        })));
        scene.update();

        assertEquals(50, backend.packets(PacketPlayOutWorldParticles.class));
        assertEquals(50, scene.stats().dropped());
        assertEquals(50, scene.stats().peakParticles());
    }

    @Test
    void burstCostsItsCount() {
        Scene scene = scene(Fakes.animation("burst", (t, c) -> t.at(0, s -> {
            s.fx().burst(anchor, FxParticle.FLAME, 30, 0.1F, 0F);
            s.fx().burst(anchor, FxParticle.FLAME, 30, 0.1F, 0F);
        })));
        scene.update();

        // 30 + 30 exceeds the limit of 50: the whole second burst is dropped.
        assertEquals(1, backend.packets(PacketPlayOutWorldParticles.class));
        assertEquals(30, scene.stats().dropped());
    }

    @Test
    void sceneLimitResetsEveryTick() {
        Scene scene = scene(Fakes.animation("steady", (t, c) -> t.during(0, 3, (s, p) -> {
            for (int i = 0; i < 40; i++) s.fx().dust(anchor, Color.RED);
        })));
        Fakes.runToEnd(scene, 10);

        assertEquals(120, backend.packets(PacketPlayOutWorldParticles.class));
        assertEquals(0, scene.stats().dropped());
    }

    @Test
    void playerLimitIsSharedBetweenScenes() {
        FxAnimation forty = Fakes.animation("forty", (t, c) -> t.at(0, s -> {
            for (int i = 0; i < 40; i++) s.fx().dust(anchor, Color.RED);
        }));
        Scene first = scene(forty), second = scene(forty), third = scene(forty);
        first.update();
        second.update();
        third.update();

        // The per-player limit is 80 in the same tick: the third scene gets none.
        assertEquals(80, backend.packets(PacketPlayOutWorldParticles.class));
        assertEquals(40, third.stats().dropped());
    }

    @Test
    void entitiesAreCountedForTheWholeScene() {
        Scene scene = scene(Fakes.animation("ents", (t, c) -> {
        }));
        assertTrue(scene.stats().takeEntities(8));
        assertFalse(scene.stats().takeEntities(3));
        scene.stats().releaseEntities(8);
        assertTrue(scene.stats().takeEntities(3));
        assertEquals(8, scene.stats().peakEntities());
    }

    @Test
    void soundsGoThroughTheBackend() {
        Scene scene = scene(Fakes.animation("sound", (t, c) -> t.at(0, s -> s.fx().sound(anchor, Sound.CLICK, 1F, 1F))));
        scene.update();
        assertEquals(1, backend.sounds());
        assertEquals(1, scene.stats().sounds());
    }

    @Test
    void farAwayPlayersSeeNothing() {
        Player far = Fakes.player(anchor.getWorld(), anchor.clone().add(500, 0, 0));
        Scene scene = new Scene(Fakes.animation("far", (t, c) -> t.at(0, s -> s.fx().dust(anchor, Color.RED))),
                new FxContext(anchor, null, null, List.of(far), null, Map.of()));
        scene.build();
        scene.update();
        assertEquals(0, backend.packets(PacketPlayOutWorldParticles.class));
    }
}

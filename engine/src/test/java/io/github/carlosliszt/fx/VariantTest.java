/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.backend.RecordingBackend;
import io.github.carlosliszt.fx.render.Effects;
import io.github.carlosliszt.fx.render.PersistentActors;
import io.github.carlosliszt.fx.testing.Headless;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntityLiving;
import net.minecraft.server.v1_8_R3.PacketPlayOutWorldParticles;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Effects that look different to each viewer.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class VariantTest {

    private RecordingBackend backend;
    private Location anchor;
    private Player modern, legacy;
    private Predicate<Player> isModern;

    @BeforeEach
    void setUp() {
        backend = Headless.install();
        backend.clear();
        anchor = new Location(Headless.world(), 0, Headless.GROUND + 1, 0);
        modern = Headless.player(anchor);
        legacy = Headless.player(anchor.clone().add(2, 0, 0));
        isModern = player -> player == modern;
    }

    @AfterEach
    void tearDown() {
        FxEngine.shutdown();
        PersistentActors.clear();
    }

    private Scene scene() {
        Scene scene = new Scene(Fakes.animation("variant", (t, c) -> t.length(20)),
                new FxContext(anchor, modern, Color.WHITE, List.of(modern, legacy)));
        scene.build();
        return scene;
    }

    private long sentTo(Player player, Class<?> type) {
        return backend.sent().stream().filter(sent -> sent.player() == player && type.isInstance(sent.packet())).count();
    }

    @Test
    void eachViewerGetsOnlyItsVariant() {
        Effects fx = scene().fx();

        fx.only(isModern).dust(anchor, Color.RED);
        assertEquals(1, sentTo(modern, PacketPlayOutWorldParticles.class));
        assertEquals(0, sentTo(legacy, PacketPlayOutWorldParticles.class));

        fx.except(isModern).dust(anchor, Color.RED);
        fx.except(isModern).dust(anchor, Color.RED);
        assertEquals(1, sentTo(modern, PacketPlayOutWorldParticles.class));
        assertEquals(2, sentTo(legacy, PacketPlayOutWorldParticles.class));

        assertEquals(List.of(modern), fx.only(isModern).viewersAt(anchor));
        assertEquals(List.of(modern, legacy), fx.viewersAt(anchor));
    }

    @Test
    void filtersAddUp() {
        Effects fx = scene().fx();
        assertTrue(fx.only(isModern).only(player -> player == legacy).viewersAt(anchor).isEmpty());
        assertSame(fx, fx.only(null));
    }

    @Test
    void actorsStayWithTheirVariantEvenWhenPersistent() {
        Scene scene = scene();
        scene.persist();

        assertNotNull(scene.fx().only(isModern).stand(anchor.clone().add(0, 1, 0)));
        assertEquals(1, sentTo(modern, PacketPlayOutSpawnEntityLiving.class));
        assertEquals(0, sentTo(legacy, PacketPlayOutSpawnEntityLiving.class));

        // The filtered player still doesn't get the stand.
        PersistentActors.refresh();
        assertEquals(0, sentTo(legacy, PacketPlayOutSpawnEntityLiving.class));
        scene.stop();
    }
}

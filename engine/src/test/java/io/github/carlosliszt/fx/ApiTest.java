package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.backend.RecordingBackend;
import io.github.carlosliszt.fx.math.Ease;
import io.github.carlosliszt.fx.timeline.Phase;
import io.github.carlosliszt.fx.timeline.Ref;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Estado nomeado, easing no {@code during}, fases com nome e pontos do corpo no contexto.
 */
class ApiTest {

    private World world;
    private Location anchor;

    @BeforeEach
    void setUp() {
        FxEngine.useBackend(new RecordingBackend());
        FxConfig.load(null);
        world = Fakes.world();
        anchor = new Location(world, 0, 64, 0, 90, 0);
    }

    private Scene scene(FxAnimation animation) {
        Scene scene = new Scene(animation, new FxContext(anchor, null, null, List.of(), null, Map.of()));
        scene.build();
        return scene;
    }

    @Test
    void refsCarryStateBetweenStepsAndShowInTheScene() {
        List<Integer> seen = new ArrayList<>();
        Scene scene = scene(Fakes.animation("t", (t, c) -> {
            Ref<Integer> hits = t.ref("hits", 0);
            Ref<Location> origin = t.ref("origin");
            t.at(0, s -> origin.set(c.anchor()));
            t.during(1, 4, (s, p) -> seen.add(hits.update(value -> value + 1)));
            t.at(4, s -> s.set("done", origin.isSet()));
        }));
        Fakes.runToEnd(scene, 100);

        assertEquals(List.of(1, 2, 3), seen);
        assertEquals(3, (int) scene.get("hits"));
        assertEquals(Boolean.TRUE, scene.get("done"));
        assertSame(scene.ref("hits"), scene.ref("hits"), "o mesmo nome é o mesmo valor");
        assertEquals(List.of("hits", "origin", "done"), scene.state().stream().map(Ref::name).toList());
    }

    @Test
    void duringWithEaseBendsTheProgress() {
        List<Double> linear = new ArrayList<>(), eased = new ArrayList<>();
        Scene scene = scene(Fakes.animation("t", (t, c) -> {
            t.during(0, 4, (s, p) -> linear.add(p));
            t.during(0, 4, Ease.OUT_CUBIC, (s, p) -> eased.add(p));
        }));
        Fakes.runToEnd(scene, 100);

        for (int i = 0; i < linear.size(); i++) {
            assertEquals(Ease.OUT_CUBIC.apply(linear.get(i)), eased.get(i), 1e-9);
        }
        assertEquals(1, eased.get(eased.size() - 1), 1e-9);
        assertTrue(eased.get(0) > linear.get(0));
    }

    @Test
    void namedPhasesShowWhileTheyRun() {
        List<List<String>> phases = new ArrayList<>();
        Phase[] charge = new Phase[1];
        Scene scene = scene(Fakes.animation("t", (t, c) -> {
            charge[0] = t.during(0, 3, (s, p) -> {
            }).named("carga");
            t.during(2, 5, (s, p) -> {
            }).named("feixe");
            t.every(0, 5, 1, (s, p) -> {
            });
        }));
        while (scene.update()) {
            phases.add(scene.phases());
            FxBudget.newTick();
        }

        assertEquals("carga", charge[0].name());
        // Cada update roda um tick (0, 1, 2...); phases() fala do tick que acabou de rodar.
        assertEquals(List.of("carga"), phases.get(0));
        assertEquals(List.of("carga"), phases.get(1));
        assertEquals(List.of("carga", "feixe"), phases.get(2));
        assertEquals(List.of("feixe"), phases.get(3));
    }

    @Test
    void bodyPointsFallBackToTheAnchorWithoutOwner() {
        FxContext context = new FxContext(anchor, null, null, List.of());
        assertEquals(anchor, context.feet());
        assertEquals(65.62, context.eye().getY(), 1e-9);
        assertEquals(65.2, context.chest().getY(), 1e-9);
        // Yaw 90 olha para -x: a mão fica à frente (x menor) e à direita (z menor).
        Location hand = context.hand();
        assertEquals(-0.8, hand.getX(), 1e-9);
        assertEquals(-0.35, hand.getZ(), 1e-9);
        assertEquals(65.17, hand.getY(), 1e-9);
    }
}

# ⛧ fx-engine

**Visual effects engine for Bukkit/Spigot plugins, from 1.8.8 to current versions.** You describe an effect on a
timeline; the engine plays, pauses and speeds it up, limits its cost and cleans everything up at the end.

![Java 8+](https://img.shields.io/badge/Java-8%2B-8b0000?style=flat-square)
![Spigot 1.8.8 to 26.4](https://img.shields.io/badge/Spigot-1.8.8%20to%2026.4-8b0000?style=flat-square)
![MIT](https://img.shields.io/badge/license-MIT-8b0000?style=flat-square)

- **Timeline:** chained phases, easing curves and named state.
- **The world never changes:** items, blocks, armor stands, mobs, holograms and models are purely visual.
- **One codebase, many versions:** the same effect runs on 1.8.8 and on 26.4.
- **Automatic cleanup:** whatever a scene creates is gone when it ends, is stopped or the plugin is disabled.
- **Budget:** particle, entity and block limits per scene, plus a particle limit per player.
- **Live tuning:** each effect's values go to `fx.yml` and can be reloaded while the server is running.
- **Serverless tests:** run a whole effect in a JUnit test.

## An effect

```java
public final class PulseEffect implements FxAnimation {

    @Override
    public String id() {
        return "pulse";
    }

    @Override
    public void build(Timeline t, FxContext c) {
        double radius = t.params().num("radius", 3); // editable in fx.yml

        Phase pulse = t.during(0, 20, Ease.OUT, (scene, progress) ->
                scene.fx().dustRing(c.anchor(), radius * progress, 40, Color.RED));

        t.after(pulse, 5, scene -> scene.fx().sound(c.anchor(), FxSound.LEVEL_UP, 1F, 1F));
    }
}
```

In your plugin:

```java
@Override
public void onEnable() {
    FxEngine.init(this);
    FxEngine.register(new PulseEffect());
}

@Override
public void onDisable() {
    FxEngine.shutdown();
}

void pulse(Player player) {
    // The last argument is the audience; null = everyone nearby.
    FxEngine.getInstance().play(FxEngine.get("pulse"),
            new FxContext(player.getLocation(), player, Color.RED, null));
}
```

The engine is a library, not a plugin: include its classes in your plugin's JAR. It keeps static state, so two plugins
on the same server should use separate copies, preferably with the package relocated.

## Server versions

The engine detects the server on startup and uses the right layer. Effects don't need to know which one it is:

| Server | How it works |
|---|---|
| 1.8.8 | Packets: nothing exists on the server |
| 1.9 and later | Bukkit API only: actors are real entities that aren't saved and can't be interacted with |

Particles, sounds and materials have been renamed over time. Use the engine's types instead of Bukkit's:

```java
scene.fx().burst(location, FxParticle.SMOKE_LARGE, 4, 0.4F, 0.01F);
scene.fx().sound(location, FxSound.EXPLODE, 1F, 1F);
new ItemStack(FxMaterials.of("ENDER_EYE", "EYE_OF_ENDER"));

// Things that only exist in newer versions take a fallback for older ones:
FxParticle soul = FxParticle.of("SOUL_FIRE_FLAME", "FLAME");
```

What looks different in each version:

| Feature | 1.8.8 | 1.9 to 1.17 | 1.18 to 1.21.8 | 1.21.9 and later |
|---|---|---|---|---|
| Actors for a specific audience | Yes | No: everyone nearby sees them | Yes | Yes |
| Victim model (`corpse`) | Player with their skin | Armor stand with their head | Armor stand with their head | Player with their skin |

Particles, sounds and fake blocks only reach the audience in every version. Outside 1.8, the lightning of a private
effect is drawn with particles, and `blockAction` only opens real chests (1.16+).

Declare `api-version: "1.13"` in your `plugin.yml`; 1.8 ignores that line.

## Reacting to an effect

An effect can fire signals, and whoever plays it decides what happens:

```java
FxContext context = new FxContext(location, player, Color.WHITE, null)
        .withHook(MeteorEffect.IMPACT, () -> breakBlocks(location));
```

If the effect declares the signal in `signals()`, it is fired exactly once, even if the scene is interrupted first.

## Testing without a server

```java
Headless.install();
Location anchor = new Location(Headless.world(), 0.5, Headless.GROUND + 1, 0.5);
Player viewer = Headless.player(anchor);

Headless.Run run = Headless.run(new PulseEffect(),
        new FxContext(anchor, viewer, Color.RED, List.of(viewer)), 200);

assertTrue(run.finished());
assertTrue(run.errors().isEmpty());
assertEquals(0, run.stats().dropped()); // nothing dropped by the budget
```

`Headless` is part of the test fixtures: `testImplementation(testFixtures(project(':engine')))`. It runs effects on the
1.8.8 layer.

## Building

You need JDK 17 and the Spigot 1.8.8 server in your local Maven repository. The JAR is compiled to Java 8 bytecode, which
is what older servers can load. The server isn't publicly distributed: generate it once with
[BuildTools](https://www.spigotmc.org/wiki/buildtools/), using Java 8:

```
java -jar BuildTools.jar --rev 1.8.8
```

Then:

```
./gradlew build                 # compiles and tests
./gradlew publishToMavenLocal   # io.github.carlosliszt:fx-engine:1.0.0
./gradlew :compat:compatTest    # checks 19 API versions, from 1.9.4 to 26.4.1
```

`compatTest` also needs JDKs 8, 21 and 25. It checks that everything the engine uses from Bukkit exists in each version
and runs the effects on a simulated server; it doesn't replace testing in game.

## Example plugin

`example/build/libs/fx-example-1.0.0.jar` includes three effects and a command to test them:

| Effect | Shows |
|---|---|
| `helix` | Timeline, easing curves and particles |
| `meteor` | Block model, fake blocks that are restored, and an impact signal |
| `relics` | Fake items and hologram, and particles with physics |

<p align="center">
  <img src="docs/helix.gif" width="560" alt="/fx play helix command: two helices rise and turn into rings"><br><br>
  <img src="docs/meteor.gif" width="560" alt="/fx play meteor command: a meteor falls and leaves a crater"><br><br>
  <img src="docs/relics.gif" width="560" alt="/fx play relics command: items orbit and turn into dust">
</p>

| Command | What it does |
|---|---|
| `/fx play <effect>` or `/fx loop <effect>` | Plays it on the block you are looking at, once or in a loop |
| `/fx speed 0.2`, `/fx pause`, `/fx step 5`, `/fx resume` | Slow motion and tick-by-tick playback |
| `/fx set <effect> [key] [value]` | Lists or changes the effect's values |
| `/fx stats` | Tick, phases and cost of the scene |
| `/fx reload` | Reloads `fx.yml` |

## Limitations

- In the 1.8 family, only `v1_8_R3` (1.8.4 to 1.8.8) is supported.
- From 1.9 on, actors count as server entities, and a plugin that cancels their spawn keeps them from showing up.
- The GIFs were recorded on 1.8. On other versions, effects were checked against the API, but not in game yet.

## License

[MIT](LICENSE)

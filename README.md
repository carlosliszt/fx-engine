# ⛧ fx-engine

**Engine de efeitos visuais para plugins Bukkit/Spigot, da 1.8.8 às versões atuais.** Você descreve o efeito numa linha do tempo; a engine
toca, pausa, acelera, limita o custo e limpa tudo no fim.

![Java 8+](https://img.shields.io/badge/Java-8%2B-8b0000?style=flat-square)
![Spigot 1.8.8 a 26.4](https://img.shields.io/badge/Spigot-1.8.8%20a%2026.4-8b0000?style=flat-square)
![MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-8b0000?style=flat-square)

- **Linha do tempo:** fases encadeadas, curvas de aceleração e estado nomeado.
- **Nada muda no mundo:** itens, blocos, armor stands, mobs, hologramas e modelos são só enfeite.
- **Um código, várias versões:** o mesmo efeito roda na 1.8.8 e na 26.4.
- **Limpeza automática:** o que a cena criou some quando ela acaba, é parada ou o plugin desliga.
- **Orçamento:** tetos de partículas, entidades e blocos por cena e por jogador.
- **Ajuste sem reiniciar:** os números de cada efeito vão para o `fx.yml` e podem ser relidos com o servidor ligado.
- **Testes sem servidor:** rode o efeito inteiro num teste JUnit.

## Um efeito

```java
public final class PulseEffect implements FxAnimation {

    @Override
    public String id() {
        return "pulse";
    }

    @Override
    public void build(Timeline t, FxContext c) {
        double radius = t.params().num("radius", 3); // ajustável no fx.yml

        Phase pulse = t.during(0, 20, Ease.OUT, (scene, progress) ->
                scene.fx().dustRing(c.anchor(), radius * progress, 40, Color.RED));

        t.after(pulse, 5, scene -> scene.fx().sound(c.anchor(), FxSound.LEVEL_UP, 1F, 1F));
    }
}
```

No plugin:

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
    // O último argumento é o público; null = todos que estiverem perto.
    FxEngine.getInstance().play(FxEngine.get("pulse"),
            new FxContext(player.getLocation(), player, Color.RED, null));
}
```

A engine é uma biblioteca, não um plugin: inclua as classes dela no JAR do seu plugin. Ela guarda estado estático, então
dois plugins no mesmo servidor devem usar cópias separadas, de preferência com o pacote realocado.

## Versões do servidor

A engine reconhece o servidor ao ligar e usa a camada certa. O efeito não precisa saber qual é:

| Servidor | Como funciona |
|---|---|
| 1.8.8 | Pacotes: nada existe no servidor |
| 1.9 em diante | Só a API do Bukkit: os atores são entidades reais, que não são salvas e com que ninguém interage |

Partículas, sons e materiais mudaram de nome com o tempo. Use os tipos da engine no lugar dos do Bukkit:

```java
scene.fx().burst(location, FxParticle.SMOKE_LARGE, 4, 0.4F, 0.01F);
scene.fx().sound(location, FxSound.EXPLODE, 1F, 1F);
new ItemStack(FxMaterials.of("ENDER_EYE", "EYE_OF_ENDER"));

// O que só existe em versões novas leva um substituto para as antigas:
FxParticle soul = FxParticle.of("SOUL_FIRE_FLAME", "FLAME");
```

O que muda na aparência conforme a versão:

| Recurso | 1.8.8 | 1.9 a 1.17 | 1.18 a 1.21.8 | 1.21.9 em diante |
|---|---|---|---|---|
| Atores só para um público | Sim | Não: todos em volta veem | Sim | Sim |
| Modelo da vítima (`corpse`) | Jogador com a skin | Armor stand com a cabeça dela | Armor stand com a cabeça dela | Jogador com a skin |

Partículas, sons e blocos falsos vão só para o público em todas as versões. Fora do 1.8, o raio de um efeito privado é
desenhado com partículas, e `blockAction` só abre baús reais (1.16+).

Declare `api-version: "1.13"` no `plugin.yml`; o 1.8 ignora a linha.

## Reagir ao efeito

Um efeito pode disparar sinais, e quem o toca decide o que acontece:

```java
FxContext context = new FxContext(location, player, Color.WHITE, null)
        .withHook(MeteorEffect.IMPACT, () -> breakBlocks(location));
```

Se o efeito declara o sinal em `signals()`, ele é disparado exatamente uma vez, mesmo que a cena seja interrompida antes.

## Testar sem servidor

```java
Headless.install();
Location anchor = new Location(Headless.world(), 0.5, Headless.GROUND + 1, 0.5);
Player viewer = Headless.player(anchor);

Headless.Run run = Headless.run(new PulseEffect(),
        new FxContext(anchor, viewer, Color.RED, List.of(viewer)), 200);

assertTrue(run.finished());
assertTrue(run.errors().isEmpty());
assertEquals(0, run.stats().dropped()); // nada cortado pelo orçamento
```

`Headless` fica nos test fixtures: `testImplementation(testFixtures(project(':engine')))`. Ele roda o efeito na camada da
1.8.8.

## Compilar

Precisa do JDK 17 e do servidor do Spigot 1.8.8 no repositório Maven local. O JAR sai em bytecode do Java 8, que é o que
os servidores antigos leem. O servidor não é distribuído publicamente: gere-o uma vez com o [BuildTools](https://www.spigotmc.org/wiki/buildtools/), usando Java 8:

```
java -jar BuildTools.jar --rev 1.8.8
```

Depois:

```
./gradlew build                 # compila e testa
./gradlew publishToMavenLocal   # io.github.carlosliszt:fx-engine:1.0.0
./gradlew :compat:compatTest    # confere contra a API de 19 versões, da 1.9.4 à 26.4.1
```

O `compatTest` precisa também dos JDKs 8, 21 e 25. Ele confere se tudo o que a engine usa do Bukkit existe em cada versão
e roda os efeitos com um servidor de mentira; não substitui testar no jogo.

## Plugin de exemplo

`example/build/libs/fx-example-1.0.0.jar` traz três efeitos e uma bancada de teste:

| Efeito | Mostra |
|---|---|
| `helix` | Linha do tempo, curvas e partículas |
| `meteor` | Modelo de blocos, blocos falsos que voltam ao normal e sinal de impacto |
| `relics` | Itens e holograma falsos, e partículas com física |

<p align="center">
  <img src="docs/helix.gif" width="560" alt="Comando /fx play helix: duas hélices sobem e viram anéis"><br><br>
  <img src="docs/meteor.gif" width="560" alt="Comando /fx play meteor: um meteoro cai e abre uma cratera"><br><br>
  <img src="docs/relics.gif" width="560" alt="Comando /fx play relics: itens orbitam e viram poeira">
</p>

| Comando | O que faz |
|---|---|
| `/fx play <efeito>` ou `/fx loop <efeito>` | Toca no bloco para onde você olha, uma vez ou em laço |
| `/fx speed 0.2`, `/fx pause`, `/fx step 5`, `/fx resume` | Câmera lenta e avanço tick a tick |
| `/fx set <efeito> [chave] [valor]` | Lista ou troca os valores do efeito |
| `/fx stats` | Tick, fases e custo da cena |
| `/fx reload` | Relê o `fx.yml` |

## Limitações

- Da família 1.8, só a `v1_8_R3` (1.8.4 a 1.8.8).
- Da 1.9 em diante, os atores contam como entidades do servidor, e outro plugin que cancele o nascimento delas os impede de
  aparecer.
- Os GIFs são da 1.8. Nas outras versões os efeitos foram conferidos pela API, ainda não no jogo.

## Licença

[MIT](LICENSE)

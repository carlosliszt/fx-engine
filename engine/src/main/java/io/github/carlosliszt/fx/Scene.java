package io.github.carlosliszt.fx;

import lombok.Getter;
import lombok.experimental.Accessors;

import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.render.Effects;
import io.github.carlosliszt.fx.render.PersistentActors;
import io.github.carlosliszt.fx.timeline.Ref;
import io.github.carlosliszt.fx.timeline.Timeline;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Uma execução de um {@link FxAnimation}: o tick atual, os atores criados, as tarefas repetidas e atrasadas e
 * os sinais ainda pendentes. Quem avança a cena é a {@link FxEngine}, uma vez por tick do servidor (ou mais
 * devagar, com {@link #setSpeed}). A cena acaba quando a linha do tempo terminou e não sobrou nenhuma tarefa.
 */
@Accessors(fluent = true)
public final class Scene {

    /**
     * Cena rodando agora no tick do servidor (montagem ou passo). Um {@link Effects} criado nesse momento fica
     * preso a ela.
     */
    @Getter
    private static Scene current;

    @Getter
    private final FxAnimation animation;
    @Getter
    private final FxContext context;
    @Getter
    private final FxStats stats = new FxStats();
    @Getter
    private final Effects fx;
    private final Timeline timeline;
    private final List<Actor> actors = new ArrayList<>();
    private final Map<Actor, Effects> actorEffects = new IdentityHashMap<>();
    private final Set<String> pending, fired = new HashSet<>();
    private final List<Runnable> endListeners = new ArrayList<>();
    private final List<Ticker> tickers = new ArrayList<>();
    private final List<Delayed> delayed = new ArrayList<>();
    private final Map<String, Ref<?>> state = new LinkedHashMap<>();

    @Getter
    private int tick;
    @Getter
    private double speed = 1;
    private double budget;
    @Getter
    @Accessors(fluent = false)
    private boolean paused, stopped;
    @Getter
    @Accessors(fluent = false)
    private boolean persistent;
    private int queuedSteps;

    private static final class Ticker {
        final int period, duration, start;
        final IntPredicate step;
        int index;

        Ticker(int period, int duration, int start, IntPredicate step) {
            this.period = Math.max(1, period);
            this.duration = duration;
            this.start = start;
            this.step = step;
        }
    }

    private record Delayed(int at, Runnable action) {
    }

    public Scene(FxAnimation animation, FxContext context) {
        this.animation = animation;
        this.context = context;
        this.fx = Effects.forScene(context.viewers(), this);
        this.pending = new HashSet<>(animation.signals());
        this.timeline = new Timeline(this);
    }

    /**
     * Monta a linha do tempo (o efeito já pode criar atores e tarefas aqui).
     */
    public void build() {
        Scene previous = current;
        current = this;
        try {
            animation.build(timeline, context);
        } finally {
            current = previous;
        }
    }

    /**
     * Avança a cena de acordo com a velocidade e a pausa. Devolve {@code false} quando ela terminou.
     */
    public boolean update() {
        if (stopped) return false;

        int steps;
        if (paused) {
            steps = queuedSteps;
            queuedSteps = 0;
        } else {
            budget += speed;
            steps = (int) budget;
            budget -= steps;
        }

        Scene previous = current;
        current = this;
        try {
            for (int i = 0; i < steps && !stopped; i++) {
                if (isFinished()) {
                    stop();
                    break;
                }
                advance();
            }
        } catch (Throwable throwable) {
            FxEngine.log(throwable);
            stop();
        } finally {
            current = previous;
        }

        if (!stopped && isFinished()) stop();
        return !stopped;
    }

    private void advance() {
        stats.rollTick();
        int now = tick;

        try {
            runTick(now);
        } finally {
            // Durante o passo, tick() é o tick que está rodando.
            tick = now + 1;
        }
    }

    private void runTick(int now) {
        timeline.run(now);

        for (Ticker ticker : new ArrayList<>(tickers)) {
            if (stopped) return;
            if ((now - ticker.start) % ticker.period != 0) continue;
            if (ticker.index * ticker.period >= ticker.duration || !ticker.step.test(ticker.index++)) {
                tickers.remove(ticker);
            }
        }

        for (Iterator<Delayed> iterator = new ArrayList<>(delayed).iterator(); iterator.hasNext() && !stopped; ) {
            Delayed task = iterator.next();
            if (task.at() <= now) {
                delayed.remove(task);
                task.action().run();
            }
        }
    }

    private boolean isFinished() {
        return tick >= timeline.length() && tickers.isEmpty() && delayed.isEmpty();
    }

    /**
     * Repetição no relógio da cena (o {@code Effects.repeat} dos efeitos antigos vem parar aqui). O primeiro passo
     * roda no próximo tick da cena.
     */
    public void ticker(int period, int duration, IntPredicate step) {
        if (!stopped) tickers.add(new Ticker(period, duration, tick, step));
    }

    /**
     * Roda {@code action} daqui a {@code ticks} ticks da cena.
     */
    public void later(int ticks, Runnable action) {
        if (!stopped) delayed.add(new Delayed(tick + Math.max(1, ticks), action));
    }

    /**
     * Dispara um sinal uma única vez; chamadas repetidas são ignoradas.
     */
    public void signal(String signal) {
        if (!fired.add(signal)) return;
        pending.remove(signal);
        Runnable hook = context.hooks().get(signal);
        if (hook == null) return;
        try {
            hook.run();
        } catch (Throwable throwable) {
            FxEngine.log(throwable);
        }
    }

    /**
     * Encerra agora: cancela as tarefas, remove os atores (do último para o primeiro) e dispara os sinais que
     * faltaram.
     */
    public void stop() {
        if (stopped) return;
        stopped = true;
        tickers.clear();
        delayed.clear();

        for (int i = actors.size() - 1; i >= 0; i--) {
            try {
                actors.get(i).despawn();
            } catch (Throwable throwable) {
                FxEngine.log(throwable);
            }
        }
        actors.clear();
        actorEffects.clear();

        for (String signal : new ArrayList<>(pending)) {
            signal(signal);
        }

        for (Runnable listener : endListeners) {
            try {
                listener.run();
            } catch (Throwable throwable) {
                FxEngine.log(throwable);
            }
        }
    }

    /* Estado nomeado ----------------------------------------------------------------------------------------- */

    /**
     * Valor com nome desta cena (criado vazio na primeira vez). Os passos da linha do tempo trocam informação por
     * aqui no lugar de arrays de um elemento.
     */
    @SuppressWarnings("unchecked")
    public <T> Ref<T> ref(String name) {
        return (Ref<T>) state.computeIfAbsent(name, key -> new Ref<>(key, null));
    }

    public void set(String name, Object value) {
        this.<Object>ref(name).set(value);
    }

    /**
     * Valor gravado com {@link #set} ou num {@link Ref}; {@code null} se não há.
     */
    @SuppressWarnings("unchecked")
    public <T> T get(String name) {
        Ref<?> ref = state.get(name);
        return ref == null ? null : (T) ref.get();
    }

    /**
     * Todos os valores nomeados, na ordem em que foram criados (para a depuração).
     */
    public Collection<Ref<?>> state() {
        return Collections.unmodifiableCollection(state.values());
    }

    /**
     * Fases com nome ({@code t.during(...).named("carga")}) que cobrem o último tick que rodou.
     */
    public List<String> phases() {
        return timeline.phasesAt(Math.max(0, tick - 1));
    }

    public <A extends Actor> A track(A actor) {
        return track(actor, fx);
    }

    /**
     * Como {@link #track(Actor)}, lembrando o {@link Effects} que criou o ator: numa cena persistente, ele é mandado
     * de novo só ao público desse {@code Effects} (uma variante de {@link Effects#only} continua restrita).
     */
    public <A extends Actor> A track(A actor, Effects effects) {
        if (actor == null) return null;
        if (stopped) {
            actor.despawn();
        } else if (!actors.contains(actor)) {
            Effects owner = effects == null ? fx : effects;
            actors.add(actor);
            actorEffects.put(actor, owner);
            if (persistent) PersistentActors.add(actor, owner);
        }
        return actor;
    }

    /**
     * Chamado quando a cena termina (ou é parada); se ela já terminou, chama na hora.
     */
    public void onEnd(Runnable listener) {
        if (stopped) {
            listener.run();
            return;
        }
        endListeners.add(listener);
    }

    public void setSpeed(double speed) {
        this.speed = Math.max(0.01, Math.min(10, speed));
    }

    public void pause() {
        paused = true;
    }

    public void resume() {
        paused = false;
    }

    /**
     * Com a cena pausada, avança {@code ticks} ticks no próximo tick do servidor.
     */
    public void step(int ticks) {
        paused = true;
        queuedSteps += Math.max(1, ticks);
    }

    /**
     * Torna a cena persistente: ela fica no mapa até ser parada (o mundo descarregar, por exemplo) e os atores
     * dela são mandados de novo a quem chega perto, volta de longe, renasce ou troca de mundo.
     */
    public void persist() {
        if (persistent) return;
        persistent = true;
        for (Actor actor : actors) PersistentActors.add(actor, actorEffects.getOrDefault(actor, fx));
    }

    /**
     * Duração da linha do tempo; efeitos antigos (feitos de repetições) podem passar dela.
     */
    public int length() {
        return timeline.length();
    }

    public int actorCount() {
        return actors.size();
    }

    public int taskCount() {
        return tickers.size() + delayed.size();
    }

    public FxParams params() {
        return FxConfig.params(animation.id());
    }

    public World world() {
        return context.anchor().getWorld();
    }
}

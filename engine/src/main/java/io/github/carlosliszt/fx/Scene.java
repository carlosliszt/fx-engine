package io.github.carlosliszt.fx;

import com.github.bsideup.jabel.Desugar;
import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.render.Effects;
import io.github.carlosliszt.fx.render.PersistentActors;
import io.github.carlosliszt.fx.timeline.Ref;
import io.github.carlosliszt.fx.timeline.Timeline;
import lombok.Getter;
import lombok.experimental.Accessors;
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
 * Execução de um {@link FxAnimation}. Termina quando a linha do tempo acaba e não há mais tarefas.
 */
@Accessors(fluent = true)
public final class Scene {

    /**
     * Cena em execução; {@link Effects} criados durante ela são associados a ela.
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

    @Desugar
    private record Delayed(int at, Runnable action) {
    }

    public Scene(FxAnimation animation, FxContext context) {
        this.animation = animation;
        this.context = context;
        this.fx = Effects.forScene(context.viewers(), this);
        this.pending = new HashSet<>(animation.signals());
        this.timeline = new Timeline(this);
    }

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
     * Devolve {@code false} quando a cena termina.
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
     * O primeiro passo roda no próximo tick da cena.
     */
    public void ticker(int period, int duration, IntPredicate step) {
        if (!stopped) tickers.add(new Ticker(period, duration, tick, step));
    }

    public void later(int ticks, Runnable action) {
        if (!stopped) delayed.add(new Delayed(tick + Math.max(1, ticks), action));
    }

    /**
     * Cada sinal é disparado uma única vez.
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
     * Remove os atores e dispara os sinais pendentes.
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

    /**
     * Valor compartilhado entre os passos da cena.
     */
    @SuppressWarnings("unchecked")
    public <T> Ref<T> ref(String name) {
        return (Ref<T>) state.computeIfAbsent(name, key -> new Ref<>(key, null));
    }

    public void set(String name, Object value) {
        this.<Object>ref(name).set(value);
    }

    /**
     * {@code null} se não houver valor.
     */
    @SuppressWarnings("unchecked")
    public <T> T get(String name) {
        Ref<?> ref = state.get(name);
        return ref == null ? null : (T) ref.get();
    }

    public Collection<Ref<?>> state() {
        return Collections.unmodifiableCollection(state.values());
    }

    public List<String> phases() {
        return timeline.phasesAt(Math.max(0, tick - 1));
    }

    public <A extends Actor> A track(A actor) {
        return track(actor, fx);
    }

    /**
     * Em cenas persistentes, o ator só é reenviado ao público de {@code Effects}.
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
     * Se a cena já terminou, chama na hora.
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

    public void step(int ticks) {
        paused = true;
        queuedSteps += Math.max(1, ticks);
    }

    /**
     * A cena fica ativa até ser parada, e os atores são reenviados a quem chegar depois.
     */
    public void persist() {
        if (persistent) return;
        persistent = true;
        for (Actor actor : actors) PersistentActors.add(actor, actorEffects.getOrDefault(actor, fx));
    }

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

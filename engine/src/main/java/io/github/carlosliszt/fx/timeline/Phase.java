package io.github.carlosliszt.fx.timeline;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * Trecho da linha do tempo, em ticks: começa em {@code start} e acaba antes de {@code end}. Serve para encadear
 * fases sem recalcular números: {@code t.at(fall.end(), ...)}, {@code t.after(fall, 10, ...)}.
 * <p>
 * Com {@link #named(String)}, o trecho ganha um nome que aparece na depuração ({@code /fx}): a barra de ação mostra
 * as fases que estão rodando.
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
@Accessors(fluent = true)
public final class Phase {

    @Getter
    private final int start, end;
    private final Timeline.Cue cue;

    public Phase(int start, int end) {
        this(start, end, null);
    }

    public int length() {
        return end - start;
    }

    /**
     * Dá um nome ao trecho, para a depuração. Devolve o próprio trecho.
     */
    public Phase named(String name) {
        if (cue != null) cue.name = name;
        return this;
    }

    /**
     * Nome dado em {@link #named(String)}, ou {@code null}.
     */
    public String name() {
        return cue == null ? null : cue.name;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Phase phase && phase.start == start && phase.end == end;
    }

    @Override
    public int hashCode() {
        return 31 * start + end;
    }

    @Override
    public String toString() {
        String name = name();
        return (name == null ? "Phase" : name) + "[" + start + ", " + end + ")";
    }
}

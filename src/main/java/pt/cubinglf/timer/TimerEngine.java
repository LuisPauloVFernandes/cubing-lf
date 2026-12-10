package pt.cubinglf.timer;

import java.util.function.LongSupplier;

import pt.cubinglf.model.Penalty;

/**
 * Máquina de estados do cronómetro, independente da interface.
 *
 * <p>Fluxo com inspeção: carregar e largar a tecla inicia os 15 s de inspeção; manter a tecla
 * premida pelo menos {@link #HOLD_NANOS} deixa o cronómetro pronto; largar inicia a contagem;
 * qualquer tecla pára. Começar depois dos 15 s dá +2, depois dos 17 s dá DNF.
 */
public final class TimerEngine {

    public enum State { IDLE, INSPECTION, HOLDING, READY, RUNNING, STOPPED }

    /** Recebe o resultado de cada solve terminado. */
    @FunctionalInterface
    public interface Listener {
        void solved(long timeMillis, Penalty penalty);
    }

    public static final long HOLD_NANOS = 300_000_000L;
    public static final long INSPECTION_NANOS = 15_000_000_000L;
    public static final long DNF_LIMIT_NANOS = 17_000_000_000L;

    private final LongSupplier clock;
    private Listener listener = (t, p) -> { };
    private boolean inspectionEnabled = true;

    private State state = State.IDLE;
    private boolean armed;
    private boolean inspecting;
    private long inspectionStart;
    private long holdStart;
    private long runStart;
    private long lastTimeNanos;
    private Penalty startPenalty = Penalty.NONE;

    /** @param clock fonte de tempo em nanossegundos (normalmente {@code System::nanoTime}) */
    public TimerEngine(LongSupplier clock) {
        this.clock = clock;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setInspectionEnabled(boolean enabled) {
        this.inspectionEnabled = enabled;
    }

    public boolean isInspectionEnabled() {
        return inspectionEnabled;
    }

    /** Estado atual (passa de HOLDING para READY quando o tempo de espera é cumprido). */
    public State state() {
        promote(clock.getAsLong());
        return state;
    }

    public boolean isInspecting() {
        return inspecting;
    }

    /** Tecla premida. Durante a contagem, pára o cronómetro. */
    public void press() {
        long now = clock.getAsLong();
        promote(now);
        switch (state) {
            case IDLE -> {
                if (inspectionEnabled) {
                    armed = true;
                } else {
                    state = State.HOLDING;
                    holdStart = now;
                }
            }
            case INSPECTION -> {
                state = State.HOLDING;
                holdStart = now;
            }
            case RUNNING -> stop(now);
            default -> { }
        }
    }

    /** Tecla largada. */
    public void release() {
        long now = clock.getAsLong();
        promote(now);
        switch (state) {
            case IDLE -> {
                if (armed) {
                    armed = false;
                    inspecting = true;
                    inspectionStart = now;
                    state = State.INSPECTION;
                }
            }
            case HOLDING -> state = inspecting ? State.INSPECTION : State.IDLE;
            case READY -> start(now);
            case STOPPED -> state = State.IDLE;
            default -> { }
        }
    }

    /** Desiste de segurar a tecla sem iniciar (por exemplo, a janela perdeu o foco). */
    public void abortHold() {
        armed = false;
        if (state == State.HOLDING || state == State.READY) {
            state = inspecting ? State.INSPECTION : State.IDLE;
        }
    }

    /** Cancela a inspeção ou a espera e volta ao início. Não afeta uma contagem em curso. */
    public void cancel() {
        if (state != State.RUNNING) {
            state = State.IDLE;
            inspecting = false;
            armed = false;
        }
    }

    // ------------------------------------------------------------ cronómetro externo (Stackmat)

    /**
     * Um cronómetro externo começou a contar e já vai em {@code externalMillis}. Termina a inspeção,
     * se estiver a decorrer (com +2 ou DNF se passou dos 15 s ou 17 s), e passa a contar.
     */
    public void externalStart(long externalMillis) {
        long now = clock.getAsLong();
        if (state == State.STOPPED) {
            state = State.IDLE;
        }
        armed = false;
        start(now - externalMillis * 1_000_000);
    }

    /** Acerta a contagem pelo tempo do cronómetro externo (só corrige desvios maiores que 30 ms). */
    public void externalSync(long externalMillis) {
        if (state == State.RUNNING) {
            long now = clock.getAsLong();
            long expected = now - externalMillis * 1_000_000;
            if (Math.abs(expected - runStart) > 30_000_000L) {
                runStart = expected;
            }
        }
    }

    /** O cronómetro externo parou com o tempo indicado: regista o solve com esse tempo. */
    public void externalStop(long timeMillis) {
        if (state == State.RUNNING) {
            lastTimeNanos = timeMillis * 1_000_000;
            state = State.STOPPED;
            listener.solved(timeMillis, startPenalty);
        }
    }

    /** O cronómetro externo foi reposto a zero: fica pronto para o próximo solve. */
    public void externalReset() {
        if (state == State.STOPPED) {
            state = State.IDLE;
        }
    }

    /** Tempo da contagem em curso, ou do último solve quando parado. */
    public long elapsedMillis() {
        long nanos = state == State.RUNNING ? clock.getAsLong() - runStart : lastTimeNanos;
        return nanos / 1_000_000;
    }

    /** Tempo decorrido de inspeção (0 se não estiver em inspeção). */
    public long inspectionElapsedMillis() {
        return inspecting ? (clock.getAsLong() - inspectionStart) / 1_000_000 : 0;
    }

    private void promote(long now) {
        if (state == State.HOLDING && now - holdStart >= HOLD_NANOS) {
            state = State.READY;
        }
    }

    private void start(long now) {
        if (inspecting) {
            long used = now - inspectionStart;
            startPenalty = used > DNF_LIMIT_NANOS ? Penalty.DNF
                    : used > INSPECTION_NANOS ? Penalty.PLUS_TWO
                    : Penalty.NONE;
        } else {
            startPenalty = Penalty.NONE;
        }
        inspecting = false;
        runStart = now;
        state = State.RUNNING;
    }

    private void stop(long now) {
        lastTimeNanos = now - runStart;
        state = State.STOPPED;
        listener.solved(lastTimeNanos / 1_000_000, startPenalty);
    }
}

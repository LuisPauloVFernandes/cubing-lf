package pt.cubinglf.timer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import pt.cubinglf.model.Penalty;
import pt.cubinglf.timer.TimerEngine.State;

class TimerEngineTest {

    private long now;
    private TimerEngine engine;
    private Long solvedTime;
    private Penalty solvedPenalty;

    @BeforeEach
    void setUp() {
        now = 1_000_000_000L;
        engine = new TimerEngine(() -> now);
        engine.setListener((t, p) -> {
            solvedTime = t;
            solvedPenalty = p;
        });
    }

    private void advanceMs(long ms) {
        now += ms * 1_000_000L;
    }

    @Test
    void stackmatComInspecaoAtrasadaDaMais2EUsaOTempoDoStackmat() {
        engine.press();
        engine.release(); // começa a inspeção
        advanceMs(16_000);
        engine.externalStart(40); // o Stackmat já vai em 0.04
        assertEquals(TimerEngine.State.RUNNING, engine.state());
        advanceMs(5_000);
        assertEquals(5_040, engine.elapsedMillis());
        engine.externalSync(5_100); // desvio de 60 ms: acerta
        assertEquals(5_100, engine.elapsedMillis());
        engine.externalStop(12_345);
        assertEquals(12_345L, solvedTime);
        assertEquals(Penalty.PLUS_TWO, solvedPenalty);
        assertEquals(TimerEngine.State.STOPPED, engine.state());
        engine.externalReset();
        assertEquals(TimerEngine.State.IDLE, engine.state());
    }

    @Test
    void stackmatSemInspecao() {
        engine.setInspectionEnabled(false);
        engine.externalStart(0);
        advanceMs(3_000);
        engine.externalStop(3_010);
        assertEquals(3_010L, solvedTime);
        assertEquals(Penalty.NONE, solvedPenalty);
    }

    @Test
    void semInspecaoPrecisaDeSegurarAntesDeComecar() {
        engine.setInspectionEnabled(false);
        engine.press();
        assertEquals(State.HOLDING, engine.state());
        advanceMs(100);
        engine.release(); // largou cedo demais
        assertEquals(State.IDLE, engine.state());

        engine.press();
        advanceMs(300);
        assertEquals(State.READY, engine.state());
        engine.release();
        assertEquals(State.RUNNING, engine.state());
        advanceMs(12_345);
        engine.press();
        assertEquals(State.STOPPED, engine.state());
        assertEquals(12_345L, solvedTime);
        assertEquals(Penalty.NONE, solvedPenalty);
        engine.release();
        assertEquals(State.IDLE, engine.state());
    }

    @Test
    void largarDepoisDoTempoDeEsperaIniciaMesmoSemConsultarOEstado() {
        engine.setInspectionEnabled(false);
        engine.press();
        advanceMs(400);
        engine.release();
        assertEquals(State.RUNNING, engine.state());
    }

    private void runWithInspection(long inspectionMs) {
        engine.press();
        engine.release();
        assertEquals(State.INSPECTION, engine.state());
        advanceMs(inspectionMs - 300);
        engine.press();
        advanceMs(300);
        engine.release();
        assertEquals(State.RUNNING, engine.state());
        advanceMs(10_000);
        engine.press();
    }

    @Test
    void inspecaoDentroDos15sNaoPenaliza() {
        runWithInspection(14_000);
        assertEquals(Penalty.NONE, solvedPenalty);
        assertEquals(10_000L, solvedTime);
    }

    @Test
    void inspecaoEntre15e17sDaMaisDois() {
        runWithInspection(16_000);
        assertEquals(Penalty.PLUS_TWO, solvedPenalty);
    }

    @Test
    void inspecaoAcimaDe17sDaDnf() {
        runWithInspection(17_500);
        assertEquals(Penalty.DNF, solvedPenalty);
    }

    @Test
    void largarCedoDuranteInspecaoVoltaAInspecao() {
        engine.press();
        engine.release();
        engine.press();
        advanceMs(100);
        engine.release();
        assertEquals(State.INSPECTION, engine.state());
        assertNull(solvedTime);
    }

    @Test
    void cancelarVoltaAoInicio() {
        engine.press();
        engine.release();
        engine.cancel();
        assertEquals(State.IDLE, engine.state());
        assertEquals(0, engine.inspectionElapsedMillis());
    }

    @Test
    void perderFocoComTeclaPremidaNaoInicia() {
        engine.setInspectionEnabled(false);
        engine.press();
        advanceMs(500);
        engine.abortHold();
        engine.release();
        assertEquals(State.IDLE, engine.state());
    }
}

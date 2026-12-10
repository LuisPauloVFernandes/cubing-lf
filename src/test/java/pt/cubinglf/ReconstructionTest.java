package pt.cubinglf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import pt.cubinglf.model.Penalty;
import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.Solve;
import pt.cubinglf.puzzle.Reconstruction;

class ReconstructionTest {

    @Test
    void cuboComComentariosEFatias() {
        Reconstruction.Result r = Reconstruction.check(Puzzle.CUBE_3, "R U R' U'",
                "// desfaz o comutador\n[U, R] // = U R U' R'\nM M'");
        assertNull(r.error());
        assertTrue(r.solves());
        assertEquals(6, r.count(), "STM: 4 voltas + M + M'");
        assertEquals(1.5, r.tps(4000), 1e-9);
        assertTrue(r.counts().startsWith("8 HTM"), r.counts());
    }

    @Test
    void naoResolveEErro() {
        assertFalse(Reconstruction.check(Puzzle.CUBE_3, "R", "U").solves());
        assertNotNull(Reconstruction.check(Puzzle.CUBE_3, "R", "Q").error());
        assertTrue(Reconstruction.check(Puzzle.CUBE_3_OH, "R", "R'").solves(), "OH usa o modelo do 3x3");
    }

    @Test
    void outrosPuzzles() {
        Reconstruction.Result p = Reconstruction.check(Puzzle.PYRAMINX, "R U l", "l' U' R' // fim");
        assertNull(p.error(), p.error());
        assertTrue(p.solves());
        assertEquals(3, p.count());
        assertNotNull(Reconstruction.check(Puzzle.SKEWB, "R U", "[R, U]").error(), "comutadores só nos cubos");
        assertFalse(Reconstruction.supports(Puzzle.SQUARE_1));
        assertFalse(Reconstruction.supports(Puzzle.CLOCK));
    }

    @Test
    void soNasModalidadesCertas() {
        Solve s = new Solve(Puzzle.CUBE_3, 0, 10_000, Penalty.NONE, "R").withDetail("R'");
        assertEquals("R'", s.reconstruction());
        Solve f = new Solve(Puzzle.CUBE_3_FMC, 0, 1000, Penalty.NONE, "R").withDetail("R'");
        assertEquals("", f.reconstruction(), "no FMC o detalhe é a solução oficial, não uma reconstrução");
        assertEquals("1 STM · 0.10 TPS", Reconstruction.summary(Puzzle.CUBE_3, "R", "R'", 10_000));
    }
}

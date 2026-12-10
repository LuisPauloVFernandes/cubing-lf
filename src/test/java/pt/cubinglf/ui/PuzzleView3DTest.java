package pt.cubinglf.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import javafx.geometry.Point3D;
import javafx.scene.transform.Rotate;

import org.junit.jupiter.api.Test;

import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzle.Turn;
import pt.cubinglf.puzzle.StickerPuzzles;
import pt.cubinglf.puzzle.Vec3;

/** A rotação animada (Rotate do JavaFX) tem de levar cada autocolante ao mesmo sítio que o movimento. */
class PuzzleView3DTest {

    private static void check(StickerPuzzle p, String... tokens) {
        for (String token : tokens) {
            List<Turn> turns = p.turns(token);
            assertEquals(1, turns.size(), token);
            Turn t = turns.get(0);
            Vec3 k = t.axis().normalize();
            Rotate r = new Rotate(Math.toDegrees(PuzzleView3D.rotationDegreesSign() * t.angle()),
                    new Point3D(k.x(), k.y(), k.z()));
            int[] perm = p.perm(token);
            int moved = 0;
            for (int s = 0; s < p.size(); s++) {
                if (!p.moves(s, t)) {
                    assertEquals(s, perm[s]);
                    continue;
                }
                moved++;
                Vec3 c = p.center(s);
                Point3D q = r.transform(c.x(), c.y(), c.z());
                Vec3 target = p.center(perm[s]);
                assertTrue(new Vec3(q.getX(), q.getY(), q.getZ()).sub(target).length() < 1e-6, token + " autocolante " + s);
            }
            assertTrue(moved > 0, token);
        }
    }

    @Test
    void cubos() {
        check(StickerPuzzles.cube(3), "R", "U'", "F2", "L", "D'", "B2");
        check(StickerPuzzles.cube(5), "Rw", "3Uw'", "Fw2");
    }

    @Test
    void outrosPuzzles() {
        check(StickerPuzzles.pyraminx(), "U", "l'", "R", "b");
        check(StickerPuzzles.skewb(), "R", "U'", "L", "B'");
        check(StickerPuzzles.megaminx(), "R++", "D--", "U", "U'");
    }
}

package pt.cubinglf.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class ScrambleTextTest {

    @Test
    void tokensEPrefixos() {
        List<String> t = ScrambleText.tokens("R++ D-- U\nR-- D++ U'");
        assertEquals(List.of("R++", "D--", "U", "R--", "D++", "U'"), t);
        assertEquals("", ScrambleText.prefix(t, 0));
        assertEquals("R++ D-- U", ScrambleText.prefix(t, 3));
        assertEquals(String.join(" ", t), ScrambleText.prefix(t, 99));
        assertEquals(List.of("(1,0)", "/", "(-3,3)", "/"), ScrambleText.tokens("(1,0) / (-3,3) /"));
    }
}

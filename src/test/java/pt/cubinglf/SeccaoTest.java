package pt.cubinglf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

import pt.cubinglf.ui.Seccao;

class SeccaoTest {

    @Test
    void temQuatroSeccoesComTexto() {
        assertEquals(4, Seccao.values().length);
        for (Seccao s : Seccao.values()) {
            assertFalse(s.nome().isBlank());
            assertFalse(s.descricao().isBlank());
        }
    }
}

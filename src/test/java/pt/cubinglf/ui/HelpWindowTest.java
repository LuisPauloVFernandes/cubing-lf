package pt.cubinglf.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class HelpWindowTest {

    @Test
    void manualTemOsCapitulos() {
        List<HelpWindow.Chapter> c = HelpWindow.load();
        List<String> titles = c.stream().map(HelpWindow.Chapter::title).toList();
        for (String t : List.of("Início rápido", "Cronometrar", "Modalidades", "Reconstrução e TPS",
                "Atalhos de teclado", "Dados e cópias de segurança")) {
            assertTrue(titles.contains(t), "falta o capítulo " + t + " em " + titles);
        }
        c.forEach(ch -> assertFalse(ch.lines().stream().allMatch(String::isBlank), ch.title() + " está vazio"));
        assertTrue(c.stream().anyMatch(ch -> ch.matches("tps")), "a procura ignora maiúsculas");
        assertTrue(c.stream().anyMatch(ch -> ch.matches("Enter termina")), "a procura ignora os ** do negrito");
    }
}

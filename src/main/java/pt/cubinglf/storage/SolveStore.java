package pt.cubinglf.storage;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import pt.cubinglf.model.Penalty;
import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.Solve;
import pt.cubinglf.model.TimeFormat;
import pt.cubinglf.model.TrainingMode;

/**
 * Guarda todos os solves num ficheiro de texto separado por tabulações.
 * Formato: puzzle, data (epoch ms), tempo (ms), penalização, scramble, sessão, comentário, modo, cubo,
 * detalhe (solução do FMC ou resultado do Multi-cegas). As últimas colunas são opcionais, para ler os ficheiros antigos.
 */
public final class SolveStore {

    private static final String HEADER = "puzzle\tdata\ttempo_ms\tpenalizacao\tscramble\tsessao\tcomentario\tmodo\tcubo\tdetalhe";

    private final Path file;
    private final List<Solve> solves = new ArrayList<>();

    public SolveStore(Path file) {
        this.file = file;
    }

    public Path file() {
        return file;
    }

    /** Lê o ficheiro. Linhas inválidas são ignoradas; devolve quantas foram ignoradas. */
    public int load() throws IOException {
        solves.clear();
        if (!Files.exists(file)) {
            return 0;
        }
        int skipped = 0;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (line.isBlank() || line.startsWith("puzzle\t")) {
                continue;
            }
            String[] f = line.split("\t", -1);
            try {
                solves.add(new Solve(
                        Puzzle.valueOf(f[0]),
                        Long.parseLong(f[1]),
                        Long.parseLong(f[2]),
                        Penalty.valueOf(f[3]),
                        unescape(f[4]),
                        f.length > 5 && !f[5].isEmpty() ? Integer.parseInt(f[5]) : 1,
                        f.length > 6 ? unescape(f[6]) : "",
                        f.length > 7 ? f[7] : "",
                        f.length > 8 ? f[8] : "",
                        f.length > 9 ? unescape(f[9]) : ""));
            } catch (RuntimeException e) {
                skipped++;
            }
        }
        return skipped;
    }

    /** Grava tudo num ficheiro temporário e substitui o original, para não o corromper. */
    public void save() throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (BufferedWriter w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            w.write(HEADER);
            w.newLine();
            for (Solve s : solves) {
                w.write(s.puzzle().name() + '\t' + s.timestamp() + '\t' + s.timeMillis() + '\t'
                        + s.penalty().name() + '\t' + escape(s.scramble()) + '\t' + s.session() + '\t'
                        + escape(s.comment()) + '\t' + s.mode() + '\t' + s.cube() + '\t' + escape(s.detail()));
                w.newLine();
            }
        }
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /** Solves de um puzzle, em ordem cronológica. */
    public List<Solve> forPuzzle(Puzzle puzzle) {
        return solves.stream().filter(s -> s.puzzle() == puzzle).toList();
    }

    /** Solves de um puzzle num modo de treino, em ordem cronológica. */
    public List<Solve> forMode(Puzzle puzzle, TrainingMode mode) {
        return solves.stream().filter(s -> s.puzzle() == puzzle && s.mode().equals(mode.code())).toList();
    }

    /** Solves de uma sessão (de um puzzle e modo), em ordem cronológica. */
    public List<Solve> forSession(Puzzle puzzle, TrainingMode mode, int session) {
        return forMode(puzzle, mode).stream().filter(s -> s.session() == session).toList();
    }

    /** Solves de uma sessão no modo oficial. */
    public List<Solve> forSession(Puzzle puzzle, int session) {
        return forSession(puzzle, TrainingMode.OFFICIAL, session);
    }

    /** Todos os solves feitos com um cubo da coleção, em ordem cronológica. */
    public List<Solve> forCube(String cubeId) {
        return solves.stream().filter(s -> s.cube().equals(cubeId)).toList();
    }

    /** Maior número de sessão usado num puzzle e modo (1 se ainda não houver solves). */
    public int lastSession(Puzzle puzzle, TrainingMode mode) {
        return forMode(puzzle, mode).stream().mapToInt(Solve::session).max().orElse(1);
    }

    public int lastSession(Puzzle puzzle) {
        return lastSession(puzzle, TrainingMode.OFFICIAL);
    }

    public void add(Solve solve) {
        solves.add(solve);
    }

    public void replace(Solve old, Solve updated) {
        int i = solves.indexOf(old);
        if (i >= 0) {
            solves.set(i, updated);
        }
    }

    public void remove(Solve solve) {
        solves.remove(solve);
    }

    private static String escape(String text) {
        return text.replace("\t", " ").replace("\r", "").replace("\n", "\\n");
    }

    private static String unescape(String text) {
        return text.replace("\\n", "\n");
    }

    /** Exporta solves em CSV com ";" (abre diretamente no Excel em português). */
    public static void exportCsv(Path target, List<Solve> list) throws IOException {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
        try (BufferedWriter w = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            w.write('﻿'); // BOM para o Excel reconhecer UTF-8
            w.write("N.º;Modo;Sessão;Data;Resultado;Penalização;Scramble;Comentário;Solução");
            w.newLine();
            int n = 1;
            for (Solve s : list) {
                w.write(n++ + ";" + s.trainingMode().label() + ";" + s.session() + ";" + fmt.format(Instant.ofEpochMilli(s.timestamp())) + ";"
                        + TimeFormat.format(s) + ";" + s.penalty().label() + ";"
                        + s.scramble().replace("\n", " / ").replace(";", ",") + ";"
                        + s.comment().replace("\n", " ").replace(";", ",") + ";"
                        + (s.puzzle().isFewestMoves() ? s.detail().replace("\n", " ").replace(";", ",") : ""));
                w.newLine();
            }
        }
    }
}

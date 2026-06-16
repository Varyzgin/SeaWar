package client;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class Data {
    static final int SIZE = 16;
    static final String LETTERS = "АБВГДЕЖЗИКЛМНОПР";
    static final int[] SHIP_SIZES = {6, 5, 4, 3, 2, 1};
    static final int[] SHIP_COUNTS = {1, 2, 3, 4, 5, 6};
    static final Path LIVE = Path.of("data/live");
    static final Path FINISHED = Path.of("data/games/finished");
    static final Path ARCHIVE = Path.of("data/games/archive");
    static final Random RANDOM = new Random();

    static class Player implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        String name;
        int[][] ships = new int[SIZE][SIZE];
        int[][] ownMarks = new int[SIZE][SIZE];
        int[][] enemyMarks = new int[SIZE][SIZE];
        boolean ready;
        int shots;
        int hits;
    }

    static class Turn implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        int number;
        String attacker;
        String defender;
        String cell;
        String result;
        String time;
    }

    static class Frame implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        String title;
        char[][] p1Own;
        char[][] p1Enemy;
        char[][] p2Own;
        char[][] p2Enemy;
    }

    static class Game implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        String id;
        String mode;
        String status;
        String currentTurn;
        String lastMessage;
        String winner;
        String createdAt;
        String startedAt;
        String finishedAt;
        Player p1;
        Player p2;
        List<String> observers = new ArrayList<>();
        List<Turn> turns = new ArrayList<>();
        List<Frame> frames = new ArrayList<>();
    }

    static class Entry {
        Path path;
        String type;

        Entry(Path path, String type) {
            this.path = path;
            this.type = type;
        }
    }

    static void ensureDirs() {
        try {
            Files.createDirectories(LIVE);
            Files.createDirectories(FINISHED);
            Files.createDirectories(ARCHIVE);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    static void saveLive(Game game) {
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(
                LIVE.resolve(game.id + ".ser"),
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE
        ))) {
            out.writeObject(game);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    static Game readGame(Path path) {
        if (path == null || !Files.exists(path)) {
            return null;
        }
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(path))) {
            return (Game) in.readObject();
        } catch (Exception e) {
            return null;
        }
    }

    static void saveFinished(Game game, boolean archive) {
        Path dir = archive ? ARCHIVE : FINISHED;
        String file = game.createdAt.replace(":", "-").replace(".", "_") + "_" + game.id;
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(
                dir.resolve(file + ".ser"),
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE
        ))) {
            out.writeObject(game);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        StringBuilder text = new StringBuilder();
        text.append("Игра: ").append(game.id).append("\n");
        text.append("Режим: ").append(game.mode).append("\n");
        text.append("Старт: ").append(game.createdAt).append("\n");
        text.append("Начало: ").append(game.startedAt).append("\n");
        text.append("Финиш: ").append(game.finishedAt).append("\n");
        text.append("Статус: ").append(game.status).append("\n");
        text.append("Победитель: ").append(game.winner).append("\n\n");
        text.append(twoBoards(game.p1.name, ownMatrix(game.p1), "Цели " + game.p1.name, enemyMatrix(game.p1))).append("\n");
        if (game.p2 != null) {
            text.append(twoBoards(game.p2.name, ownMatrix(game.p2), "Цели " + game.p2.name, enemyMatrix(game.p2))).append("\n");
        }
        text.append("Ходы:\n");
        for (Turn turn : game.turns) {
            text.append(turn.number).append(". ")
                    .append(turn.time).append(" | ")
                    .append(turn.attacker).append(" -> ")
                    .append(turn.defender).append(" | ")
                    .append(turn.cell).append(" | ")
                    .append(turn.result).append("\n");
        }
        text.append("\n");
        text.append(game.p1.name).append(": ходов=").append(game.p1.shots).append(", попаданий=").append(game.p1.hits)
                .append(", точность=").append(game.p1.shots == 0 ? 0 : game.p1.hits * 100.0 / game.p1.shots)
                .append(", нетронутых=").append(untouched(game.p1)).append("\n");
        if (game.p2 != null) {
            text.append(game.p2.name).append(": ходов=").append(game.p2.shots).append(", попаданий=").append(game.p2.hits)
                    .append(", точность=").append(game.p2.shots == 0 ? 0 : game.p2.hits * 100.0 / game.p2.shots)
                    .append(", нетронутых=").append(untouched(game.p2)).append("\n");
        }
        try {
            Files.writeString(
                    dir.resolve(file + ".txt"),
                    text.toString(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE
            );
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    static void shoot(Game game, Player attacker, Player defender, int row, int col) {
        attacker.shots++;
        String result;
        if (defender.ships[row][col] == 0) {
            defender.ownMarks[row][col] = 1;
            attacker.enemyMarks[row][col] = 1;
            result = "Мимо";
            game.currentTurn = defender.name;
            game.lastMessage = attacker.name + " промахнулся";
        } else {
            defender.ownMarks[row][col] = 2;
            attacker.enemyMarks[row][col] = 2;
            attacker.hits++;
            int shipId = defender.ships[row][col];
            boolean alive = false;
            for (int r = 0; r < SIZE; r++) {
                for (int c = 0; c < SIZE; c++) {
                    if (defender.ships[r][c] == shipId && defender.ownMarks[r][c] != 2) {
                        alive = true;
                    }
                }
            }
            if (alive) {
                result = "Ранил";
                game.lastMessage = attacker.name + " попал";
            } else {
                result = "Убил";
                game.lastMessage = attacker.name + " потопил корабль";
                for (int r = 0; r < SIZE; r++) {
                    for (int c = 0; c < SIZE; c++) {
                        if (defender.ships[r][c] == shipId) {
                            for (int rr = r - 1; rr <= r + 1; rr++) {
                                for (int cc = c - 1; cc <= c + 1; cc++) {
                                    if (rr >= 0 && rr < SIZE && cc >= 0 && cc < SIZE && attacker.enemyMarks[rr][cc] == 0) {
                                        attacker.enemyMarks[rr][cc] = 1;
                                    }
                                }
                            }
                            attacker.enemyMarks[r][c] = 2;
                        }
                    }
                }
            }
            boolean allDead = true;
            for (int r = 0; r < SIZE; r++) {
                for (int c = 0; c < SIZE; c++) {
                    if (defender.ships[r][c] > 0 && defender.ownMarks[r][c] != 2) {
                        allDead = false;
                    }
                }
            }
            if (allDead) {
                game.status = "FINISHED";
                game.winner = attacker.name;
                game.finishedAt = LocalDateTime.now().toString();
                game.lastMessage = attacker.name + " победил";
            }
        }

        Turn turn = new Turn();
        turn.number = game.turns.size() + 1;
        turn.attacker = attacker.name;
        turn.defender = defender.name;
        turn.cell = human(row, col);
        turn.result = result;
        turn.time = LocalDateTime.now().toString();
        game.turns.add(turn);
        capture(game, "Ход " + turn.number + ": " + turn.attacker + " -> " + turn.cell + " = " + turn.result);
    }

    static void capture(Game game, String title) {
        if (game.p1 == null || game.p2 == null) {
            return;
        }
        Frame frame = new Frame();
        frame.title = title;
        frame.p1Own = copy(ownMatrix(game.p1));
        frame.p1Enemy = copy(enemyMatrix(game.p1));
        frame.p2Own = copy(ownMatrix(game.p2));
        frame.p2Enemy = copy(enemyMatrix(game.p2));
        game.frames.add(frame);
    }

    static char[][] copy(char[][] source) {
        char[][] result = new char[source.length][];
        for (int i = 0; i < source.length; i++) {
            result[i] = source[i].clone();
        }
        return result;
    }

    static void autoFill(Player player) {
        for (int i = 0; i < SHIP_SIZES.length; i++) {
            for (int j = 0; j < SHIP_COUNTS[i]; j++) {
                autoPlaceOne(player, SHIP_SIZES[i]);
            }
        }
    }

    static void autoPlaceOne(Player player, int size) {
        while (true) {
            int row = RANDOM.nextInt(SIZE);
            int col = RANDOM.nextInt(SIZE);
            String dir = RANDOM.nextBoolean() ? "Г" : "В";
            if (place(player, row, col, dir, size)) {
                return;
            }
        }
    }

    static boolean place(Player player, int row, int col, String dir, int size) {
        String direction = dir == null ? "" : dir.trim().toUpperCase(Locale.ROOT);
        boolean vertical = direction.startsWith("В") || direction.startsWith("V");
        boolean horizontal = direction.startsWith("Г") || direction.startsWith("H");
        if (!vertical && !horizontal) {
            return false;
        }
        int id = 1;
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                if (player.ships[r][c] >= id) {
                    id = player.ships[r][c] + 1;
                }
            }
        }
        for (int i = 0; i < size; i++) {
            int rr = row + (vertical ? i : 0);
            int cc = col + (horizontal ? i : 0);
            if (rr < 0 || rr >= SIZE || cc < 0 || cc >= SIZE) {
                return false;
            }
            if (player.ships[rr][cc] != 0) {
                return false;
            }
            for (int a = rr - 1; a <= rr + 1; a++) {
                for (int b = cc - 1; b <= cc + 1; b++) {
                    if (a >= 0 && a < SIZE && b >= 0 && b < SIZE && player.ships[a][b] != 0) {
                        return false;
                    }
                }
            }
        }
        for (int i = 0; i < size; i++) {
            int rr = row + (vertical ? i : 0);
            int cc = col + (horizontal ? i : 0);
            player.ships[rr][cc] = id;
        }
        return true;
    }

    static int[] parseCell(String text) {
        if (text == null) {
            return null;
        }
        text = text.trim().toUpperCase(Locale.ROOT);
        if (text.length() < 2) {
            return null;
        }
        int col = LETTERS.indexOf(text.charAt(0));
        if (col < 0) {
            return null;
        }
        int row;
        try {
            row = Integer.parseInt(text.substring(1)) - 1;
        } catch (Exception e) {
            return null;
        }
        if (row < 0 || row >= SIZE) {
            return null;
        }
        return new int[]{row, col};
    }

    static String human(int row, int col) {
        return LETTERS.charAt(col) + Integer.toString(row + 1);
    }

    static char[][] ownMatrix(Player player) {
        char[][] chars = new char[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                chars[r][c] = '.';
                if (player.ships[r][c] > 0) {
                    chars[r][c] = 'S';
                }
                if (player.ownMarks[r][c] == 1) {
                    chars[r][c] = 'o';
                }
                if (player.ownMarks[r][c] == 2) {
                    chars[r][c] = 'x';
                }
            }
        }
        return chars;
    }

    static char[][] enemyMatrix(Player player) {
        char[][] chars = new char[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                chars[r][c] = '.';
                if (player.enemyMarks[r][c] == 1) {
                    chars[r][c] = 'o';
                }
                if (player.enemyMarks[r][c] == 2) {
                    chars[r][c] = 'x';
                }
            }
        }
        return chars;
    }

    static String twoBoards(String leftName, char[][] left, String rightName, char[][] right) {
        StringBuilder text = new StringBuilder();
        text.append(leftName).append("\t\t").append(rightName).append("\n");
        text.append(headerLine()).append("\t").append(headerLine()).append("\n");
        for (int r = 0; r < SIZE; r++) {
            text.append(rowLine(r, left[r])).append("\t").append(rowLine(r, right[r])).append("\n");
        }
        return text.toString();
    }

    static String headerLine() {
        StringBuilder text = new StringBuilder("   ");
        for (int i = 0; i < LETTERS.length(); i++) {
            text.append(LETTERS.charAt(i));
            if (i + 1 < LETTERS.length()) {
                text.append("  ");
            }
        }
        return text.toString();
    }

    static String rowLine(int row, char[] line) {
        StringBuilder text = new StringBuilder();
        if (row + 1 < 10) {
            text.append(" ");
        }
        text.append(row + 1).append(" ");
        for (int i = 0; i < line.length; i++) {
            text.append(line[i]);
            if (i + 1 < line.length) {
                text.append("  ");
            }
        }
        return text.toString();
    }

    static int untouched(Player player) {
        List<Integer> ids = new ArrayList<>();
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                if (player.ships[r][c] > 0 && !ids.contains(player.ships[r][c])) {
                    ids.add(player.ships[r][c]);
                }
            }
        }
        int result = 0;
        for (Integer id : ids) {
            boolean hit = false;
            for (int r = 0; r < SIZE; r++) {
                for (int c = 0; c < SIZE; c++) {
                    if (player.ships[r][c] == id && player.ownMarks[r][c] == 2) {
                        hit = true;
                    }
                }
            }
            if (!hit) {
                result++;
            }
        }
        return result;
    }

    static void printAdminState(Game game) {
        System.out.println("Игра: " + game.id);
        System.out.println("Статус: " + game.status);
        if (game.p2 == null) {
            System.out.println(twoBoards(game.p1.name, ownMatrix(game.p1), "Цели " + game.p1.name, enemyMatrix(game.p1)));
        } else {
            System.out.println(twoBoards(game.p1.name, ownMatrix(game.p1), game.p2.name, ownMatrix(game.p2)));
            System.out.println();
            System.out.println(twoBoards("Цели " + game.p1.name, enemyMatrix(game.p1), "Цели " + game.p2.name, enemyMatrix(game.p2)));
        }
        if (game.lastMessage != null) {
            System.out.println();
            System.out.println(game.lastMessage);
        }
    }

    static void clear() {
        System.out.print("\033[H\033[2J");
        System.out.flush();
    }
}

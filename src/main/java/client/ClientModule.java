package client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Scanner;

public class ClientModule {
    static void run(String name, Scanner scanner) {
        while (true) {
            Data.clear();
            System.out.println("Игрок: " + name);
            System.out.println("1. Одиночная игра");
            System.out.println("2. Игра с напарником через файл");
            System.out.println("3. Выход");
            if (!scanner.hasNextLine()) {
                return;
            }
            String mode = scanner.nextLine().trim();
            if (mode.equals("3")) {
                return;
            }
            if (mode.equals("1")) {
                runSingle(name, scanner);
            }
            if (mode.equals("2")) {
                runFile(name, scanner);
            }
        }
    }

    static void runSingle(String name, Scanner scanner) {
        Data.Game game = new Data.Game();
        game.id = "single_" + System.currentTimeMillis();
        game.mode = "single";
        game.status = "IN_PROGRESS";
        game.createdAt = LocalDateTime.now().toString();
        game.startedAt = LocalDateTime.now().toString();
        game.p1 = new Data.Player();
        game.p1.name = name;
        game.p2 = new Data.Player();
        game.p2.name = "Бот";
        game.currentTurn = name;

        placeShips(game.p1, name, scanner);
        Data.autoFill(game.p2);
        game.p1.ready = true;
        game.p2.ready = true;
        Data.capture(game, "Старт игры");

        while (true) {
            if (game.currentTurn.equals(game.p1.name)) {
                Data.clear();
                System.out.println(Data.twoBoards(game.p1.name, Data.ownMatrix(game.p1), "Противник", Data.enemyMatrix(game.p1)));
                if (game.lastMessage != null) {
                    System.out.println(game.lastMessage);
                }
                System.out.println("Введите координату выстрела:");
                if (!scanner.hasNextLine()) {
                    return;
                }
                int[] cell = Data.parseCell(scanner.nextLine().trim());
                if (cell == null) {
                    continue;
                }
                if (game.p1.enemyMarks[cell[0]][cell[1]] != 0) {
                    continue;
                }
                Data.shoot(game, game.p1, game.p2, cell[0], cell[1]);
                if ("FINISHED".equals(game.status)) {
                    break;
                }
            } else {
                int[] cell = BotModule.chooseShot(game.p2);
                Data.shoot(game, game.p2, game.p1, cell[0], cell[1]);
                Data.clear();
                System.out.println(Data.twoBoards(game.p1.name, Data.ownMatrix(game.p1), "Противник", Data.enemyMatrix(game.p1)));
                System.out.println("Бот стрелял в " + Data.human(cell[0], cell[1]) + ". " + game.lastMessage);
                try {
                    Thread.sleep(600L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                if ("FINISHED".equals(game.status)) {
                    break;
                }
            }
        }

        Data.saveFinished(game, false);
        Data.clear();
        System.out.println(Data.twoBoards(game.p1.name, Data.ownMatrix(game.p1), "Противник", Data.enemyMatrix(game.p1)));
        System.out.println(game.winner.equals(game.p1.name) ? "Вы выиграли." : "Вы проиграли.");
        System.out.println("Отчёт сохранён. Нажмите Enter.");
        if (scanner.hasNextLine()) {
            scanner.nextLine();
        }
    }

    static void runFile(String name, Scanner scanner) {
        while (true) {
            Data.clear();
            System.out.println("1. Создать игру");
            System.out.println("2. Подключиться к игре");
            System.out.println("3. Назад");
            if (!scanner.hasNextLine()) {
                return;
            }
            String fileMode = scanner.nextLine().trim();
            if (fileMode.equals("3")) {
                return;
            }
            String gameId = "";
            if (fileMode.equals("1")) {
                System.out.println("Введите код игры:");
                if (!scanner.hasNextLine()) {
                    return;
                }
                gameId = scanner.nextLine().trim();
                if (gameId.isEmpty()) {
                    gameId = "game_" + System.currentTimeMillis();
                }
                Data.Game game = new Data.Game();
                game.id = gameId.toLowerCase(Locale.ROOT);
                game.mode = "file";
                game.status = "WAITING";
                game.createdAt = LocalDateTime.now().toString();
                game.currentTurn = name;
                game.p1 = new Data.Player();
                game.p1.name = name;
                Data.saveLive(game);
            }
            if (fileMode.equals("2")) {
                Data.clear();
                System.out.println("Активные игры:");
                try {
                    if (Files.exists(Data.LIVE)) {
                        for (Path path : Files.list(Data.LIVE).filter(p -> p.toString().endsWith(".ser")).sorted().toList()) {
                            Data.Game game = Data.readGame(path);
                            if (game != null && !"FINISHED".equals(game.status) && !"CHEAT".equals(game.status)) {
                                String rightName = game.p2 == null ? "ожидание игрока" : game.p2.name;
                                System.out.println("- " + game.id + " | " + game.p1.name + " vs " + rightName + " | " + game.status);
                            }
                        }
                    }
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
                System.out.println("Введите код игры:");
                if (!scanner.hasNextLine()) {
                    return;
                }
                gameId = scanner.nextLine().trim().toLowerCase(Locale.ROOT);
                Data.Game game = Data.readGame(Data.LIVE.resolve(gameId + ".ser"));
                if (game == null) {
                    continue;
                }
                if (game.p2 == null) {
                    game.p2 = new Data.Player();
                    game.p2.name = name;
                    game.status = "PLACING";
                } else if (!game.p1.name.equals(name) && !game.p2.name.equals(name) && !game.observers.contains(name)) {
                    game.observers.add(name);
                }
                Data.saveLive(game);
            }
            if (gameId.isEmpty()) {
                continue;
            }
            runFileGame(name, gameId, scanner);
        }
    }

    static void runFileGame(String name, String gameId, Scanner scanner) {
        while (true) {
            Data.Game game = Data.readGame(Data.LIVE.resolve(gameId + ".ser"));
            if (game == null) {
                return;
            }
            Data.Player me = null;
            Data.Player enemy = null;
            boolean observer = true;
            if (game.p1 != null && game.p1.name.equals(name)) {
                me = game.p1;
                enemy = game.p2;
                observer = false;
            }
            if (game.p2 != null && game.p2.name.equals(name)) {
                me = game.p2;
                enemy = game.p1;
                observer = false;
            }

            if (observer) {
                Data.clear();
                Data.printAdminState(game);
                sleep();
                continue;
            }

            if ("WAITING".equals(game.status)) {
                Data.clear();
                System.out.println("Код игры: " + game.id);
                System.out.println("Ждём второго игрока...");
                sleep();
                continue;
            }

            if (!me.ready) {
                placeShips(me, me.name, scanner);
                me.ready = true;
                if (game.p1.ready && game.p2 != null && game.p2.ready) {
                    game.status = "IN_PROGRESS";
                    game.startedAt = LocalDateTime.now().toString();
                    game.currentTurn = game.p1.name;
                    Data.capture(game, "Старт игры");
                } else {
                    game.status = "PLACING";
                }
                Data.saveLive(game);
                continue;
            }

            if ("PLACING".equals(game.status)) {
                Data.clear();
                System.out.println(Data.twoBoards(me.name, Data.ownMatrix(me), "Противник", Data.enemyMatrix(me)));
                System.out.println("Ждём, пока второй игрок расставит корабли...");
                sleep();
                continue;
            }

            if ("FINISHED".equals(game.status) || "CHEAT".equals(game.status)) {
                Data.clear();
                System.out.println(Data.twoBoards(me.name, Data.ownMatrix(me), "Противник", Data.enemyMatrix(me)));
                System.out.println(game.lastMessage);
                System.out.println("Нажмите Enter.");
                if (scanner.hasNextLine()) {
                    scanner.nextLine();
                }
                return;
            }

            Data.clear();
            System.out.println(Data.twoBoards(me.name, Data.ownMatrix(me), "Противник", Data.enemyMatrix(me)));
            if (game.lastMessage != null) {
                System.out.println(game.lastMessage);
            }
            if (game.currentTurn.equals(name)) {
                System.out.println("Ваш ход. Введите координату:");
                if (!scanner.hasNextLine()) {
                    return;
                }
                int[] cell = Data.parseCell(scanner.nextLine().trim());
                if (cell == null) {
                    continue;
                }
                if (me.enemyMarks[cell[0]][cell[1]] != 0) {
                    continue;
                }
                Data.shoot(game, me, enemy, cell[0], cell[1]);
                Data.saveLive(game);
                if ("FINISHED".equals(game.status)) {
                    Data.saveFinished(game, false);
                }
            } else {
                System.out.println("Сейчас ход соперника...");
                sleep();
            }
        }
    }

    static void placeShips(Data.Player player, String name, Scanner scanner) {
        while (true) {
            Data.clear();
            System.out.println("1. Расставить вручную");
            System.out.println("2. Автоматически");
            if (!scanner.hasNextLine()) {
                return;
            }
            String put = scanner.nextLine().trim();
            if (put.equals("2")) {
                Data.autoFill(player);
                return;
            }
            if (put.equals("1")) {
                for (int i = 0; i < Data.SHIP_SIZES.length; i++) {
                    for (int j = 0; j < Data.SHIP_COUNTS[i]; j++) {
                        while (true) {
                            Data.clear();
                            System.out.println(Data.twoBoards(name, Data.ownMatrix(player), "Противник", Data.enemyMatrix(player)));
                            System.out.println("Поставьте корабль " + Data.SHIP_SIZES[i] + " клеток.");
                            System.out.println("Координата, вертикально/горизонтально и размер.");
                            System.out.println("Пример: А1 Г " + Data.SHIP_SIZES[i]);
                            System.out.println("Можно ввести Авто.");
                            if (!scanner.hasNextLine()) {
                                return;
                            }
                            String line = scanner.nextLine().trim();
                            if (line.equalsIgnoreCase("авто")) {
                                Data.autoPlaceOne(player, Data.SHIP_SIZES[i]);
                                break;
                            }
                            String[] parts = line.split("\\s+");
                            if (parts.length < 2) {
                                continue;
                            }
                            int[] cell = Data.parseCell(parts[0]);
                            if (cell == null) {
                                continue;
                            }
                            String dir = parts.length > 2 ? parts[1].toUpperCase(Locale.ROOT) : "Г";
                            int size = parts.length > 2 ? Integer.parseInt(parts[2]) : Integer.parseInt(parts[1]);
                            if (size != Data.SHIP_SIZES[i]) {
                                continue;
                            }
                            if (Data.place(player, cell[0], cell[1], dir, size)) {
                                break;
                            }
                        }
                    }
                }
                return;
            }
        }
    }

    static void sleep() {
        try {
            Thread.sleep(1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

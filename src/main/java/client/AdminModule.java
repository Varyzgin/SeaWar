package client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class AdminModule {
    static void run(Scanner scanner) {
        while (true) {
            Data.clear();
            List<Data.Entry> entries = new ArrayList<>();
            try {
                if (Files.exists(Data.LIVE)) {
                    for (Path path : Files.list(Data.LIVE).filter(p -> p.toString().endsWith(".ser")).sorted().toList()) {
                        Data.Game game = Data.readGame(path);
                        if (game != null && !"FINISHED".equals(game.status) && !"CHEAT".equals(game.status)) {
                            entries.add(new Data.Entry(path, "live"));
                        }
                    }
                }
                if (Files.exists(Data.FINISHED)) {
                    for (Path path : Files.list(Data.FINISHED).filter(p -> p.toString().endsWith(".ser")).sorted().toList()) {
                        entries.add(new Data.Entry(path, "finished"));
                    }
                }
                if (Files.exists(Data.ARCHIVE)) {
                    for (Path path : Files.list(Data.ARCHIVE).filter(p -> p.toString().endsWith(".ser")).sorted().toList()) {
                        entries.add(new Data.Entry(path, "archive"));
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException(e);
            }

            System.out.println("Режим администратора");
            if (entries.isEmpty()) {
                System.out.println("Игр пока нет.");
            } else {
                for (int i = 0; i < entries.size(); i++) {
                    Data.Game game = Data.readGame(entries.get(i).path);
                    if (game != null) {
                        String rightName = game.p2 == null ? "ожидание игрока" : game.p2.name;
                        String label = entries.get(i).type.equals("live") ? "незавершённая"
                                : entries.get(i).type.equals("archive") ? "архив" : "завершённая";
                        System.out.println((i + 1) + ". [" + label + "] " + game.id + " | " + game.p1.name + " vs " + rightName + " | " + game.status);
                    }
                }
            }

            System.out.println();
            System.out.println("Команды: смотреть N, архивировать N, восстановить N, удалить N, выход");
            if (!scanner.hasNextLine()) {
                return;
            }
            String line = scanner.nextLine().trim();
            if (line.equalsIgnoreCase("выход")) {
                return;
            }
            if (line.isEmpty()) {
                continue;
            }

            String[] parts = line.split("\\s+");
            if (parts.length != 2) {
                continue;
            }
            int index;
            try {
                index = Integer.parseInt(parts[1]) - 1;
            } catch (Exception e) {
                index = -1;
            }
            if (index < 0 || index >= entries.size()) {
                continue;
            }

            Data.Entry entry = entries.get(index);
            Data.Game game = Data.readGame(entry.path);
            if (game == null) {
                continue;
            }

            if (parts[0].equalsIgnoreCase("смотреть")) {
                if (game.frames.isEmpty()) {
                    Data.clear();
                    Data.printAdminState(game);
                    System.out.println("История пока пустая. Нажмите Enter.");
                    if (scanner.hasNextLine()) {
                        scanner.nextLine();
                    }
                } else {
                    for (int i = 0; i < game.frames.size(); i++) {
                        Data.clear();
                        Data.Frame frame = game.frames.get(i);
                        System.out.println("Игра " + game.id + " [" + (i + 1) + "/" + game.frames.size() + "]");
                        System.out.println(frame.title);
                        System.out.println(Data.twoBoards(game.p1.name, frame.p1Own, "Цели " + game.p1.name, frame.p1Enemy));
                        System.out.println();
                        System.out.println(Data.twoBoards(game.p2.name, frame.p2Own, "Цели " + game.p2.name, frame.p2Enemy));
                        if (i + 1 < game.frames.size()) {
                            System.out.println("Нажмите Enter.");
                            if (scanner.hasNextLine()) {
                                scanner.nextLine();
                            }
                        }
                    }
                    Data.clear();
                    Data.printAdminState(game);
                    System.out.println("Повтор завершён. Нажмите Enter.");
                    if (scanner.hasNextLine()) {
                        scanner.nextLine();
                    }
                }
            }

            if (parts[0].equalsIgnoreCase("архивировать")) {
                if (!entry.type.equals("archive")) {
                    Data.saveFinished(game, true);
                    try {
                        Files.deleteIfExists(entry.path);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }
            }

            if (parts[0].equalsIgnoreCase("восстановить")) {
                if (entry.type.equals("archive")) {
                    try {
                        Path target = Data.FINISHED.resolve(entry.path.getFileName());
                        Files.move(entry.path, target);
                        Path txt = entry.path.getParent().resolve(entry.path.getFileName().toString().replace(".ser", ".txt"));
                        if (Files.exists(txt)) {
                            Files.move(txt, Data.FINISHED.resolve(txt.getFileName()));
                        }
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }
            }

            if (parts[0].equalsIgnoreCase("удалить")) {
                try {
                    Files.deleteIfExists(entry.path);
                    Path txt = entry.path.getParent().resolve(entry.path.getFileName().toString().replace(".ser", ".txt"));
                    Files.deleteIfExists(txt);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }
}

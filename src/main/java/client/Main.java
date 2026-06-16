package client;

import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Data.ensureDirs();
        Scanner scanner = new Scanner(System.in);
        while (true) {
            Data.clear();
            System.out.println("Введите имя игрока. Имя admin откроет режим администратора.");
            if (!scanner.hasNextLine()) {
                return;
            }
            String name = scanner.nextLine().trim();
            if (name.isEmpty()) {
                continue;
            }
            if (name.equalsIgnoreCase("admin")) {
                AdminModule.run(scanner);
                continue;
            }
            ClientModule.run(name, scanner);
            return;
        }
    }
}

package client;

public class BotModule {
    static int[] chooseShot(Data.Player bot) {
        int[] cell = null;
        for (int r = 0; r < Data.SIZE; r++) {
            for (int c = 0; c < Data.SIZE; c++) {
                if (bot.enemyMarks[r][c] == 2) {
                    if (r > 0 && bot.enemyMarks[r - 1][c] == 0) {
                        cell = new int[]{r - 1, c};
                    }
                    if (cell == null && r < Data.SIZE - 1 && bot.enemyMarks[r + 1][c] == 0) {
                        cell = new int[]{r + 1, c};
                    }
                    if (cell == null && c > 0 && bot.enemyMarks[r][c - 1] == 0) {
                        cell = new int[]{r, c - 1};
                    }
                    if (cell == null && c < Data.SIZE - 1 && bot.enemyMarks[r][c + 1] == 0) {
                        cell = new int[]{r, c + 1};
                    }
                }
            }
        }
        while (cell == null) {
            int rr = Data.RANDOM.nextInt(Data.SIZE);
            int cc = Data.RANDOM.nextInt(Data.SIZE);
            if (bot.enemyMarks[rr][cc] == 0) {
                cell = new int[]{rr, cc};
            }
        }
        return cell;
    }
}

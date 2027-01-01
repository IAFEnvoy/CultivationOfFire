package com.iafenvoy.cofire.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.StringJoiner;

/**
 * One token per dab on the sheet. Pack coordinates away from legacy stroke operators.
 */
public final class ScriptGrid {
    private ScriptGrid() {
    }

    private static final int SIX = 0x100, NINE = 0x140;
    public static final Codec<String> CODEC = Codec.string(2, 46).comapFlatMap(ScriptGrid::parse, ScriptGrid::display);

    public static int base(int grid) {
        return grid == 9 ? NINE : grid == 6 ? SIX : '1';
    }

    public static int size(String path) {
        if (path.isEmpty()) return 3;
        char c = path.charAt(0);
        return c >= NINE ? 9 : c >= SIX ? 6 : 3;
    }

    static int cell(double d, int grid) {
        return Math.clamp((int) (d * grid), 0, grid - 1);
    }

    public static char node(double x, double z, int grid) {
        return (char) (base(grid) + cell(x, grid) + grid * cell(z, grid));
    }

    private static DataResult<String> parse(String text) {
        if (!text.startsWith("6:") && !text.startsWith("9:"))
            return text.length() <= 12 && size(text) == 3 ? DataResult.success(text) : DataResult.error(() -> "Invalid legacy strokes");
        int grid = text.charAt(0) - '0';
        StringBuilder path = new StringBuilder();
        for (String pair : text.substring(2).split(" ", -1)) {
            if (pair.equals("/")) {
                path.append('/');
                continue;
            }
            if (pair.length() != 2) return DataResult.error(() -> "Expected column-row pairs");
            int x = pair.charAt(0) - '1', z = pair.charAt(1) - '1';
            if (x < 0 || z < 0 || x >= grid || z >= grid) return DataResult.error(() -> "Stroke outside grid");
            path.append((char) (base(grid) + x + grid * z));
        }
        return path.length() >= 2 && path.length() - 1 - path.lastIndexOf("/") >= 2 && valid(path.toString())
                ? DataResult.success(path.toString()) : DataResult.error(() -> "Expected 2-12 cells in adjacent runs separated by /");
    }

    static boolean valid(String path) {
        int grid = size(path), prev = -1, lifts = 0, run = 0;
        for (int i = 0; i < path.length(); i++) {
            if (path.charAt(i) == '/') {
                if (run < 2 || ++lifts > 4 || i - lifts + 1 > 10) return false;
                prev = -1;
                run = 0;
                continue;
            }
            if (++run > 12 || i - lifts >= 12) return false;
            int cell = path.charAt(i) - base(grid);
            if (cell < 0 || cell >= grid * grid) return false;
            if (prev >= 0 && Math.max(Math.abs(prev % grid - cell % grid), Math.abs(prev / grid - cell / grid)) != 1)
                return false;
            prev = cell;
        }
        return true;
    }

    public static String display(String path) {
        int grid = size(path);
        if (grid == 3) return path;
        StringJoiner result = new StringJoiner(" ", grid + ":", "");
        for (int i = 0; i < path.length(); i++) {
            if (path.charAt(i) == '/') {
                result.add("/");
                continue;
            }
            int cell = path.charAt(i) - base(grid);
            result.add(Integer.toString((cell % grid + 1) * 10 + cell / grid + 1));
        }
        return result.toString();
    }
}

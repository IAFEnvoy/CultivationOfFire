package com.iafenvoy.cofire.forge;

public final class HeatForecast {
    private HeatForecast() {
    }

    public record Hint(String key, long ticks) {
    }

    public static Hint hint(double temp, double rate, double ceiling, double low, double high) {
        return hint(temp, rate, ceiling, low, high, 0);
    }

    public static Hint hint(double temp, double rate, double ceiling, double low, double high, int reserve) {
        if (ceiling < low) return new Hint("cold", 0);
        if (temp < low) {
            long ticks = (long) Math.ceil((low - temp) / rate);
            if (Math.min(ceiling, temp + ticks * rate) > high) return new Hint("skip", 0);
            return new Hint("eta", ticks);
        }
        if (ceiling <= high) return new Hint("stable", 0);
        long remaining = (long) Math.floor((high - temp) / rate) + reserve;
        return remaining == 0 ? new Hint("urgent", 1) : new Hint("deadline", remaining + 1);
    }
}

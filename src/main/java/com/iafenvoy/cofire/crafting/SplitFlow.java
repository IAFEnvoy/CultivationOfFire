package com.iafenvoy.cofire.crafting;

import java.util.List;

/**
 * Two directed arms. The lift marker returns to the fork without drawing an edge.
 */
public record SplitFlow(String first, String second, int capacity) {
    public enum State {INCOMPLETE, SHORT, UNEVEN, NARROW, PASS}

    public static SplitFlow read(String path) {
        int lift = path.indexOf('|');
        if (lift < 3 || lift != path.lastIndexOf('|')) return null;
        int width = path.endsWith("!") ? 2 : path.endsWith("^") ? 1 : 0;
        return new SplitFlow(path.substring(1, lift), path.charAt(1) + path.substring(lift + 1, path.length() - (width > 0 ? 1 : 0)), width);
    }

    public State test() {
        if (this.first.length() < 3 || this.second.length() < 3 || this.first.charAt(0) != this.second.charAt(0) ||
                this.first.charAt(this.first.length() - 1) != this.second.charAt(this.second.length() - 1))
            return State.INCOMPLETE;
        if (this.second.indexOf('J') >= 0) return State.SHORT;
        if (!ScriptPattern.valid(this.first) || !ScriptPattern.valid(this.second.replace('B', '5')) ||
                this.first.chars().distinct().count() != this.first.length() || this.second.chars().distinct().count() != this.second.length())
            return State.SHORT;
        for (int i = 1; i < this.first.length() - 1; i++)
            if (this.second.indexOf(this.first.charAt(i)) >= 0) return State.SHORT;
        if (this.first.length() != this.second.length()) return State.UNEVEN;
        if (this.capacity == 0) return State.INCOMPLETE;
        return this.capacity == 2 ? State.PASS : State.NARROW;
    }

    /**
     * Four visual samples per edge. The lift costs no beat and the outlet is shared.
     */
    public record Trace(State state, int lift, int merge, int junction) {
        public enum Light {NONE, MOVING, BLOCKED}

        public int period() {
            return 4 * (Math.max(this.lift - 1, this.merge - this.lift + 1) + 2);
        }

        public Light light(int segment, int sample, int frame) {
            if (segment <= 0 || segment == this.lift || this.state == State.INCOMPLETE) return Light.NONE;
            int t = Math.floorMod(frame, this.period());
            int beat = segment < this.lift ? segment : segment - this.lift + 1;
            int firstEnd = this.lift - 1, secondEnd = this.merge - this.lift + 1;
            if (this.state == State.SHORT) {
                if (this.junction < 0) return Light.NONE;
                int contact = (this.junction - this.lift + 1) * 4;
                if (segment == this.junction && sample == 4 && t >= contact - 1) return Light.BLOCKED;
                if (segment == 1 && t == contact + 4 - sample) return Light.BLOCKED;
                if (segment > this.junction || t >= contact) return Light.NONE;
            }
            if (this.state == State.UNEVEN || this.state == State.NARROW) {
                if (segment > this.merge) return Light.NONE;
                boolean stopped = segment == this.lift - 1 && firstEnd <= secondEnd || segment == this.merge && secondEnd <= firstEnd;
                if (stopped && sample == 4 && t >= beat * 4 - 1) return Light.BLOCKED;
            }
            return t == (beat - 1) * 4 + sample - 1 ? Light.MOVING : Light.NONE;
        }
    }

    public Trace trace() {
        int lift = this.first.length() + 1;
        int wet = this.second.indexOf('J');
        // Wet contact is irreversible even before the outlet is drawn.
        return new Trace(wet < 0 ? this.test() : State.SHORT, lift, lift + this.second.length() - 1, wet < 0 ? -1 : lift + wet);
    }

    public static boolean opposite(char fork, char end) {
        return "2468".indexOf(fork) >= 0 && fork + end == '2' + '8';
    }

    public static List<String> routes(String path) {
        SplitFlow flow = read(path);
        if (flow == null || flow.test() != State.PASS || path.charAt(0) != '5' || !opposite(path.charAt(1), path.charAt(path.length() - 2)) || path.lastIndexOf('5') != 0)
            return List.of();
        return List.of(path, "5" + flow.second + "|" + flow.first.substring(1) + "!");
    }

    public static int ink(String path) {
        return path.length() - (path.contains("|") ? 1 : 0) - (int) path.chars().filter(c -> c == '/').count();
    }
}

package com.iafenvoy.cofire.forge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Immutable server operation. Thickness of the middle zone is implicit.
 */
public record Forge(int heat, int tip, int heel, Strain strain, int cracks, int fuel, int left, int right,
                    boolean welded, boolean sealed,
                    int west, int east, int spent, int westBurn, int centerBurn, int eastBurn) {
    public static final Codec<Forge> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(20, 800).fieldOf("heat").forGetter(Forge::heat),
            Codec.intRange(1, 16).fieldOf("tip").forGetter(Forge::tip),
            Codec.intRange(1, 16).fieldOf("heel").forGetter(Forge::heel),
            Strain.CODEC.fieldOf("stress").forGetter(Forge::strain),
            Codec.intRange(0, 2).fieldOf("cracks").forGetter(Forge::cracks),
            Codec.intRange(0, 24).fieldOf("fuel").forGetter(Forge::fuel),
            Codec.intRange(0, 4).fieldOf("left").forGetter(Forge::left),
            Codec.intRange(0, 4).fieldOf("right").forGetter(Forge::right),
            Codec.BOOL.fieldOf("welded").forGetter(Forge::welded),
            Codec.BOOL.fieldOf("sealed").forGetter(Forge::sealed),
            Codec.intRange(20, 800).optionalFieldOf("west", 0).forGetter(Forge::west),
            Codec.intRange(20, 800).optionalFieldOf("east", 0).forGetter(Forge::east),
            Codec.intRange(0, 4).optionalFieldOf("spent", 0).forGetter(Forge::spent),
            Codec.intRange(0, 4).optionalFieldOf("westBurn", 0).forGetter(Forge::westBurn),
            Codec.intRange(0, 4).optionalFieldOf("centerBurn", 0).forGetter(Forge::centerBurn),
            Codec.intRange(0, 4).optionalFieldOf("eastBurn", 0).forGetter(Forge::eastBurn)
    ).apply(i, Forge::new));

    public record Strain(int west, int center, int east, boolean flipped) {
        private static final Codec<Integer> FORCE = Codec.intRange(-24, 24);
        public static final Codec<Strain> CODEC = Codec.withAlternative(
                RecordCodecBuilder.create(i -> i.group(
                        FORCE.fieldOf("west").forGetter(Strain::west),
                        FORCE.fieldOf("center").forGetter(Strain::center),
                        FORCE.fieldOf("east").forGetter(Strain::east),
                        Codec.BOOL.fieldOf("flipped").forGetter(Strain::flipped)
                ).apply(i, Strain::new)), FORCE, v -> new Strain(0, v, 0, false));

        public Strain {
            if (west < -24 || west > 24 || center < -24 || center > 24 || east < -24 || east > 24)
                throw new IllegalArgumentException("Invalid stress");
        }

        public int magnitude() {
            return Math.abs(this.west) + Math.abs(this.center) + Math.abs(this.east);
        }

        public String bend() {
            if (this.magnitude() == 0) return "平直";
            boolean positive = this.west > 0 || this.center > 0 || this.east > 0;
            boolean negative = this.west < 0 || this.center < 0 || this.east < 0;
            if (positive && negative) return "反向弯曲";
            return positive ? "向正面弯" : "向背面弯";
        }

        public String display() {
            return (this.flipped ? "背 " : "正 ") + this.west + "/" + this.center + "/" + this.east;
        }

        private Strain change(Zone source, int delta) {
            int a = this.west + (source == Zone.WEST ? delta : 0);
            int b = this.center + (source == Zone.CENTER ? delta : 0);
            int c = this.east + (source == Zone.EAST ? delta : 0);
            if (Math.max(Math.abs(a), Math.max(Math.abs(b), Math.abs(c))) > 24) return this;
            return new Strain(a, b, c, this.flipped);
        }
    }

    Forge mend() {
        if (this.cracks != 1 || this.sealed || this.burnt()) return this;
        return new Forge(this.heat, this.tip, this.heel, this.strain, 0, this.fuel, this.left, this.right, this.welded, false, this.west, this.east, this.spent, this.westBurn, this.centerBurn, this.eastBurn);
    }

    public int stress() {
        return this.strain.magnitude();
    }

    private Forge withStrain(Strain value) {
        return new Forge(this.heat, this.tip, this.heel, value, this.cracks, this.fuel, this.left, this.right, this.welded, this.sealed, this.west, this.east, this.spent, this.westBurn, this.centerBurn, this.eastBurn);
    }

    public Forge flip() {
        if (this.sealed || this.burnt() || this.cracks == 2) return this;
        return this.withStrain(new Strain(this.strain.west, this.strain.center, this.strain.east, !this.strain.flipped));
    }

    public Zone reliefTarget(Zone selected, int min, int max) {
        if (this.sealed || this.burnt() || this.cracks == 2) return null;
        if ((selected == Zone.WEST || selected == Zone.ALL) && this.strain.west != 0 && this.west >= min && this.west <= max)
            return Zone.WEST;
        if ((selected == Zone.CENTER || selected == Zone.ALL) && this.strain.center != 0 && this.heat >= min && this.heat <= max)
            return Zone.CENTER;
        if ((selected == Zone.EAST || selected == Zone.ALL) && this.strain.east != 0 && this.east >= min && this.east <= max)
            return Zone.EAST;
        return null;
    }

    public Forge relieve(Zone selected, int min, int max) {
        Zone target = this.reliefTarget(selected, min, max);
        if (target == null) return this;
        int load = switch (target) {
            case WEST -> this.strain.west;
            case CENTER -> this.strain.center;
            default -> this.strain.east;
        };
        return this.withStrain(this.strain.change(target, -Integer.signum(load)));
    }

    public Forge(int heat, int tip, int heel, int stress, int cracks, int fuel, int left, int right, boolean welded, boolean sealed) {
        this(heat, tip, heel, new Strain(0, stress, 0, false), cracks, fuel, left, right, welded, sealed, heat, heat, 0, 0, 0, 0);
    }

    public enum Medium {
        AIR(40), SAND(80), WATER(300), OIL(180);
        private final int drop;

        Medium(int drop) {
            this.drop = drop;
        }
    }

    /**
     * A tie is resolved west to east. Water adds stress in the current face direction.
     */
    public Forge cool(Medium medium) {
        if (this.peak() == 20 || this.cracks == 2 || this.sealed || this.burnt()) return this;
        Strain load = this.strain;
        if (medium == Medium.WATER) {
            Zone hottest = this.west == this.peak() ? Zone.WEST : this.heat == this.peak() ? Zone.CENTER : Zone.EAST;
            load = this.strain.change(hottest, this.strain.flipped ? -1 : 1);
            if (load == this.strain) return this;
        }
        return new Forge(Math.max(20, this.heat - medium.drop), this.tip, this.heel, load, this.cracks, this.fuel, this.left, this.right, this.welded, false,
                Math.max(20, this.west - medium.drop), Math.max(20, this.east - medium.drop), this.spent, this.westBurn, this.centerBurn, this.eastBurn);
    }

    public enum Wind {CLOSED, LOW, HIGH, HOLD}

    public enum Zone {WEST, CENTER, EAST, ALL}

    public int secondsLeft() {
        return 5 * this.fuel - this.spent;
    }

    public int peak() {
        return Math.max(this.heat, Math.max(this.west, this.east));
    }

    public int coldest() {
        return Math.min(this.heat, Math.min(this.west, this.east));
    }

    public boolean burnt() {
        return Math.max(this.westBurn, Math.max(this.centerBurn, this.eastBurn)) >= 4;
    }

    private static int fire(int temperature, boolean selected, Wind wind, int capacity) {
        int delta = switch (selected ? wind : Wind.CLOSED) {
            case CLOSED -> -20;
            case LOW -> 20;
            case HIGH -> 60;
            case HOLD -> 0;
        };
        return Math.clamp(temperature + Math.round(delta * 6f / capacity), 20, 800);
    }

    /**
     * One loaded second. Compute both fluxes before changing any zone.
     */
    public Forge second(Zone zone, Wind wind, int capacity, int limit) {
        return this.second(zone, wind, capacity, limit, false);
    }

    Forge second(Zone zone, Wind wind, int capacity, int limit, boolean insulated) {
        if (capacity < 1 || capacity > 120 || limit < 60 || limit > 800)
            throw new IllegalArgumentException("Thermal range");
        if (this.sealed || this.cracks == 2 || this.burnt()) return this;
        if (this.secondsLeft() == 0) wind = Wind.CLOSED;
        int a = insulated && wind == Wind.CLOSED ? this.west : fire(this.west, zone == Zone.WEST || zone == Zone.ALL, wind, capacity);
        int b = insulated && wind == Wind.CLOSED ? this.heat : fire(this.heat, zone == Zone.CENTER || zone == Zone.ALL, wind, capacity);
        int d = insulated && wind == Wind.CLOSED ? this.east : fire(this.east, zone == Zone.EAST || zone == Zone.ALL, wind, capacity);
        int ab = (a - b) / 100 * 10, bd = (b - d) / 100 * 10;
        a -= ab;
        b += ab - bd;
        d += bd;
        int used = this.spent + (wind == Wind.CLOSED ? 0 : 1);
        return new Forge(b, this.tip, this.heel, this.strain, this.cracks, this.fuel - used / 5, this.left, this.right, this.welded, false,
                a, d, used % 5, this.westBurn + (a > limit ? 1 : 0), this.centerBurn + (b > limit ? 1 : 0), this.eastBurn + (d > limit ? 1 : 0));
    }

    public static final Forge NEW = new Forge(20, 6, 6, 0, 0, 24, 0, 0, false, false);

    public enum Move {HEAT, COOL, WELD, PRESS_LEFT, PRESS_RIGHT, RETURN_LEFT, RETURN_RIGHT, RELIEVE, SEAL, TEST}

    public enum Result {WORK, SWORD, KNIFE, POT, PAN, SCRAP}

    public Forge {
        // Missing wing temperatures in pre-zone saves inherit the original uniform heat.
        if (west == 0) west = heat;
        if (east == 0) east = heat;
        if (west < 20 || west > 800 || east < 20 || east > 800 || spent < 0 || spent > 4 || spent > fuel * 5
                || westBurn < 0 || centerBurn < 0 || eastBurn < 0 || westBurn > 4 || centerBurn > 4 || eastBurn > 4)
            throw new IllegalArgumentException("Invalid thermal profile");
        if (heat < 20 || heat > 800 || tip < 1 || heel < 1 || tip + heel > 17 || tip > 16 || heel > 16
                || strain == null || cracks < 0 || cracks > 2 || fuel < 0 || fuel > 24
                || left < 0 || right < 0 || left > 4 || right > 4 || welded && (left + right > 0 || sealed)
                || !welded && (tip != 6 || heel != 6)) throw new IllegalArgumentException("Invalid billet");
    }

    /**
     * Compare the two supported ends, then check the spine or the cavity seal.
     */
    public int imbalance() {
        return this.welded ? Math.abs(this.heel - this.tip) - 2 : this.left - this.right;
    }

    public boolean sameLoad(Forge other) {
        return this.welded == other.welded && this.sealed == other.sealed && this.tip == other.tip && this.heel == other.heel
                && this.left == other.left && this.right == other.right && this.cracks == other.cracks
                && this.strain.west == other.strain.west && this.strain.center == other.strain.center && this.strain.east == other.strain.east;
    }

    public Result inspect() {
        if (this.cracks == 2 || this.burnt()) return Result.SCRAP;
        if (this.peak() >= 60 || this.stress() != 0 || this.imbalance() != 0) return Result.WORK;
        if (this.welded && this.tip == 7 && this.heel == 5) return Result.KNIFE;
        if (this.welded && this.tip == 5 && this.heel == 7) return Result.SWORD;
        if (!this.welded && this.left > 0 && this.right > 0 && this.left == this.right)
            return this.sealed ? Result.POT : Result.PAN;
        return Result.WORK;
    }

    public Forge apply(Move move) {
        return this.apply(move, 620, 780, 100);
    }

    public Forge apply(Move move, int min, int max, int step) {
        return this.apply(move, min, max, step, 1);
    }

    public Forge apply(Move move, int min, int max, int step, int weight) {
        if (weight != 1 && weight != 2) throw new IllegalArgumentException("Press weight");
        if (this.cracks == 2 || this.sealed || this.burnt()) return this;
        int h = this.heat, t = this.tip, b = this.heel, c = this.cracks, f = this.fuel, l = this.left, r = this.right;
        Strain s = this.strain;
        boolean w = this.welded, z = false;
        int a = this.west, d = this.east;
        boolean hot = this.coldest() >= min && this.peak() <= max;
        switch (move) {
            case HEAT -> {
                if (this.secondsLeft() < 5 || this.coldest() == 800) return this;
                h = Math.min(800, h + step);
                a = Math.min(800, a + step);
                d = Math.min(800, d + step);
                f--;
            }
            case COOL -> {
                return this.cool(Medium.AIR);
            }
            case WELD -> {
                if (hot && l + r == 0) w = true;
            }
            case RELIEVE -> {
                return this.relieve(Zone.ALL, min, max);
            }
            case SEAL -> {
                if (!w && this.peak() < 60 && this.stress() == 0 && l == r && l > 0) z = true;
            }
            case PRESS_LEFT, PRESS_RIGHT, RETURN_LEFT, RETURN_RIGHT -> {
                Zone source = switch (move) {
                    case PRESS_LEFT -> Zone.WEST;
                    case RETURN_LEFT -> w ? Zone.CENTER : Zone.WEST;
                    case PRESS_RIGHT -> w ? Zone.CENTER : Zone.EAST;
                    default -> Zone.EAST;
                };
                int local = switch (source) {
                    case WEST -> this.west;
                    case CENTER -> this.heat;
                    default -> this.east;
                };
                if (local < min || local > max) {
                    c++;
                    break;
                }
                int delta = move == Move.PRESS_LEFT || move == Move.PRESS_RIGHT ? weight : -weight;
                boolean first = move == Move.PRESS_LEFT || move == Move.RETURN_LEFT;
                if (w) {
                    if (first) t -= delta;
                    else b += delta;
                    if (t < 1 || b < 1 || t + b > 17) return this;
                } else {
                    if (first) l += delta;
                    else r += delta;
                    if (l < 0 || r < 0 || l > 4 || r > 4) return this;
                }
                s = this.strain.change(source, this.strain.flipped ? -weight : weight);
                if (s == this.strain) return this;
            }
            case TEST -> {
                return this;
            }
        }
        return new Forge(h, t, b, s, c, f, l, r, w, z, a, d, this.spent, this.westBurn, this.centerBurn, this.eastBurn);
    }
}

package com.iafenvoy.cofire.world;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public record FlameGift(int tier, Holder<Item> offering, int required, Optional<FlameStudy> study, List<Power> powers) {
    public enum Kind {STRIKE, MEND, TEMPER, SIMMER, SHELTER}

    public record Power(Kind kind, int strength) {
        public static final Codec<Power> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.comapFlatMap(s -> {
                    try {
                        return DataResult.success(Kind.valueOf(s.toUpperCase(Locale.ROOT)));
                    } catch (IllegalArgumentException ex) {
                        return DataResult.error(() -> "Unknown flame power " + s);
                    }
                }, (Kind k) -> k.name().toLowerCase(Locale.ROOT)).fieldOf("kind").forGetter(Power::kind),
                Codec.intRange(1, 30).fieldOf("strength").forGetter(Power::strength)
        ).apply(i, Power::new));
    }

    public static final Codec<FlameGift> CODEC = RecordCodecBuilder.<FlameGift>create(i -> i.group(
            Codec.intRange(1, 5).fieldOf("tier").forGetter(FlameGift::tier),
            BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("offering").forGetter(FlameGift::offering),
            Codec.intRange(0, 99).fieldOf("required").forGetter(FlameGift::required),
            FlameStudy.CODEC.optionalFieldOf("study").forGetter(FlameGift::study),
            Power.CODEC.listOf(1, 2).fieldOf("powers").forGetter(FlameGift::powers)
    ).apply(i, FlameGift::new)).validate(g -> g.powers.stream().map(Power::kind).distinct().count() == g.powers.size()
            ? DataResult.success(g) : DataResult.error(() -> "Duplicate flame power"));

    public FlameGift {
        powers = List.copyOf(powers);
    }

    public record Memory(List<Identifier> drawn, List<Identifier> known, Optional<Identifier> active, long ready) {
        public static final MapCodec<Memory> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.listOf().fieldOf("drawn").forGetter(Memory::drawn),
                Identifier.CODEC.listOf().fieldOf("known").forGetter(Memory::known),
                Identifier.CODEC.optionalFieldOf("active").forGetter(Memory::active),
                Codec.LONG.fieldOf("ready").forGetter(Memory::ready)
        ).apply(i, Memory::new));
    }

    // One uninterrupted session. Logout and respawn start a fresh cycle.

    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(CofireAttachments.FLAME_MEMORY.get()))
            return;
        if (!player.isAlive() || player.isSpectator()) {
            player.removeData(CofireAttachments.FLAME_MEND_TICKS.get());
            return;
        }
        int cooldown = strikeCooldown(player);
        if (cooldown > 0 && player.tickCount % 5 == 0)
            player.sendSystemMessage(Component.translatable("cofire.flame.cooldown", (cooldown + 19) / 20), true);
        if (player.getData(CofireAttachments.FLAME_MEMORY.get()).active.isEmpty()) return;
        int elapsed = player.getData(CofireAttachments.FLAME_MEND_TICKS.get()) + 1;
        player.setData(CofireAttachments.FLAME_MEND_TICKS.get(), elapsed % 120);
        if (elapsed == 120 && player.getHealth() < player.getMaxHealth()) {
            int mend = strength(player, Kind.MEND);
            if (mend > 0) player.heal(mend / 10f);
        }
    }

    private static List<Identifier> add(List<Identifier> ids, Identifier id) {
        if (ids.contains(id)) return ids;
        ArrayList<Identifier> result = new ArrayList<>(ids);
        result.add(id);
        return List.copyOf(result);
    }

    public static void drawn(Player player, Identifier id) {
        Memory m = player.getData(CofireAttachments.FLAME_MEMORY.get());
        player.setData(CofireAttachments.FLAME_MEMORY.get(), new Memory(add(m.drawn, id), m.known, m.active, m.ready));
    }

    public static boolean personallyDrawn(Player player, Identifier id) {
        return player.getData(CofireAttachments.FLAME_MEMORY.get()).drawn.contains(id);
    }

    public static List<Identifier> known(Player player) {
        return List.copyOf(player.getData(CofireAttachments.FLAME_MEMORY.get()).known);
    }

    /**
     * Current personally summoned flame, if any. This is safe for integrations to query on either side.
     */
    public static Optional<Identifier> active(Player player) {
        return player.hasData(CofireAttachments.FLAME_MEMORY.get()) ? player.getData(CofireAttachments.FLAME_MEMORY.get()).active : Optional.empty();
    }

    /**
     * Remaining melee-flame bonus cooldown in server ticks. Zero means the next valid hit may trigger it.
     */
    public static int strikeCooldown(Player player) {
        if (!player.hasData(CofireAttachments.FLAME_MEMORY.get())) return 0;
        long now = player.level().getGameTime();
        long ready = player.getData(CofireAttachments.FLAME_MEMORY.get()).ready;
        if (ready <= now) return 0;
        long ticks = ready - now;
        return (int) Math.min(Integer.MAX_VALUE, ticks);
    }

    private static long availableCount(Player player, Memory memory) {
        return memory.known.stream().distinct().filter(id -> Flame.lookup(player.registryAccess(), id)
                .flatMap(Flame::gift).isPresent()).count();
    }

    public Component status(Player player, Identifier id) {
        Memory memory = player.getData(CofireAttachments.FLAME_MEMORY.get());
        if (memory.known.contains(id)) {
            return Component.translatable(memory.active.filter(id::equals).isPresent()
                    ? "cofire.flame.status.called" : "cofire.flame.status.recognized");
        }
        MutableComponent result = Component.translatable(memory.drawn.contains(id)
                ? "cofire.flame.status.drawn" : "cofire.flame.status.undrawn");
        this.study.ifPresent(rule -> result.append(" · ").append(rule.check(player).message()));
        if (this.required > 0)
            result.append(Component.translatable("cofire.flame.status.recognition", availableCount(player, memory), this.required));
        return result.append(Component.translatable("cofire.flame.status.offering"))
                .append(this.offering.value().getDefaultInstance().getHoverName());
    }

    public MutableComponent description() {
        MutableComponent result = Component.translatable("cofire.flame.gift.tier", this.tier);
        boolean first = true;
        for (Power power : this.powers) {
            if (!first) result.append(Component.translatable("cofire.flame.separator"));
            first = false;
            result.append(switch (power.kind) {
                case STRIKE -> Component.translatable("cofire.flame.power.strike", power.strength / 10f);
                case SHELTER -> Component.translatable("cofire.flame.power.shelter", power.strength);
                case MEND -> Component.translatable("cofire.flame.power.mend", power.strength / 10f);
                case TEMPER -> Component.translatable("cofire.flame.power.temper", power.strength);
                case SIMMER -> Component.translatable("cofire.flame.power.simmer", power.strength);
            });
        }
        return result;
    }

    public static Component invoke(Player player, Identifier id) {
        Flame flame = Flame.lookupOrThrow(player.registryAccess(), id);
        FlameGift gift = flame.gift().orElseThrow();
        return gift.apply(player, id, flame);
    }

    private Component apply(Player player, Identifier id, Flame flame) {
        Memory m = player.getData(CofireAttachments.FLAME_MEMORY.get());
        ItemStack held = player.getOffhandItem();
        if (!m.known.contains(id)) {
            long count = availableCount(player, m);
            if (!m.drawn.contains(id)) return Component.translatable("cofire.flame.invoke.draw_first");
            if (this.study.isPresent()) {
                FlameStudy.Check check = this.study.get().check(player);
                if (!check.passed()) return check.message();
            }
            if (count < this.required)
                return Component.translatable("cofire.flame.invoke.recognitions_needed", this.required - count);
            if (!held.is(this.offering)) return Component.translatable("cofire.flame.invoke.offering_needed")
                    .append(this.offering.value().getDefaultInstance().getHoverName());
            held.shrink(1);
        }
        player.removeData(CofireAttachments.FLAME_MEND_TICKS.get());
        boolean rest = m.active.filter(id::equals).isPresent();
        player.setData(CofireAttachments.FLAME_MEMORY.get(), new Memory(m.drawn, add(m.known, id), rest ? Optional.empty() : Optional.of(id), m.ready));
        return (rest ? Component.translatable("cofire.flame.invoke.extinguished", flame.displayName(id))
                : Component.translatable("cofire.flame.invoke.called", flame.displayName(id), this.description()))
                .withColor(flame.color());
    }

    private static int strength(Player player, Kind kind) {
        if (!player.hasData(CofireAttachments.FLAME_MEMORY.get())) return 0;
        Memory m = player.getData(CofireAttachments.FLAME_MEMORY.get());
        return m.active.filter(m.known::contains).flatMap(id -> Flame.lookup(player.registryAccess(), id))
                .flatMap(Flame::gift).stream().flatMap(g -> g.powers.stream())
                .filter(p -> p.kind == kind).mapToInt(Power::strength).findFirst().orElse(0);
    }

    public static int atLamp(Player player, BlockPos pos, Kind kind) {
        if (!player.hasData(CofireAttachments.FLAME_MEMORY.get())) return 0;
        Optional<Identifier> active = active(player);
        return active.isPresent() && active.equals(RainLamp.activeId(player.level(), pos)) ? strength(player, kind) : 0;
    }

    public static void damage(LivingDamageEvent.Pre event) {
        if (event.getNewDamage() <= 0) return;
        DamageSource damage = event.getSource();
        if (!damage.is(DamageTypes.PLAYER_ATTACK) && !damage.is(DamageTypes.MOB_ATTACK)
                && !damage.is(DamageTypes.MOB_ATTACK_NO_AGGRO) && !damage.is(DamageTypes.STING)) return;
        Entity source = damage.getDirectEntity();
        if (event.getEntity() instanceof ServerPlayer target && source instanceof LivingEntity melee) {
            if (melee instanceof Player player && !player.canHarmPlayer(target)) return;
            int guard = strength(target, Kind.SHELTER);
            if (guard > 0) event.setNewDamage(event.getNewDamage() * (1 - guard / 100f));
        }
        if (!(source instanceof ServerPlayer attacker) || attacker == event.getEntity() || attacker.isSpectator())
            return;
        if (!attacker.hasData(CofireAttachments.FLAME_MEMORY.get())) return;
        Memory m = attacker.getData(CofireAttachments.FLAME_MEMORY.get());
        long now = attacker.level().getGameTime();
        if (now < m.ready) return;
        int strike = strength(attacker, Kind.STRIKE);
        if (strike > 0) {
            event.setNewDamage(event.getNewDamage() + strike / 10f);
            attacker.setData(CofireAttachments.FLAME_MEMORY.get(), new Memory(m.drawn, m.known, m.active, now + 60));
        }
    }
}


package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.world.Flame;
import com.iafenvoy.cofire.world.FlameGift;
import com.mojang.authlib.GameProfile;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Optional;
import java.util.UUID;

final class FlameCombatTests {
    private static void expect(String name, float actual, float expected) {
        if (Math.abs(actual - expected) > 0.001f)
            throw new AssertionError(name + " expected " + expected + " actual " + actual);
    }

    private static float hit(ServerPlayer player, LivingEntity target, DamageSource source) {
        target.invulnerableTime = 0;
        target.setHealth(target.getMaxHealth());
        float before = target.getHealth();
        target.hurtServer(player.level(), source, 4);
        return before - target.getHealth();
    }

    private static void pulse(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.tickCount++;
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        }
    }

    private static void verifyCombatPowers(ServerPlayer player, Cow cow, Zombie zombie) {
        AttachmentType<FlameGift.Memory> key = CofireAttachments.FLAME_MEMORY.get();
        FlameGift.Memory original = player.getData(key);
        DamageSources sources = player.damageSources();
        int tested = 0;
        try {
            for (Identifier id : original.known()) {
                FlameGift gift = Flame.lookupOrThrow(player.registryAccess(), id).gift().orElseThrow();
                // Start each case with no pending hit. The switch test below keeps the real timer.
                player.setData(key, new FlameGift.Memory(original.drawn(), original.known(), Optional.empty(), 0));
                FlameGift.invoke(player, id);
                for (FlameGift.Power power : gift.powers()) {
                    float value = power.strength();
                    switch (power.kind()) {
                        case STRIKE ->
                                expect(id + " strike", hit(player, cow, sources.playerAttack(player)), 4 + value / 10);
                        case SHELTER ->
                                expect(id + " guard", hit(player, player, sources.mobAttack(zombie)), 4 * (1 - value / 100));
                        case MEND -> {
                            player.setHealth(10);
                            player.setData(CofireAttachments.FLAME_MEND_TICKS.get(), 119);
                            FlameGift.onPlayerTickPost(new PlayerTickEvent.Post(player));
                            expect(id + " heal", player.getHealth(), 10 + value / 10);
                        }
                        default -> {
                            continue;
                        }
                    }
                    tested++;
                }
            }
            if (tested == 0) throw new AssertionError("no combat flames exercised");
            System.out.println("CoFire combat powers verified: " + tested);
        } finally {
            player.setData(key, original);
            player.removeData(CofireAttachments.FLAME_MEND_TICKS.get());
        }
    }

    static void run(ServerPlayer player) {
        player.connection.markClientLoaded();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        Cow cow = EntityType.COW.create(player.level(), EntitySpawnReason.COMMAND);
        Zombie zombie = EntityType.ZOMBIE.create(player.level(), EntitySpawnReason.COMMAND);
        verifyCombatPowers(player, cow, zombie);
        DamageSources damage = player.damageSources();
        DamageSource attack = damage.playerAttack(player);
        Identifier guard = Identifier.parse("cofire:brook_5");
        Identifier strike = Identifier.parse("cofire:tide");
        Identifier mend = Identifier.parse("cofire:rain");
        FlameGift.invoke(player, guard);
        if (!FlameGift.active(player).orElseThrow().equals(guard))
            throw new AssertionError("active flame query did not follow summon");
        expect("mob melee", hit(player, player, damage.mobAttack(zombie)), 3.92f);
        expect("environment", hit(player, player, damage.generic()), 4);
        FlameGift.invoke(player, strike);
        if (!FlameGift.active(player).orElseThrow().equals(strike))
            throw new AssertionError("active flame query did not follow switch");
        expect("other damage", hit(player, cow, damage.thorns(player)), 4);
        expect("strike", hit(player, cow, attack), 4.2f);
        if (FlameGift.strikeCooldown(player) != 60)
            throw new AssertionError("strike cooldown was not exposed");
        FlameGift.invoke(player, guard);
        FlameGift.invoke(player, strike);
        expect("shared cooldown", hit(player, cow, attack), 4);
        TestSession peer = TestSession.open(player.level(), new GameProfile(UUID.randomUUID(), "FlamePeer"));
        try {
            ServerPlayer second = peer.player();
            second.connection.markClientLoaded();
            second.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            AttachmentType<FlameGift.Memory> key = CofireAttachments.FLAME_MEMORY.get();
            FlameGift.Memory memory = player.getData(key);
            second.setData(key, new FlameGift.Memory(memory.drawn(), memory.known(), Optional.empty(), 0));
            FlameGift.invoke(second, strike);
            expect("independent cooldown", hit(second, cow, damage.playerAttack(second)), 4.2f);
            FlameGift.invoke(second, guard);
            expect("independent guard", hit(second, second, damage.mobAttack(zombie)), 3.92f);
            expect("guard only affects owner", hit(player, player, damage.mobAttack(zombie)), 4);
            long now = player.level().getGameTime();
            player.setData(key, new FlameGift.Memory(memory.drawn(), memory.known(), memory.active(), now + 1));
            expect("last cooldown tick", hit(player, cow, attack), 4);
            player.setData(key, new FlameGift.Memory(memory.drawn(), memory.known(), memory.active(), now));
            expect("first available tick", hit(player, cow, attack), 4.2f);
        } finally {
            peer.channel().finishAndReleaseAll();
        }
        FlameGift.invoke(player, mend);
        player.setHealth(10);
        player.tickCount = 119;
        pulse(player, 119);
        expect("early", player.getHealth(), 10);
        FlameGift.invoke(player, guard);
        FlameGift.invoke(player, mend);
        pulse(player, 119);
        expect("switched", player.getHealth(), 10);
        pulse(player, 1);
        expect("full cycle", player.getHealth(), 10.2f);
        FlameGift.invoke(player, mend);
        pulse(player, 120);
        expect("rested", player.getHealth(), 10.2f);
        expect("rest", hit(player, player, damage.mobAttack(zombie)), 4);
    }
}

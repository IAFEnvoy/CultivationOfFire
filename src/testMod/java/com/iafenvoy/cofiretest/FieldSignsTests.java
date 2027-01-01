package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.block.LotusFurnace;
import com.iafenvoy.cofire.crafting.*;
import com.iafenvoy.cofire.cultivation.DailyAura;
import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.formation.FormationRest;
import com.iafenvoy.cofire.item.PotItem;
import com.iafenvoy.cofire.registry.*;
import com.iafenvoy.cofire.talisman.*;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.data.formation.Formation;
import com.iafenvoy.mxt.data.item.TalismanComponent;
import com.iafenvoy.mxt.data.talisman.Talisman;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.data.talisman.TalismanUse;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.formation.FormationInstance;
import com.iafenvoy.mxt.runtime.formation.FormationWorldAttachment;
import com.iafenvoy.mxt.runtime.formation.FormationWorldService;
import com.iafenvoy.mxt.runtime.item.QualityService;
import com.iafenvoy.mxt.runtime.talisman.TalismanService;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static net.minecraft.world.InteractionHand.MAIN_HAND;

final class FieldSignsTests {

    private static void check(boolean result, String reason) {
        if (!result) throw new IllegalStateException("field signs " + reason);
    }

    private static TalismanUse use(ServerPlayer player, String key) {
        ResourceKey<Talisman> id = ResourceKey.create(MxtResourceKeys.TALISMAN, Identifier.parse("cofire:" + key));
        Holder.Reference<Talisman> definition = player.level().registryAccess().lookupOrThrow(MxtResourceKeys.TALISMAN).getOrThrow(id);
        return new TalismanUse(player, FormulaContext.of(player), player.position(), definition);
    }

    private final Map<String, ItemStack> samples = new HashMap<>();

    private void cast(ServerPlayer player, String id) {
        ItemStack paper = this.samples.get(id).copy();
        for (int i = 0; i < 200 && player.getCooldowns().isOnCooldown(paper); i++) player.getCooldowns().tick();
        player.setItemInHand(MAIN_HAND, paper);
        player.setShiftKeyDown(false);
        paper.getItem().use(player.level(), player, MAIN_HAND);
        check(player.getMainHandItem().isEmpty(), id + " consumed");
        System.out.println("SCRIPT_CAST " + id);
    }

    private void ward(ServerPlayer p, String key) {
        TalismanUse use = use(p, key);
        TalismanType type = use.definition().value().type();
        TalismanType.Plan plan = type.plan(use);
        check(plan.runnable(), key + " available");
        this.cast(p, key);
        check(!type.plan(use).runnable(), key + " cannot stack");
    }

    private static float shoot(ServerPlayer p, double distance, double speed) {
        ServerLevel level = p.level();
        Arrow arrow = new Arrow(level, p.getX(), p.getY() + 1, p.getZ() + distance, Items.ARROW.getDefaultInstance(), null);
        arrow.setNoGravity(true);
        arrow.setBaseDamage(5.9 / speed);
        arrow.setDeltaMovement(0, 0, -Math.copySign(speed, distance));
        float health = p.getHealth();
        p.invulnerableTime = 0;
        check(level.addFreshEntity(arrow), "spawn arrow");
        try {
            for (int tick = 0; tick < 10 && !arrow.isRemoved(); tick++) level.tickNonPassenger(arrow);
            check(arrow.isRemoved(), "arrow struck target " + distance);
            float loss = health - p.getHealth();
            p.setHealth(health);
            return loss;
        } finally {
            arrow.discard();
        }
    }

    private void rest(ServerPlayer player, BlockPos center, boolean low) {
        ServerLevel world = player.level();
        FormationWorldAttachment index = world.getData(MxtAttachments.FORMATION_WORLD);
        FormationInstance original = index.get(center).orElseThrow();
        Holder<Resource> qi = DailyAura.find(player).orElseThrow().value().resource();
        ResourceHolderAttachment wallet = player.getData(SaturnAttachments.RESOURCE_HOLDER);
        wallet.set(qi, low ? 17 : 90);
        TalismanUse use = use(player, "sg_stop");
        ItemStack paper = this.samples.get("sg_stop").copy();
        if (low) QualityService.set(paper, player.registryAccess()
                .lookupOrThrow(MxtResourceKeys.ITEM_QUALITY).get(Identifier.parse("cofire:low")).orElseThrow());
        player.setItemInHand(MAIN_HAND, paper);
        player.setShiftKeyDown(false);
        player.setPos(center.above(4).getBottomCenter());
        FakePlayer outsider = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "OtherScribe"));
        outsider.setPos(player.position());
        outsider.setXRot(90);
        outsider.setItemInHand(MAIN_HAND, paper.copy());
        check(!use.definition().value().type().plan(use(outsider, "sg_stop")).runnable(), "non-owner refused");
        check(use.definition().value().type().plan(use).runnable(), "owner may pause");
        for (int tick = 0; tick < 200 && player.getCooldowns().isOnCooldown(paper); tick++)
            player.getCooldowns().tick();
        InteractionResult result = paper.use(world, player, MAIN_HAND);
        check(paper.isEmpty() && index.get(center).isEmpty(), "rest low=" + low + " result=" + result + " item=" + paper + " active=" + index.get(center).isPresent());
        player.setPos(center.north(2).above(4).getBottomCenter());
        check(!FormationProbe.powered(player).orElseThrow(), "resting node");
        Formation def = world.registryAccess().lookupOrThrow(MxtResourceKeys.FORMATION).getValue(original.formation());
        check(FormationWorldService.activate(world, center, original.formation(),
                def, wallet, FormulaContext.of(player), player.getUUID()).getData().isEmpty()
                && wallet.get(qi) == (low ? 17 : 90), "reserved without charging");
        AttachmentType<List<FormationRest.Rest>> key = CofireAttachments.FORMATION_RESTS.get();
        FormationRest.Rest pending = world.getData(key).stream().filter(r -> r.at().equals(center)).findFirst().orElseThrow();
        check(pending.until() == world.getGameTime() + (low ? 100 : 200), "rest grade");
        FormationRest.advance(world);
        check(index.get(center).isEmpty(), "no early restart");
        RegistryOps<Tag> ops = world.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Codec<FormationRest.Rest> codec = FormationRest.Rest.CODEC;
        FormationRest.Rest saved = codec.parse(ops, codec.encodeStart(ops, pending).getOrThrow()).getOrThrow();
        world.setData(key, world.getData(key).stream().map(r -> r == pending ?
                new FormationRest.Rest(center, saved.instance(), saved.payer(), world.getGameTime()) : r).toList());
        FormationRest.advance(world);
        FormationRest.advance(world);
        check(!FormationRest.sleeping(world, center), "cleared reservation");
        if (low) check(index.get(center).isEmpty() && wallet.get(qi) == 17, "unaffordable restart");
        else {
            FormationInstance resumed = index.get(center).orElseThrow();
            check(resumed.activatedAt() == original.activatedAt() && resumed.owners().contains(player)
                    && wallet.get(qi) == 72 && FormationProbe.powered(player).orElseThrow(), "one restart, original clock");
        }
    }

    private void probe(ServerLevel world, BlockPos table) {
        TestSession session = TestSession.scribe(world, table.above(12));
        ServerPlayer player = session.player();
        Holder.Reference<RealmStage> realm = player.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .get(Identifier.parse("cofire:hedao")).orElseThrow();
        player.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
        world.addNewPlayer(player);
        BlockPos center = StudyTests.relief(player);
        BlockPos node = center.north(2);
        try {
            TalismanUse use = use(player, "sg_probe");
            TalismanType probe = use.definition().value().type();
            player.setXRot(90);
            player.setPos(center.above(4).getBottomCenter());
            world.removeBlock(center.above(), false);
            check(!probe.plan(use).runnable(), "center hidden");
            player.setPos(node.above(4).getBottomCenter());
            TalismanType.Plan plan = probe.plan(use);
            check(plan.runnable() && FormationProbe.powered(player).orElseThrow(), "active outer node");
            this.cast(player, "sg_probe");
            world.setBlockAndUpdate(node.above(), Blocks.STONE.defaultBlockState());
            check(!probe.plan(use).runnable(), "occluded node");
            world.removeBlock(node.above(), false);
            this.rest(player, center, false);
            this.rest(player, center, true);
            check(!FormationProbe.powered(player).orElseThrow(), "intact inactive node");
            this.cast(player, "sg_probe");
            System.out.println("SCRIPT_ENV sg_probe");
            System.out.println("SCRIPT_ENV sg_stop");
            world.removeBlock(center.south(2), false);
            check(!probe.plan(use).runnable(), "broken formation");
        } finally {
            StudyTests.removeRelief(world, center);
            world.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            session.channel().finishAndReleaseAll();
        }
    }

    private void arrowFlight(ServerLevel world, BlockPos table) {
        TestSession session = TestSession.scribe(world, table.above(15));
        ServerPlayer p = session.player();
        p.setYRot(0);
        try {
            world.addNewPlayer(p);
            float full = shoot(p, 4, 3);
            check(full > 0, "arrow control");
            this.ward(p, "sg_parry");
            check(shoot(p, -4, 3) == full && shoot(p, 4, 3) == 0, "rear bypass and frontal parry");
            this.ward(p, "formula_7_combat");
            check(shoot(p, 4, 3) == full, "short shot bypasses distance ward");
            float far = shoot(p, 14, 3);
            check(Math.abs(far - full * .6) < .01 && shoot(p, 14, 3) == full, "one long shot " + far + "/" + full);
            this.ward(p, "formula_2_combat");
            check(shoot(p, 1.5, 3) == full, "arrow inside screen");
            float through = shoot(p, 4, 5);
            check(Math.abs(through - full * .7) < .01 && Math.abs(shoot(p, 7, 2) - through) < .01,
                    "fast and slow crossings " + through + "/" + full);
            this.ward(p, "formula_7_combat");
            check(Math.abs(shoot(p, 14, 3) - full * .42) < .01, "veil and distance stack once");
        } finally {
            world.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            session.channel().finishAndReleaseAll();
        }
    }

    private void consent(FakePlayer caster) {
        ServerLevel level = caster.level();
        ServerScoreboard board = level.getScoreboard();
        PlayerTeam team = board.addPlayerTeam("rite" + UUID.randomUUID().toString().substring(0, 6));
        FakePlayer ally = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "GuardAlly"));
        FakePlayer second = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "PulseTwo"));
        FakePlayer third = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "PulseThree"));
        Zombie attacker = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        ally.setPos(caster.position().add(1, 0, 0));
        attacker.setPos(ally.position().add(1, 0, 0));
        float health = caster.getHealth();
        try {
            for (FakePlayer p : List.of(ally, caster)) {
                p.connection.markClientLoaded();
                p.setInvulnerable(false);
                p.invulnerableTime = 0;
            }
            check(!RiteConsent.agree(ally, caster, true), "guard requires team");
            board.addPlayerToTeam(caster.getScoreboardName(), team);
            board.addPlayerToTeam(ally.getScoreboardName(), team);
            check(RiteConsent.agree(ally, caster, true), "guard consent");
            this.ward(caster, "formula_8_combat");
            float before = ally.getHealth();
            ally.hurtServer(level, level.damageSources().mobAttack(attacker), 10);
            check(Math.abs(before - ally.getHealth() - 7) < .01 && Math.abs(health - caster.getHealth() - 3) < .01, "guard splits first hit");
            ally.invulnerableTime = 0;
            ally.hurtServer(level, level.damageSources().mobAttack(attacker), 4);
            check(Math.abs(before - ally.getHealth() - 11) < .01, "guard spent");
            check(RiteConsent.agree(ally, caster, true), "guard renewal");
            board.removePlayerFromTeam(ally.getScoreboardName(), team);
            TalismanUse guard = use(caster, "formula_8_combat");
            check(!guard.definition().value().type().plan(guard).runnable(), "leave team invalidates guard");
            TalismanUse pulse = use(caster, "sg_pulse");
            TalismanType type = pulse.definition().value().type();
            RiteConsent.agree(ally, caster, false);
            RiteConsent.agree(second, caster, false);
            check(!type.plan(pulse).runnable(), "two cannot start countdown");
            RiteConsent.agree(third, caster, false);
            this.ward(caster, "sg_pulse");
            for (FakePlayer p : List.of(ally, second, third)) RiteConsent.agree(p, caster, false);
            check(!type.plan(pulse).runnable(), "countdown cannot overlap");
            RiteConsent.leave(new PlayerEvent.PlayerLoggedOutEvent(third));
            check(!type.plan(pulse).runnable(), "logout invalidates consent");
            RiteConsent.agree(third, caster, false);
            check(type.plan(pulse).runnable(), "fresh consent after interrupted countdown");
            NeoForge.EVENT_BUS.post(
                    new PlayerEvent.PlayerChangedDimensionEvent(
                            second, level.dimension(), Level.NETHER));
            check(!type.plan(pulse).runnable(), "dimension change clears agreement");
        } finally {
            RiteConsent.leave(new PlayerEvent.PlayerLoggedOutEvent(caster));
            board.removePlayerTeam(team);
            caster.setHealth(health);
            caster.invulnerableTime = 0;
        }
    }

    private void wards(FakePlayer p, BlockPos floor) {
        ServerLevel level = p.level();
        BlockState ground = level.getBlockState(floor);
        this.ward(p, "safe");
        p.setDeltaMovement(Vec3.ZERO);
        p.knockback(.5, 1, 0);
        check(p.getDeltaMovement().lengthSqr() == 0, "stake absorbs one impulse");
        this.ward(p, "formula_3_combat");
        level.setBlockAndUpdate(floor, Blocks.SAND.defaultBlockState());
        p.setOnGround(false);
        p.knockback(.5, 1, 0);
        check(p.getDeltaMovement().x < -.4, "airborne sand bypass");
        p.setOnGround(true);
        p.setDeltaMovement(Vec3.ZERO);
        p.knockback(.5, 1, 0);
        check(p.getDeltaMovement().lengthSqr() == 0, "sand still protects on landing");
        level.setBlockAndUpdate(floor, ground);
        this.ward(p, "formula_4_combat");
        Zombie attacker = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        attacker.setPos(p.position().add(0, 0, 1));
        p.connection.markClientLoaded();
        p.setInvulnerable(false);
        Supplier<Float> strike = () -> {
            float health = p.getHealth();
            p.invulnerableTime = 0;
            check(p.hurtServer(level, level.damageSources().mobAttack(attacker), 4), "melee hit accepted");
            float loss = health - p.getHealth();
            p.setHealth(health);
            return loss;
        };
        float first = strike.get(), second = strike.get();
        check(second > 0 && Math.abs(first - second * .65) < .01, "shell frontal mitigation once " + first + "/" + second);
        this.ward(p, "formula_4_combat");
        attacker.setPos(p.position().add(0, 0, -1));
        check(strike.get() == second, "rear hit bypasses shell");
        attacker.setPos(p.position().add(0, 0, 1));
        check(strike.get() == second, "rear hit breaks shell");
        p.setInvulnerable(true);
        p.invulnerableTime = 0;
        p.setDeltaMovement(Vec3.ZERO);
    }

    private void survey(FakePlayer p, BlockPos site) {
        ServerLevel world = p.level();
        for (String key : new String[]{"formula_2_survey", "formula_4_survey", "formula_5_survey"}) {
            this.cast(p, key);
        }
        check(p.getEffect(CofireControlEffects.VENT).getDuration() == 240
                && p.getEffect(CofireControlEffects.SEEP).getDuration() == 200
                && p.getEffect(CofireControlEffects.MUD_EDGE).getDuration() == 300, "survey durations");
        List<BlockPos> frame = List.of(site.above(), site.below(), site.east(), site.west());
        frame.forEach(at -> world.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
        check(LandSigns.vent(world, site) && CofireControlEffects.VENT.get().reveal(p) == 1, "wind opening");
        world.setBlockAndUpdate(site.south(), Blocks.STONE.defaultBlockState());
        check(!LandSigns.vent(world, site), "sealed vent");
        world.setBlockAndUpdate(site.south(2), Blocks.WATER.defaultBlockState());
        check(LandSigns.seep(world, site) && CofireControlEffects.SEEP.get().reveal(p) > 0, "water behind wall");
        world.setBlockAndUpdate(site.south(2), Blocks.AIR.defaultBlockState());
        check(!LandSigns.seep(world, site), "dry wall");
        world.removeBlock(site.south(), false);
        frame.forEach(at -> world.removeBlock(at, false));
        BlockPos surface = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, site).above(2);
        world.setBlockAndUpdate(surface.below(), Blocks.MUD.defaultBlockState());
        Holder.Reference<WorldClock> clock = world.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        long day = world.getOverworldClockTime();
        float rain = world.getRainLevel(1);
        try {
            world.getServer().clockManager().setTotalTicks(clock, 6000);
            world.setRainLevel(0);
            world.updateSkyBrightness();
            check(LandSigns.mudEdge(world, surface), "exposed mud sky=" + world.canSeeSky(surface)
                    + " dark=" + world.isDarkOutside() + " rain=" + world.isRaining() + " block=" + world.getBlockState(surface) + " floor=" + world.getBlockState(surface.below()));
            world.setRainLevel(1);
            check(!LandSigns.mudEdge(world, surface), "rain hides mud");
            world.setRainLevel(0);
            world.setBlockAndUpdate(surface.above(), Blocks.STONE.defaultBlockState());
            check(!LandSigns.mudEdge(world, surface), "shaded mud");
        } finally {
            world.getServer().clockManager().setTotalTicks(clock, day);
            world.setRainLevel(rain);
            world.updateSkyBrightness();
        }
        world.removeBlock(surface.above(), false);
        world.removeBlock(surface.below(), false);
        p.removeAllEffects();
        System.out.println("SCRIPT_ENV formula_2_survey");
        System.out.println("SCRIPT_ENV formula_4_survey");
        System.out.println("SCRIPT_ENV formula_5_survey");
    }

    private void interruptAndShed(ServerPlayer player, LivingEntity foe) {
        ServerLevel world = player.level();
        TalismanUse chime = use(player, "sg_chime");
        TalismanType interrupt = chime.definition().value().type();
        InteractionHand hand = MAIN_HAND;
        foe.setItemInHand(hand, Items.SHIELD.getDefaultInstance());
        foe.startUsingItem(hand);
        check(!interrupt.plan(chime).runnable(), "blocking is not charging");
        foe.stopUsingItem();
        foe.setItemInHand(hand, Items.BOW.getDefaultInstance());
        foe.startUsingItem(hand);
        this.cast(player, "sg_chime");
        check(!foe.isUsingItem(), "bow interrupted");
        foe.startUsingItem(hand);
        check(foe.isUsingItem() && !interrupt.plan(chime).runnable()
                && foe.getPersistentData().getLongOr("cofire:chime_until", 0) == world.getGameTime() + 200, "interrupt protection");
        foe.stopUsingItem();
        foe.setItemInHand(hand, ItemStack.EMPTY);
        TalismanUse shed = use(player, "sg_cast");
        TalismanType release = shed.definition().value().type();
        DeferredHolder<MobEffect, MobEffect> binding = CofireControlEffects.PIN;
        Holder<MobEffect> slow = MobEffects.SLOWNESS;
        player.addEffect(new MobEffectInstance(slow, 80));
        check(!release.plan(shed).runnable(), "ordinary slowness retained");
        player.addEffect(new MobEffectInstance(binding, 80, 1));
        this.cast(player, "sg_cast");
        check(player.getEffect(binding).getAmplifier() == 0 && player.hasEffect(slow), "shed one layer");
        player.removeEffect(binding);
        player.removeEffect(slow);
        DamageSource hit = world.damageSources().playerAttack(player);
        foe.invulnerableTime = 0;
        check(!foe.hurtServer(world, hit, 1) && player.getPersistentData().getLongOr("cofire:shed_until", 0)
                == world.getGameTime() + 60, "rest after shedding");
        player.getPersistentData().putLong("cofire:shed_until", world.getGameTime());
        check(foe.hurtServer(world, hit, 1), "rest expired");
    }

    static void run(GameTestHelper helper) {
        new FieldSignsTests().exercise(helper);
    }

    private void exercise(GameTestHelper helper) {
        ServerLevel world = helper.getLevel();
        BlockPos table = helper.absolutePos(new BlockPos(2, 1, 2));
        Tests.room(world, table, Direction.EAST);
        BlockPos floor = table.south().below();
        for (int i = -4; i <= 5; i++) {
            world.setBlockAndUpdate(floor.south(i), Blocks.STONE.defaultBlockState());
            world.setBlockAndUpdate(floor.south(i).above(), Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(floor.south(i).above(2), Blocks.AIR.defaultBlockState());
        }
        Tests.room(world, table, Direction.EAST);
        var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "FieldScribe")) {
            @Override
            public boolean isEyeInFluid(@NonNull TagKey<Fluid> tag) {
                return tag == FluidTags.WATER && this.getXRot() > 0;
            }

            @Override
            public void teleportTo(double x, double y, double z) {
                this.setPos(x, y, z);
            }
        };
        Vec3 foot = Vec3.atBottomCenterOf(floor.above());
        player.setPos(foot);
        player.setYRot(0);
        player.setXRot(0);
        player.setOnGround(true);

        Map.of("sg_parry", 40, "formula_2_combat", 80, "formula_3_combat", 100,
                "formula_4_combat", 120, "formula_7_combat", 160, "safe", 200).forEach((key, duration) -> {
            FakePlayer timed = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "TimedWard"));
            timed.setPos(foot.add(0, 20, 0));
            timed.setYRot(0);
            TalismanUse cast = use(timed, key);
            TalismanType type = cast.definition().value().type();
            type.apply(cast, type.plan(cast));
            helper.runAfterDelay(duration - 1, () -> check(!type.plan(cast).runnable(), "premature expiry " + key));
            helper.runAfterDelay(duration, () -> check(type.plan(cast).runnable(), "late expiry " + key));
        });
        helper.runAfterDelay(201, helper::succeed);
        player.connection.markClientLoaded();
        player.setInvulnerable(true);
        player.setXRot(90);
        TalismanUse alarm = use(player, "sg_trip");
        TalismanType sand = alarm.definition().value().type();
        TalismanType.Plan placement = sand.plan(alarm);
        check(placement.runnable(), "ground accepts alarm");
        sand.apply(alarm, placement);
        Cow cow = EntityType.COW.create(world, EntitySpawnReason.COMMAND);
        cow.setNoAi(true);
        cow.setPos(foot.add(0, 0, 2.1));
        check(world.addFreshEntity(cow), "alarm livestock");
        cow.setOnGround(true);
        ServerTickEvent.Post tick = new ServerTickEvent.Post(() -> true, world.getServer());
        NeoForge.EVENT_BUS.post(tick);
        check(!sand.plan(alarm).runnable(), "outside radius stays armed");
        cow.setPos(foot.add(0, 0, 2));
        cow.setOnGround(true);
        NeoForge.EVENT_BUS.post(tick);
        check(sand.plan(alarm).runnable(), "livestock trips alarm at boundary");
        TalismanUse trail = use(player, "sg_trace");
        TalismanType trace = trail.definition().value().type();
        BlockPos mud = floor.south(2);
        world.setBlockAndUpdate(mud, Blocks.MUD.defaultBlockState());
        cow.setPos(foot.add(0, -.125, 2));
        cow.setOnGround(true);
        EntityTickEvent.Post step = new EntityTickEvent.Post(cow);
        NeoForge.EVENT_BUS.post(step);
        check(!trace.plan(trail).runnable(), "stationary livestock leaves no trail");
        cow.setPos(cow.position().add(0, 0, .2));
        cow.setOnGround(true);
        NeoForge.EVENT_BUS.post(step);
        cow.discard();
        check(trace.plan(trail).runnable(), "mud holds anonymous print after livestock leaves");
        player.setPos(foot.add(0, 0, -5));
        check(!trace.plan(trail).runnable(), "trail outside radius");
        player.setPos(foot);
        world.setBlockAndUpdate(mud, Blocks.STONE.defaultBlockState());
        check(!trace.plan(trail).runnable(), "replaced mud hides print");
        player.setXRot(0);
        TalismanUse jump = use(player, "sg_skip");
        TalismanType skip = jump.definition().value().type();
        TalismanType.Plan plan = skip.plan(jump);
        check(plan.runnable(), "open lane");
        skip.apply(jump, plan);
        check(Math.abs(player.getZ() - foot.z - 4) < .001, "four blocks");
        player.setPos(foot);
        world.setBlockAndUpdate(floor.south(2).above(), Blocks.STONE.defaultBlockState());
        plan = skip.plan(jump);
        check(plan.runnable(), "room before wall");
        skip.apply(jump, plan);
        check(player.getZ() > foot.z && player.getZ() < foot.z + 2, "wall stopped leap");
        player.setPos(foot);
        player.setOnGround(false);
        check(!skip.plan(jump).runnable(), "airborne leap refused");
        player.setOnGround(true);

        BlockPos wall = floor.south(2).above(2);
        world.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        TalismanUse echo = use(player, "sg_echo");
        check(echo.definition().value().type().plan(echo).runnable(), "solid face");
        TalismanUse kiln = use(player, "formula_3_survey");
        TalismanType sounding = kiln.definition().value().type();
        player.setXRot(90);
        check(!sounding.plan(kiln).runnable(), "kiln requires bricks");
        world.setBlockAndUpdate(floor, Blocks.BRICKS.defaultBlockState());
        check(sounding.plan(kiln).runnable(), "kiln underfoot");
        world.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        player.setXRot(0);
        TalismanUse pocket = use(player, "sg_air");
        check(!pocket.definition().value().type().plan(pocket).runnable(), "dry air scan refused");
        player.setXRot(5);
        check(pocket.definition().value().type().plan(pocket).runnable(), "underwater air scan");
        player.setXRot(0);

        world.removeBlock(wall, false);
        world.removeBlock(wall.below(), false);

        Holder.Reference<RealmStage> rank = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:lianqi")));
        player.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        ResourceHolderAttachment pool = player.getData(SaturnAttachments.RESOURCE_HOLDER);
        Holder<Resource> qi = rank.value().aura().value().resource();
        pool.set(qi, 12);
        player.setItemInHand(MAIN_HAND, Tests.item("ink_paper").getDefaultInstance());
        IntConsumer write = n -> {
            Vec3 point = Vec3.atLowerCornerOf(table).add(((n - 1) % 3 + .5) / 3, 1, ((n - 1) / 3 + .5) / 3);
            BlockHitResult hit = new BlockHitResult(point, Direction.UP, table, false);
            ItemStack stack = player.getMainHandItem();
            stack.getItem().onItemUseFirst(stack, new UseOnContext(player, MAIN_HAND, hit));
        };
        player.setItemInHand(MAIN_HAND, Tests.item("ink_paper").getDefaultInstance());
        "75126".chars().forEach(c -> write.accept(c - '0'));
        check(Workshop.inspect(player.getMainHandItem()).strokes().equals("7512"), "cinnabar rejected before final stroke");
        player.setItemInHand(MAIN_HAND, Tests.item("ink_paper").getDefaultInstance());
        "78963258".chars().forEach(c -> write.accept(c - '0'));
        check(Workshop.inspect(player.getMainHandItem()).strokes().equals("78963258"), "hop route written");
        player.setShiftKeyDown(true);
        write.accept(5);
        player.setShiftKeyDown(false);
        check(Workshop.trial(player.getMainHandItem()).orElseThrow().design().filter(Identifier.parse("cofire:sg_skip")::equals).isPresent(), "hop proof");
        Tests.seal(player, table.east());
        check(player.getMainHandItem().isEmpty() && pool.get(qi) == 6, "hop sealed");
        helper.runAfterDelay(82, () -> {
            Tests.collect(player, table.east());
            TalismanComponent inscribed = player.getMainHandItem().get(MxtDataComponents.TALISMAN);
            check(inscribed != null && inscribed.talisman().orElseThrow().is(Identifier.parse("cofire:sg_skip")), "hop delivered");
            player.setOnGround(true);
            player.getMainHandItem().getItem().use(world, player, MAIN_HAND);
            check(player.getMainHandItem().isEmpty() && Math.abs(player.getZ() - foot.z - 4) < .001, "crafted hop consumed");
            player.setPos(table.south(2).getCenter());
            System.out.println("SCRIPT_FINISH 3 sg_skip");
            this.inscribe(player, table, 4, "night");
            this.inscribe(player, table, 5, "formula_1_combat");
            this.inscribe(player, table, 6, "ember", "lamp", "sg_air", "sg_call", "sg_shell", "sg_trip");
            this.inscribe(player, table, 7, "formula_3_survey", "silence");
            this.inscribe(player, table, 8, "sg_echo", "sg_pin", "sg_trace");
            this.inscribe(player, table, 9, "mark");
            this.inscribe(player, table, 10, "bank_trace", "seal", "sg_cast", "sg_chime", "sg_ground");
            this.inscribe(player, table, 5, "wake_mark");
            this.inscribe(player, table, 6, "formula_2_combat", "formula_2_survey", "heat_seal", "sg_dry", "sg_rinse", "sg_scent", "sg_skip_wide");
            this.inscribe(player, table, 7, "false_ember", "formula_3_combat");
            this.inscribe(player, table, 8, "formula_4_combat", "formula_4_survey", "sg_echo_wide", "sg_fume", "sg_letter", "sg_lock", "sg_parry", "sg_shade", "sg_sort", "watch_thread");
            this.inscribe(player, table, 9, "formula_5_combat", "formula_5_survey", "last_call");
            this.inscribe(player, table, 10, "formula_6_combat", "formula_6_survey", "sg_cork", "sg_hold", "sg_rub", "sync_slip");
            this.inscribe(player, table, 11, "formula_7_combat", "formula_7_survey", "hold_post", "wind");
            this.inscribe(player, table, 12, "formula_8_combat", "formula_8_survey", "gap_stamp", "safe", "sg_clean", "sg_probe", "sg_pulse");
            this.inscribe(player, table, 13, "formula_9_survey", "safe_exit");
            this.inscribe(player, table, 14, "sg_star", "sg_stop");
            this.inscribe(player, table, 16, "sg_moor");
            this.inscribe(player, table, 18, "sg_vow");
            this.probe(world, table);
            this.arrowFlight(world, table);
            this.combat(world, table.above(30));
            TalismanUse shade = use(player, "sg_shade");
            TalismanType shadeType = shade.definition().value().type();
            InteractionHand off = InteractionHand.OFF_HAND;
            player.setItemInHand(off, ItemStack.EMPTY);
            check(!shadeType.plan(shade).runnable(), "shade requires lamp");
            player.setItemInHand(off, Items.LANTERN.getDefaultInstance());
            player.setItemInHand(MAIN_HAND, this.samples.get("sg_shade").copy());
            int slot = player.getInventory().getFreeSlot();
            TalismanType.Plan shadePlan = shadeType.plan(shade);
            check(shadePlan.runnable() && !player.getOffhandItem().isEmpty(), "shade preview");
            this.cast(player, "sg_shade");
            check(player.getOffhandItem().isEmpty() && player.getInventory().getItem(slot).is(Items.LANTERN), "shade stows lamp");
            this.providers(world, table.above(22));
            this.furnace(world, table.above(35));
            this.watch(world, table.above(40));
        });
        this.signals(helper, table.above(46));
        cadence(helper, table, () -> this.samples.get("sync_slip"));
    }

    private void combat(ServerLevel world, BlockPos floor) {
        FakePlayer player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "CombatScribe"));
        Vec3 foot = floor.above().getBottomCenter();
        player.setPos(foot);
        player.setOnGround(true);
        player.setYRot(0);
        BlockPos wall = floor.south(2).above(2);
        this.survey(player, wall);
        for (int i = 0; i <= 5; i++) world.setBlockAndUpdate(floor.south(i), Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(wall.below(), Blocks.STONE.defaultBlockState());
        this.cast(player, "silence");
        DeferredHolder<MobEffect, MobEffect> quiet = CofireControlEffects.QUIET_STEP;
        check(player.getEffect(quiet).getDuration() == 120 &&
                !player.hasEffect(CofireControlEffects.SILENCE), "quiet without silence");
        Holder.Reference<GameEvent> footstep = GameEvent.STEP;
        for (boolean active : new boolean[]{true, false}) {
            VanillaGameEvent event = new VanillaGameEvent(player.level(), footstep, player.position(),
                    GameEvent.Context.of(player));
            NeoForge.EVENT_BUS.post(event);
            check(event.isCanceled() == active, "quiet step " + active);
            if (active) player.removeEffect(quiet);
        }
        System.out.println("SCRIPT_ENV silence");
        this.consent(player);
        this.wards(player, floor);
        TalismanUse smoke = use(player, "sg_call");
        TalismanType smokeType = smoke.definition().value().type();
        TalismanType.Plan plan = smokeType.plan(smoke);
        check(plan.runnable(), "smoke lit");
        this.cast(player, "sg_call");
        check(!smokeType.plan(smoke).runnable(), "smoke does not stack");

        Zombie target = EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND);
        target.setNoAi(true);
        target.getAttribute(Attributes.ARMOR).setBaseValue(0);
        target.setPos(foot.add(0, 0, 3.5));
        check(world.addFreshEntity(target), "target added");
        target.setOnGround(true);
        TalismanUse ember = use(player, "ember");
        TalismanType spark = ember.definition().value().type();
        check(!spark.plan(ember).runnable(), "wall stops cinder");
        world.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
        world.setBlockAndUpdate(wall.below(), Blocks.AIR.defaultBlockState());
        plan = spark.plan(ember);
        check(plan.runnable() && plan.targets().getFirst() == target, "first visible enemy");
        float health = target.getHealth();
        this.cast(player, "ember");
        check(health - target.getHealth() == (world.isRainingAt(player.blockPosition()) ? 1 : 3), "cinder fire damage");
        TalismanUse pin = use(player, "sg_pin");
        TalismanType slow = pin.definition().value().type();
        plan = slow.plan(pin);
        check(plan.runnable(), "pin grounded target");
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        double freeSpeed = speed.getValue();
        this.cast(player, "sg_pin");
        check(Math.abs(freeSpeed * .60 - speed.getValue()) < .00001, "slow by forty percent");
        target.setOnGround(false);
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(target));
        check(speed.getValue() == freeSpeed, "jump releases pin");
        this.interruptAndShed(player, target);
        TalismanUse wave = use(player, "formula_5_combat");
        TalismanType current = wave.definition().value().type();
        BlockPos wavePool = floor.south(2).above();
        target.setPos(foot.add(0, 0, 2));
        check(!current.plan(wave).runnable(), "dry feet");
        world.setBlockAndUpdate(wavePool, Blocks.WATER.defaultBlockState());
        player.setYRot(180);
        check(!current.plan(wave).runnable(), "behind wave");
        player.setYRot(0);
        plan = current.plan(wave);
        check(plan.runnable() && plan.targets().contains(target), "wave target");
        target.setItemInHand(InteractionHand.OFF_HAND,
                CofireItems.ROPE.get().getDefaultInstance());
        current.apply(wave, plan);
        check(target.position().equals(foot.add(0, 0, 2)) && !current.plan(wave).runnable(), "rope after planning");
        target.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        world.setBlockAndUpdate(wavePool.north().above(), Blocks.STONE.defaultBlockState());
        check(!current.plan(wave).runnable(), "wave blocked by wall");
        world.setBlockAndUpdate(wavePool.north().above(), Blocks.AIR.defaultBlockState());
        world.setBlockAndUpdate(wavePool.south(), Blocks.STONE.defaultBlockState());
        current.apply(wave, current.plan(wave));
        check(target.getZ() > foot.z + 2 && target.getBoundingBox().maxZ <= wavePool.getZ() + 1, "wave stops before stone");
        target.setPos(foot.add(0, 0, 2));
        world.setBlockAndUpdate(wavePool.south(), Blocks.AIR.defaultBlockState());
        this.cast(player, "formula_5_combat");
        check(target.position().distanceToSqr(foot.add(0, 0, 4)) < .00001, "wave distance");
        world.setBlockAndUpdate(wavePool, Blocks.AIR.defaultBlockState());
        TalismanUse mudUse = use(player, "formula_1_combat");
        TalismanType snare = mudUse.definition().value().type();
        target.setPos(foot.add(0, 0, 2));
        target.setOnGround(true);
        check(!snare.plan(mudUse).runnable(), "stone refuses mud snare");
        world.setBlockAndUpdate(floor.south(2), Blocks.MUD.defaultBlockState());
        target.setPos(foot.add(0, -.125, 2));
        target.setOnGround(true);
        plan = snare.plan(mudUse);
        check(plan.runnable(), "mud surface");
        this.cast(player, "formula_1_combat");
        check(Math.abs(freeSpeed * .75 - speed.getValue()) < .00001, "mud snare reduction");
        target.setOnGround(false);
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(target));
        check(speed.getValue() == freeSpeed, "jump releases mud snare");
        world.setBlockAndUpdate(floor.south(2), Blocks.STONE.defaultBlockState());
        target.discard();

        for (int i = 0; i <= 5; i++) world.removeBlock(floor.south(i), false);
    }

    private void inscribe(FakePlayer player, BlockPos table, int cost, String... keys) {
        Registry<ScriptPattern> patterns = player.level().registryAccess().lookupOrThrow(CofireResourceKeys.SCRIPT_PATTERN);
        for (String key : keys) {
            ScriptPattern pattern = Objects.requireNonNull(patterns.getValue(Identifier.parse("cofire:" + key)), key);
            this.inscribeOne(player, table, pattern, cost, key.replaceFirst("_wide$", ""));
        }
    }

    private static void bind(FakePlayer player, ScriptPattern pattern) {
        pattern.binder().ifPresent(item -> {
            ItemStack herb = item.value().getDefaultInstance();
            if (item.unwrapKey().orElseThrow().identifier().getPath().startsWith("herb_"))
                herb.set(MxtDataComponents.HERB_AGE, 8);
            player.setItemInHand(InteractionHand.OFF_HAND, herb);
        });
    }

    private static void smallDesk(FakePlayer player, BlockPos table, ScriptPattern pattern, String design) {
        ItemStack sheet = pattern.substrate().map(item -> item.value().getDefaultInstance())
                .orElseGet(() -> Tests.item("ink_paper").getDefaultInstance());
        if (pattern.pigment().equals("sig_ink")) sheet.set(CofireDataComponents.SMOKE_INK.get(), true);
        player.setItemInHand(MAIN_HAND, sheet);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        bind(player, pattern);
        Consumer<Character> tap = node -> {
            int i = node - '1';
            Vec3 point = Vec3.atLowerCornerOf(table).add(node == '^' ? .5 : (i % 3 + .5) / 3,
                    1, node == '^' ? .04 : (i / 3 + .5) / 3);
            sheet.getItem().onItemUseFirst(sheet, new UseOnContext(player, MAIN_HAND,
                    new BlockHitResult(point, Direction.UP, table, false)));
        };
        for (char node : pattern.strokes().toCharArray()) tap.accept(node);
        check(player.getOffhandItem().isEmpty(), design + " binder consumed");
        pattern.sample().ifPresent(item -> player.setItemInHand(InteractionHand.OFF_HAND, item.value().getDefaultInstance()));
        player.setShiftKeyDown(true);
        tap.accept('5');
        player.setShiftKeyDown(false);
    }

    private void inscribeOne(FakePlayer player, BlockPos table, ScriptPattern pattern, int cost, String design) {
        int grid = ScriptGrid.size(pattern.strokes());
        ServerLevel level = player.level();
        Holder.Reference<RealmStage> rank = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:dongxu")));
        player.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        ResourceHolderAttachment pool = player.getData(SaturnAttachments.RESOURCE_HOLDER);
        Holder<Resource> qi = rank.value().aura().value().resource();
        pool.set(qi, 20);
        player.setShiftKeyDown(false);
        BlockPos rackPos = table.east(grid == 3 ? 1 : 2);
        if (grid == 3) smallDesk(player, table, pattern, design);
        else wideDesk(player, table, pattern, grid, design);
        ItemStack sheet = player.getMainHandItem();
        check(Workshop.trial(sheet).flatMap(FlowTrial::design).filter(Identifier.parse("cofire:" + design)::equals).isPresent(),
                design + " desk proof " + Workshop.inspect(sheet).strokes());
        Tests.seal(player, rackPos);
        check(player.getMainHandItem().isEmpty() && pool.get(qi) == 20 - cost, design + " desk seal");
        DryingRack.Rack rack = (DryingRack.Rack) level.getBlockEntity(rackPos);
        check(rack.remaining().equals(List.of(pattern.dryTicks())), design + " drying duration");
        Tests.dryNow(player, rackPos, pattern.dryTicks());
        Holder<Talisman> result = TalismanService.inscribed(player.getMainHandItem());
        check(result != null && result.equals(pattern.inscription()), design + " finished inscription");
        System.out.println("SCRIPT_FINISH " + grid + " " + design);
        this.samples.put(design, player.getMainHandItem().copy());
        switch (design) {
            case "sg_dry", "sg_sort", "sg_clean", "sg_rinse", "sg_rub", "sg_cork", "sg_scent",
                 "sg_echo", "formula_3_survey", "sg_air", "formula_9_survey", "sg_shell", "sg_ground", "sg_trip",
                 "lamp",
                 "night", "seal", "bank_trace", "mark", "sg_lock", "sg_fume", "sg_trace" ->
                    fieldUse(level, table.above(24), grid, design, player.getMainHandItem());
        }
        player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        if (grid != 3) level.removeBlock(rackPos, false);
    }

    private static void wideDesk(FakePlayer player, BlockPos table, ScriptPattern pattern, int grid, String design) {
        ServerLevel level = player.level();
        String route = ScriptGrid.display(pattern.strokes()).substring(2);
        DeferredBlock<ScriptDesk> center = grid == 6 ? CofireBlocks.LINGWEN_DESK : CofireBlocks.TIANYAN_DESK;
        level.removeBlock(table, false);
        level.setBlockAndUpdate(table, center.get().defaultBlockState());
        for (BlockPos pos : BlockPos.betweenClosed(table.north().west(), table.south().east()))
            if (!pos.equals(table))
                level.setBlockAndUpdate(pos.immutable(), CofireBlocks.DESK_WING.get().defaultBlockState());
        level.setBlockAndUpdate(table.west(2), CofireBlocks.INKSTONE.get().defaultBlockState());
        level.setBlockAndUpdate(table.east(2), CofireBlocks.DRYING_RACK.get().defaultBlockState());
        Consumer<Vec3> tap = point -> player.gameMode.useItemOn(player, level, player.getMainHandItem(),
                MAIN_HAND, new BlockHitResult(point, Direction.UP, BlockPos.containing(point.x, table.getY(), point.z), false));
        Vec3 middle = table.getCenter().add(0, .5, 0);
        level.removeBlock(table.north(), false);
        check(!ScriptDesk.formed(level, table), "missing wing");
        level.setBlockAndUpdate(table.north(), CofireBlocks.DESK_WING.get().defaultBlockState());
        level.setBlockAndUpdate(table.north(2), center.get().defaultBlockState());
        check(!ScriptDesk.formed(level, table), "shared wing");
        level.removeBlock(table.north(2), false);
        ScriptDesk.Desk desk = (ScriptDesk.Desk) level.getBlockEntity(table);
        player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        for (int size = grid - 3; size >= 3; size -= 3) {
            tap.accept(middle);
            check(desk.grid() == size, "lower precision");
        }
        tap.accept(middle);
        check(desk.grid() == grid, "restore precision");
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        for (String key : new String[]{pattern.substrate().isPresent() ? "ink_silk" : "ink_paper", "brush"}) {
            player.setItemInHand(MAIN_HAND, Tests.item(key).getDefaultInstance());
            if (!key.equals("brush") && pattern.pigment().equals("sig_ink")) player.getMainHandItem().set(
                    CofireDataComponents.SMOKE_INK.get(), true);
            if (key.equals("ink_paper") && design.equals("formula_7_combat")) {
                ItemStack crystal = Tests.item("ore_void").getDefaultInstance();
                crystal.set(CofireDataComponents.BEVEL.get(), 3);
                player.setItemInHand(InteractionHand.OFF_HAND, crystal);
                player.setShiftKeyDown(true);
                ItemStack paper = player.getMainHandItem();
                BlockPos pressTable = table.above(3);
                Tests.room(level, pressTable, Direction.EAST);
                BlockHitResult press = new BlockHitResult(pressTable.getCenter().add(-.35, .5, 0), Direction.UP, pressTable, false);
                paper.getItem().onItemUseFirst(paper, new UseOnContext(player, MAIN_HAND, press));
                player.setShiftKeyDown(false);
                check(crystal.isEmpty() && Workshop.pressedEdge(paper).isPresent(), "pressed void crystal");
            }
            tap.accept(middle);
            check(player.getMainHandItem().isEmpty(), grid + " desk accepts " + key);
        }
        bind(player, pattern);
        Vec3 nw = Vec3.atLowerCornerOf(table.north().west().above());
        for (String cell : route.split(" ")) {
            if (cell.equals("/")) {
                player.setShiftKeyDown(true);
                tap.accept(nw.add(.5, 0, .5));
                player.setShiftKeyDown(false);
            } else
                tap.accept(nw.add((cell.charAt(0) - '1' + .5) * 3 / grid, 0, (cell.charAt(1) - '1' + .5) * 3 / grid));
        }
        if (pattern.binder().isPresent()) check(player.getOffhandItem().isEmpty(), design + " binder consumed");
        pattern.sample().ifPresent(item -> player.setItemInHand(InteractionHand.OFF_HAND, item.value().getDefaultInstance()));
        player.setShiftKeyDown(true);
        tap.accept(middle);
        player.setShiftKeyDown(false);
        BlockPos edge = table.south();
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(edge.getCenter().add(0, 0, .5), Direction.SOUTH, edge, false));
    }

    private void signals(GameTestHelper helper, BlockPos site) {
        ServerLevel level = helper.getLevel();
        PlayerList players = level.getServer().getPlayerList();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "SignReader"), false);
        ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        List<ClientboundLevelParticlesPacket> particles = new ArrayList<>();
        List<ClientboundSystemChatPacket> messages = new ArrayList<>();
        List<ClientboundSoundPacket> sounds = new ArrayList<>();
        Connection link = new Connection(PacketFlow.SERVERBOUND) {
            // EmbeddedChannel is in-process but vanilla only recognizes Netty LocalChannel.
            @Override
            public boolean isMemoryConnection() {
                return true;
            }

            @Override
            public void send(@NonNull Packet<?> packet, ChannelFutureListener listener, boolean flush) {
                if (packet instanceof ClientboundLevelParticlesPacket effect) particles.add(effect);
                if (packet instanceof ClientboundSystemChatPacket text) messages.add(text);
                if (packet instanceof ClientboundSoundPacket sound) sounds.add(sound);
            }
        };
        EmbeddedChannel channel = new EmbeddedChannel(link);
        NetworkRegistry.configureMockConnection(link);
        BlockPos pool = site.east(2).below(), fence = site.west(2), kiln = site.north(3).below();
        BlockPos obstruction = site.south(4);
        Runnable close = () -> {
            if (players.getPlayer(p.getUUID()) == p) players.remove(p);
            channel.finishAndReleaseAll();
            for (BlockPos at : List.of(pool, pool.below(), pool.north(), pool.south(), pool.east(), pool.west(), fence, kiln, kiln.above(), site.below(), obstruction))
                level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        };
        helper.runAfterDelay(86, () -> {
            try {
                level.setBlockAndUpdate(site.below(), Blocks.STONE.defaultBlockState());
                for (BlockPos edge : List.of(pool.below(), pool.north(), pool.south(), pool.east(), pool.west()))
                    level.setBlockAndUpdate(edge, Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pool, Blocks.WATER.defaultBlockState());
                level.setBlockAndUpdate(fence, Blocks.OAK_FENCE.defaultBlockState());
                level.setBlockAndUpdate(kiln, Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
                p.setPos(site.getBottomCenter());
                players.placeNewPlayer(link, p, cookie);
                p.connection.markClientLoaded();
                p.setGameMode(GameType.SURVIVAL);
                p.setOnGround(true);
                p.setYRot(0);
                p.setXRot(0);
                this.cast(p, "lamp");
                this.cast(p, "last_call");
                this.cast(p, "wind");
                this.cast(p, "safe_exit");
                this.cast(p, "formula_6_combat");
                p.setYRot(90);
                p.setXRot(18);
                this.cast(p, "formula_7_survey");
                p.setYRot(-90);
                p.setXRot(39);
                this.cast(p, "wake_mark");
                p.setYRot(180);
                p.setXRot(29);
                this.cast(p, "false_ember");
                p.setYRot(0);
                p.setXRot(0);
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FILLED_MAP));
                this.cast(p, "sg_star");
                particles.clear();
                messages.clear();
                sounds.clear();
            } catch (Throwable error) {
                close.run();
                throw error;
            }
        });
        helper.runAfterDelay(99, () -> {
            try {
                check(particles.stream().anyMatch(x -> x.getParticle() == ParticleTypes.FLAME && x.getCount() == 3
                        && BlockPos.containing(x.getX(), x.getY(), x.getZ()).equals(kiln.above())), "false flame position");
                check(particles.stream().anyMatch(x -> x.getParticle() == ParticleTypes.SPLASH && x.getCount() == 4
                        && x.getX() == pool.getX() + .5), "wake at source");
                check(particles.stream().anyMatch(x -> x.getParticle() == ParticleTypes.END_ROD && x.getCount() == 3
                        && x.getY() == site.getY() + 1), "last lamp pulse");
                Set<Double> rods = particles.stream().filter(x -> x.getX() == site.getCenter().x
                                && (x.getY() == site.getY() + 1 || Math.abs(x.getY() - site.getY() - .1) < .001)
                                && x.getParticle() == ParticleTypes.END_ROD && x.getCount() == 1)
                        .map(x -> x.getZ() - site.getCenter().z).collect(Collectors.toSet());
                check(rods.equals(Set.of(-.5, -1., -1.5, -2., -2.5, 1., 2., 3.)), "north map and blocked path " + rods);
                check(messages.stream().anyMatch(m -> m.overlay() && m.content().equals(
                        Component.translatable("cofire.rite.offset", -2, 0, 0))), "fence offset " + messages);
                check(messages.stream().anyMatch(m -> m.overlay() && Direction.Plane.HORIZONTAL.stream()
                        .anyMatch(d -> Tests.hasTranslation(m.content(), "cofire.wind." + d.getName()))), "wind direction");
                // Sound packet getters divide via float, losing half blocks at distant GameTest sites.
                check(sounds.stream().anyMatch(x -> x.getSound().value() == SoundEvents.GRASS_STEP
                        && x.getX() == (float) (site.getX() - 2.5) && x.getZ() == (float) (site.getZ() + .5)), "footsteps on right");
                p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                level.setBlockAndUpdate(pool, Blocks.AIR.defaultBlockState());
                check(level.getFluidState(pool).isEmpty(), "wake source drained");
                level.removeBlock(fence, false);
                level.setBlockAndUpdate(kiln.above(), Blocks.STONE.defaultBlockState());
                particles.clear();
                messages.clear();
            } catch (Throwable error) {
                close.run();
                throw error;
            }
        });
        helper.runAfterDelay(112, () -> {
            try {
                check(particles.stream().noneMatch(x ->
                        x.getParticle() == ParticleTypes.FLAME && x.getCount() == 3
                                && BlockPos.containing(x.getX(), x.getY(), x.getZ()).equals(kiln.above())
                ), "false ember blocked");
                check(particles.stream().noneMatch(x -> x.getParticle() == ParticleTypes.SPLASH && x.getCount() == 4
                        && x.getX() == pool.getX() + .5 && x.getZ() == pool.getZ() + .5
                ), "wake stopped");
                check(particles.stream().noneMatch(x -> x.getParticle() == ParticleTypes.END_ROD && x.getCount() == 1
                                && x.getY() == site.getY() + 1 && x.getZ() < site.getCenter().z),
                        "invalid marks stopped");
                check(messages.stream().noneMatch(m -> Tests.hasTranslation(m.content(), "cofire.rite.offset")), "fence removed");
                check(particles.stream().anyMatch(x -> x.getParticle() == ParticleTypes.END_ROD && x.getZ() > site.getCenter().z),
                        "route still running");
                System.out.println("SCRIPT_SIGNALS particles sound messages invalidation");
            } finally {
                close.run();
            }
        });
    }

    private void furnace(ServerLevel level, BlockPos base) {
        class Owner extends FakePlayer {
            Component notice;

            Owner(ServerLevel world) {
                super(world, new GameProfile(UUID.randomUUID(), "FurnaceOwner"));
            }

            @Override
            public void sendSystemMessage(@NonNull Component text) {
                this.notice = text;
            }

            void click(BlockPos at, String item) {
                this.setItemInHand(MAIN_HAND, AlchemyExpansionTests.ingredient(item));
                this.gameMode.useItemOn(this, this.level(), this.getMainHandItem(), MAIN_HAND,
                        new BlockHitResult(at.above().getBottomCenter(), Direction.UP, at, false));
            }
        }
        Owner owner = new Owner(level);
        owner.setPos(base.north(2).getCenter());
        owner.setOnGround(true);
        owner.setYRot(0);
        Holder.Reference<RealmStage> rank = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:zhuji")));
        owner.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        owner.getData(SaturnAttachments.RESOURCE_HOLDER).set(rank.value().aura().value().resource(), 20);
        try {
            level.setBlockAndUpdate(base.below(), Blocks.CAMPFIRE.defaultBlockState());
            owner.click(base.below(), "lotus_furnace");
            owner.setXRot((float) Math.toDegrees(Math.atan2(owner.getEyeY() - base.getCenter().y, 2)));
            TalismanUse scan = use(owner, "heat_seal");
            check(!scan.definition().value().type().plan(scan).runnable(), "empty furnace");
            owner.click(base, "ginger");
            LotusFurnace.Batch batch = (LotusFurnace.Batch) level.getBlockEntity(base);
            check(batch.stage() > 0, "loaded furnace");
            FakePlayer other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OtherBrewer"));
            other.setPos(owner.position());
            other.setXRot(owner.getXRot());
            other.setYRot(0);
            for (String id : List.of("heat_seal", "sg_hold")) {
                TalismanUse denied = use(other, id);
                check(!denied.definition().value().type().plan(denied).runnable(), "owner only " + id);
            }
            CompoundTag before = batch.saveWithFullMetadata(level.registryAccess());
            this.cast(owner, "heat_seal");
            check(Tests.hasTranslation(owner.notice, "cofire.art.heat")
                    && before.equals(batch.saveWithFullMetadata(level.registryAccess())), "read-only heat scan");
            TalismanUse hold = use(owner, "sg_hold");
            BlockState fire = level.getBlockState(base.below());
            level.setBlockAndUpdate(base.below(), Blocks.AIR.defaultBlockState());
            check(!hold.definition().value().type().plan(hold).runnable(), "no hold without fire");
            level.setBlockAndUpdate(base.below(), fire);
            this.cast(owner, "sg_hold");
            check(Tests.hasTranslation(owner.notice, "cofire.art.fixed_heat")
                    && !hold.definition().value().type().plan(hold).runnable(), "fixed heat notice and no stacking");
            CompoundTag tag = batch.saveWithFullMetadata(level.registryAccess()).getCompoundOrEmpty("vessel");
            ItemStack pot = ItemStack.CODEC.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), tag).getOrThrow();
            long now = level.getGameTime();
            double heat = PotItem.limitedHeat(pot, now, 1);
            check(heat > 1 && PotItem.limitedHeat(pot, now + 99, heat + 100) == heat
                    && PotItem.limitedHeat(pot, now + 99, 1) == heat && PotItem.limitedHeat(pot, now, 0) == 0
                    && PotItem.limitedHeat(pot, now + 100, 1) == 1, "fixed while lit for 100 ticks");
        } finally {
            level.removeBlock(base, false);
            level.removeBlock(base.below(), false);
        }
    }

    private void watch(ServerLevel level, BlockPos site) {
        class Ally extends FakePlayer {
            int notices;

            Ally(ServerLevel world) {
                super(world, new GameProfile(UUID.randomUUID(), "Watcher"));
            }

            @Override
            public void sendSystemMessage(@NonNull Component text, boolean overlay) {
                if (overlay && Tests.hasTranslation(text, "cofire.rite.push")) this.notices++;
            }
        }
        Ally ally = new Ally(level);
        FakePlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Watched"));
        p.setPos(site.getCenter());
        ally.setPos(site.east(2).getCenter());
        ServerScoreboard board = level.getScoreboard();
        PlayerTeam team = board.addPlayerTeam("watch" + UUID.randomUUID().toString().substring(0, 6));
        try {
            level.addNewPlayer(ally);
            board.addPlayerToTeam(ally.getScoreboardName(), team);
            board.addPlayerToTeam(p.getScoreboardName(), team);
            this.cast(p, "watch_thread");
            p.knockback(.5, 1, 0);
            check(ally.notices == 1, "ally warned");
            p.knockback(.5, 1, 0);
            check(ally.notices == 1, "warning spent");
        } finally {
            board.removePlayerTeam(team);
            level.removePlayerImmediately(ally, Entity.RemovalReason.DISCARDED);
        }
    }

    private static final class Visitor extends FakePlayer {
        String accepted;
        int actions;

        Visitor(ServerLevel world) {
            super(world, new GameProfile(UUID.randomUUID(), "Visitor"));
        }
    }

    static void resolve(FieldRite.Resolve event) {
        if (event.player instanceof Visitor visitor && event.rite.equals(visitor.accepted))
            event.accept(() -> visitor.actions++);
    }

    private void providers(ServerLevel world, BlockPos at) {
        for (String id : List.of("sg_letter", "sg_moor", "sg_vow", "formula_6_survey", "formula_8_survey", "gap_stamp", "hold_post")) {
            Visitor p = new Visitor(world);
            p.setPos(at.getCenter());
            ItemStack paper = this.samples.get(id).copy();
            p.setItemInHand(MAIN_HAND, paper);
            paper.getItem().use(world, p, MAIN_HAND);
            check(p.getMainHandItem() == paper && paper.getCount() == 1 && p.actions == 0, id + " no provider");
            p.accepted = id;
            TalismanUse preview = use(p, id);
            check(preview.definition().value().type().plan(preview).runnable() && p.actions == 0, id + " preview");
            this.cast(p, id);
            check(p.actions == 1, id + " committed once");
            System.out.println("SCRIPT_PROVIDER " + id);
        }
    }

    static void fieldUse(ServerLevel level, BlockPos floor, int grid, String id, ItemStack paper) {
        class User extends FakePlayer {
            Component message;
            boolean submerged;

            @Override
            public boolean isEyeInFluid(@NonNull TagKey<Fluid> tag) {
                return this.submerged && tag == FluidTags.WATER;
            }

            User(ServerLevel world) {
                super(world, new GameProfile(UUID.randomUUID(), "FieldUser"));
            }

            @Override
            public void sendSystemMessage(@NonNull Component text, boolean overlay) {
                if (!overlay) this.message = text;
            }

            void cast(boolean success) {
                paper.getItem().use(this.level(), this, MAIN_HAND);
                check(success ? this.getMainHandItem().isEmpty() : this.getMainHandItem() == paper && paper.getCount() == 1,
                        id + " expected consumption=" + success + " " + this.message);
                if (!success)
                    for (int i = 0; i < 200 && this.getCooldowns().isOnCooldown(paper); i++) this.getCooldowns().tick();
            }
        }
        User p = new User(level);
        p.setPos(floor.above().getBottomCenter());
        p.setOnGround(true);
        p.setXRot(90);
        p.setItemInHand(MAIN_HAND, paper);
        InteractionHand off = InteractionHand.OFF_HAND;
        switch (id) {
            case "sg_lock" -> {
                BlockPos base = floor.south(2);
                BlockPos door = base.above();
                p.setXRot(0);
                p.setYRot(0);
                try {
                    level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
                    p.setItemInHand(MAIN_HAND, new ItemStack(Items.OAK_DOOR));
                    p.gameMode.useItemOn(p, level, p.getMainHandItem(), MAIN_HAND,
                            new BlockHitResult(base.above().getBottomCenter(), Direction.UP, base, false));
                    check(level.getBlockState(door).is(Blocks.OAK_DOOR), "placed wooden door");
                    p.setItemInHand(MAIN_HAND, paper);
                    FakePlayer stranger = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Stranger"));
                    stranger.setPos(p.position());
                    stranger.setYRot(0);
                    stranger.setXRot(0);
                    TalismanUse denied = use(stranger, id);
                    check(!denied.definition().value().type().plan(denied).runnable(), "door owner only");
                    p.cast(true);
                    for (BlockPos half : List.of(door, door.above())) {
                        PlayerInteractEvent.RightClickBlock click = new PlayerInteractEvent.RightClickBlock(stranger, MAIN_HAND, half,
                                new BlockHitResult(half.getCenter(), Direction.NORTH, half, false));
                        check(NeoForge.EVENT_BUS.post(click).isCanceled(), "both halves locked");
                    }
                    check(level.destroyBlock(door, false, p), "door can still break");
                } finally {
                    level.removeBlock(door.above(), false);
                    level.removeBlock(door, false);
                    level.removeBlock(base, false);
                }
            }
            case "sg_fume" -> {
                p.setYRot(0);
                p.setXRot(0);
                AreaEffectCloud cloud = Objects.requireNonNull(EntityType.AREA_EFFECT_CLOUD.create(level, EntitySpawnReason.COMMAND));
                Cow target = Objects.requireNonNull(EntityType.COW.create(level, EntitySpawnReason.COMMAND));
                BlockPos barrier = floor.above().south();
                try {
                    target.setPos(floor.above().south(3).getBottomCenter());
                    cloud.setPos(target.position());
                    check(level.addFreshEntity(target) && level.addFreshEntity(cloud), "poison cloud target");
                    p.cast(true);
                    check(!target.addEffect(new MobEffectInstance(MobEffects.POISON, 80)) && !target.hasEffect(MobEffects.POISON), "cloud suppressed");
                    check(target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1)), "strong poison passes");
                    target.removeEffect(MobEffects.POISON);
                    check(target.addEffect(new MobEffectInstance(MobEffects.POISON, -1)), "permanent poison passes");
                    target.removeEffect(MobEffects.POISON);
                    level.setBlockAndUpdate(barrier, Blocks.STONE.defaultBlockState());
                    check(target.addEffect(new MobEffectInstance(MobEffects.POISON, 80)) && cloud.isAlive(), "wall stops protection");
                    target.removeEffect(MobEffects.POISON);
                    level.removeBlock(barrier, false);
                    cloud.discard();
                    check(target.addEffect(new MobEffectInstance(MobEffects.POISON, 80)), "no cloud no protection");
                } finally {
                    level.removeBlock(barrier, false);
                    target.discard();
                    cloud.discard();
                }
            }
            case "sg_trace" -> {
                p.cast(false);
                BlockPos mud = floor.south(2);
                Cow cow = Objects.requireNonNull(EntityType.COW.create(level, EntitySpawnReason.COMMAND));
                try {
                    level.setBlockAndUpdate(mud, Blocks.MUD.defaultBlockState());
                    cow.setPos(mud.above().getBottomCenter().add(0, -.125, 0));
                    cow.setOnGround(true);
                    NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(cow));
                    cow.setPos(cow.position().add(0, 0, .25));
                    cow.setOnGround(true);
                    NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(cow));
                    cow.discard();
                    p.cast(true);
                } finally {
                    cow.discard();
                    level.removeBlock(mud, false);
                }
            }
            case "feather" -> {
                p.cast(true);
                check(p.getEffect(CofireControlEffects.FEATHER).getDuration() == 120 && !p.hasEffect(MobEffects.SLOW_FALLING), "feather duration");
            }
            case "preserve" -> {
                BlockState old = level.getBlockState(floor);
                try {
                    level.setBlockAndUpdate(floor, Blocks.CHEST.defaultBlockState());
                    ChestBlockEntity box = (ChestBlockEntity) level.getBlockEntity(floor);
                    DataComponentType<Long> expiry = CofireDataComponents.EXPIRY.get();
                    DataComponentType<Boolean> preserved = CofireDataComponents.PRESERVED.get();
                    long now = level.getGameTime();
                    ItemStack stale = CofireItems.SPRIG.get().getDefaultInstance();
                    stale.set(expiry, now);
                    box.setItem(0, stale);
                    p.cast(false);
                    ItemStack fresh = CofireItems.SPRIG.get().getDefaultInstance();
                    fresh.set(expiry, now + 100);
                    box.setItem(1, fresh);
                    p.cast(true);
                    check(!stale.has(preserved) && stale.get(expiry) == now && fresh.get(expiry) == now + 24100
                            && fresh.getOrDefault(preserved, false), "only fresh sprigs extended");
                    TalismanUse repeat = use(p, id);
                    check(!repeat.definition().value().type().plan(repeat).runnable(), "no second preservation");
                    box.clearContent();
                } finally {
                    level.setBlockAndUpdate(floor, old);
                }
            }
            case "night" -> {
                p.cast(true);
                check(p.getEffect(MobEffects.NIGHT_VISION).getDuration() == 1200, "night duration");
            }
            case "seal", "bank_trace", "mark" -> {
                boolean chest = id.equals("seal");
                BlockPos water = floor.east();
                BlockState old = level.getBlockState(floor);
                BlockState adjacent = level.getBlockState(water);
                try {
                    level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
                    p.cast(false);
                    if (chest) level.setBlockAndUpdate(floor, Blocks.CHEST.defaultBlockState());
                    else level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
                    p.cast(true);
                    if (id.equals("bank_trace")) {
                        BankTrace.Mark bank = p.getData(CofireAttachments.BANK_TRACE.get()).orElseThrow();
                        check(bank.foot().equals(floor) && bank.water().equals(water)
                                && bank.until() == level.getGameTime() + 1200 && !bank.boarded(), "departure bank");
                    } else
                        check(Component.translatable(chest ? "talisman.cofire.seal.set" : "talisman.cofire.shore.set")
                                .equals(p.message), "mark " + p.message);
                    if (chest) {
                        TalismanUse repeat = use(p, id);
                        check(!repeat.definition().value().type().plan(repeat).runnable(), "sealed chest refuses duplicate");
                    }
                } finally {
                    level.setBlockAndUpdate(floor, old);
                    level.setBlockAndUpdate(water, adjacent);
                }
            }
            case "sg_trip", "lamp" -> {
                boolean trap = id.equals("sg_trip");
                BlockState previous = level.getBlockState(floor);
                try {
                    if (trap) {
                        p.cast(false);
                        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
                    }
                    p.cast(true);
                    check(Component.translatable(trap ? "talisman.cofire.trip.set" : "talisman.cofire.lamp.set")
                            .equals(p.message), id + " set " + p.message);
                    TalismanUse again = use(p, id);
                    check(!again.definition().value().type().plan(again).runnable(), id + " duplicate");
                } finally {
                    if (trap) level.setBlockAndUpdate(floor, previous);
                }
            }
            case "sg_echo", "formula_3_survey" -> {
                boolean kiln = id.equals("formula_3_survey");
                boolean solid = !kiln && grid == 9;
                List<BlockState> previous = IntStream.rangeClosed(0, 4)
                        .mapToObj(n -> level.getBlockState(floor.below(n))).toList();
                try {
                    p.cast(false);
                    level.setBlockAndUpdate(floor, (kiln ? Blocks.BRICKS : Blocks.STONE).defaultBlockState());
                    for (int n = 1; n <= 4; n++)
                        level.setBlockAndUpdate(floor.below(n), (solid || n < 2 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
                    p.cast(true);
                    String key = kiln ? "kiln.open" : solid ? "echo.solid" : "echo.open";
                    check(Component.translatable("talisman.cofire." + key, kiln ? 2 : 4).equals(p.message), key + " " + p.message);
                    System.out.println("SCRIPT_REPORT " + key);
                } finally {
                    for (int n = 0; n <= 4; n++) level.setBlockAndUpdate(floor.below(n), previous.get(n));
                }
            }
            case "sg_air" -> {
                p.cast(false);
                p.submerged = true;
                p.setXRot(0);
                p.setYRot(0);
                BlockPos water = floor.above(2).south(3);
                BlockState previous = level.getBlockState(water);
                try {
                    level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
                    p.cast(true);
                    Component direction = Component.empty().append(Component.translatable("talisman.cofire.direction.south"))
                            .append(Component.translatable("talisman.cofire.direction.up"));
                    check(Component.translatable("talisman.cofire.pocket.found", direction).equals(p.message), "air " + p.message);
                } finally {
                    level.setBlockAndUpdate(water, previous);
                }
            }
            case "formula_9_survey" -> {
                p.cast(true);
                check(Component.translatable("cofire.rite.flags", 0L).equals(p.message), "empty flags " + p.message);
            }
            case "sg_shell", "sg_ground" -> {
                boolean grounded = id.equals("sg_ground");
                if (grounded) {
                    p.setOnGround(false);
                    p.cast(false);
                    p.setOnGround(true);
                }
                p.cast(true);
                int ticks = grounded ? 200 : 100;
                Ward.Pending pending = p.getData(CofireAttachments.WARD.get()).orElseThrow();
                check(pending.until() == level.getGameTime() + ticks && pending.ward().grounding() == grounded
                        && Component.translatable(grounded ? "cofire.ward.ground.start" : "cofire.ward.shell.start", ticks)
                        .equals(p.message), "ward " + p.message);
            }
            case "sg_clean" -> {
                ItemStack copper = new ItemStack(Items.OXIDIZED_COPPER, 2);
                Component name = Component.literal("test copper");
                copper.set(DataComponents.CUSTOM_NAME, name);
                p.setItemInHand(off, copper);
                p.cast(false);
                check(copper.getCount() == 2, "stack preserved");
                copper.shrink(1);
                p.cast(true);
                check(p.getOffhandItem().is(Items.WEATHERED_COPPER)
                        && name.equals(p.getOffhandItem().get(DataComponents.CUSTOM_NAME)), "one stage cleaned");
            }
            case "sg_cork" -> {
                p.setItemInHand(off, PotionContents.createItemStack(Items.POTION, Potions.WATER));
                p.cast(false);
                ItemStack poison = PotionContents.createItemStack(Items.POTION, Potions.POISON);
                PotionContents contents = poison.get(DataComponents.POTION_CONTENTS);
                p.setItemInHand(off, poison);
                p.cast(true);
                check(FieldWork.sealed(poison), "sealed");
                check(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(p, off)).isCanceled()
                        && !FieldWork.sealed(poison), "first click opens");
                check(!NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(p, off)).isCanceled()
                        && Objects.equals(contents, poison.get(DataComponents.POTION_CONTENTS)), "second click usable");
            }
            case "sg_sort", "sg_dry" -> {
                p.cast(false);
                boolean dry = id.equals("sg_dry");
                long end = level.getGameTime() + 100;
                InkState wet = new InkState(2, 1, 0, 2, end, List.of(1, 2), end);
                InkState dried = new InkState(2, 1, 0, 2, 0, wet.moisture(), end);
                Forge cracked = new Forge(20, 6, 6, 0, 1, 24, 0, 0, false, false);
                for (int i = 1; i <= 5; i++) {
                    ItemStack stack = dry ? Tests.item("ink_paper").getDefaultInstance() : new ItemStack(Items.IRON_INGOT);
                    if (dry) stack.set(CofireDataComponents.INK_STATE.get(), wet);
                    else stack.set(CofireDataComponents.STATE.get(), cracked);
                    p.getInventory().setItem(i, stack);
                }
                p.cast(true);
                if (!dry)
                    check(Component.translatable("cofire.rite.crack", "[2, 3, 4, 5]").equals(p.message), "crack slots " + p.message);
                for (int i = 1; i <= 5; i++) {
                    ItemStack stack = p.getInventory().getItem(i);
                    check(dry ? (i <= 4 ? dried : wet).equals(stack.get(CofireDataComponents.INK_STATE.get()))
                            : cracked.equals(stack.get(CofireDataComponents.STATE.get())), id + " slot " + i);
                }
            }
            case "sg_rinse", "sg_rub" -> {
                boolean rinse = id.equals("sg_rinse");
                BlockState old = level.getBlockState(floor);
                BlockState bed = level.getBlockState(floor.below());
                try {
                    p.setItemInHand(off, new ItemStack(rinse ? Items.BUCKET : Items.PAPER));
                    level.setBlockAndUpdate(floor.below(), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(floor, (rinse ? Blocks.WATER : Blocks.STONE).defaultBlockState());
                    p.cast(false);
                    if (rinse) level.setBlockAndUpdate(floor.below(), Blocks.MUD.defaultBlockState());
                    else level.setBlockAndUpdate(floor, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                    p.cast(true);
                    if (rinse)
                        check(p.getOffhandItem().is(Items.WATER_BUCKET) && level.getFluidState(floor).isSource(), "water sample");
                    else check(Component.translatable("cofire.rite.rubbing", Blocks.CHISELED_STONE_BRICKS.getName())
                            .equals(p.getOffhandItem().get(DataComponents.ITEM_NAME)), "rubbing");
                } finally {
                    level.setBlockAndUpdate(floor, old);
                    level.setBlockAndUpdate(floor.below(), bed);
                }
            }
            case "sg_scent" -> {
                // The GameTest world can be peaceful. Supply a hostile tracker without changing global difficulty.
                var wolf = new Wolf(EntityType.WOLF, level) {
                    @Override
                    protected LivingEntity asValidTarget(LivingEntity target) {
                        return target == p ? p : null;
                    }
                };
                wolf.setPos(floor.above().east(3).getBottomCenter());
                BlockPos wall = floor.above(2).east(2);
                try {
                    level.setBlockAndUpdate(floor, Blocks.WATER.defaultBlockState());
                    check(level.addFreshEntity(wolf), "spawn tracker");
                    wolf.setTarget(p);
                    check(wolf.getTarget() == p && wolf.hasLineOfSight(p), "tracker acquired target=" + wolf.getTarget() + " sight=" + wolf.hasLineOfSight(p));
                    p.cast(false);
                    check(wolf.getTarget() == p, "visible tracker");
                    level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
                    p.cast(true);
                    check(wolf.getTarget() == null, "lost scent");
                } finally {
                    wolf.discard();
                    level.removeBlock(wall, false);
                    level.setBlockAndUpdate(floor, Blocks.AIR.defaultBlockState());
                }
            }
        }
        System.out.println("SCRIPT_EFFECT " + id);
    }

    private static void cadence(GameTestHelper helper, BlockPos start, Supplier<ItemStack> slip) {
        class Walker extends FakePlayer {
            Component result;

            Walker(ServerLevel world) {
                super(world, new GameProfile(UUID.randomUUID(), "Walker"));
                this.setOnGround(true);

            }

            @Override
            public void sendSystemMessage(@NonNull Component text, boolean overlay) {
                if (!overlay) this.result = text;
            }
        }
        for (String mode : List.of("steady", "late", "shoes", "pause40", "pause41", "jump", "short")) {
            Walker walker = new Walker(helper.getLevel());
            int last = mode.equals("short") ? 5 : 6;
            int delay = switch (mode) {
                case "pause40" -> 40;
                case "pause41" -> 41;
                default -> 0;
            };
            for (int i = 0; i <= last; i++) {
                int step = i;
                int tick = 85 + 4 * i + (mode.equals("late") && i >= 4 ? 3 : 0);
                helper.runAfterDelay(tick, () -> {
                    walker.setPos(start.east(step + (mode.equals("jump") && step >= 4 ? 3 : 0)).getBottomCenter());
                    NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(walker));
                });
            }
            helper.runAfterDelay(85 + 4 * last + (mode.equals("late") ? 3 : 0) + (delay == 0 ? 1 : delay), () -> {
                walker.setItemInHand(MAIN_HAND, slip.get().copy());
                if (mode.equals("shoes")) walker.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
                ItemStack paper = walker.getMainHandItem();
                paper.getItem().use(walker.level(), walker, MAIN_HAND);
                Component expected = switch (mode) {
                    case "steady", "pause40" -> Component.translatable("cofire.rite.steady");
                    case "late" -> Component.translatable("cofire.rite.beat", 4);
                    default -> null;
                };
                check(Objects.equals(walker.result, expected == null ? Component.translatable("cofire.rite.unavailable") : expected) && (expected == null
                        ? walker.getMainHandItem().getCount() == 1 && TalismanService.inscribed(paper) != null
                        : walker.getMainHandItem().isEmpty()), "cadence " + mode + " " + walker.result);
                System.out.println("SCRIPT_CADENCE " + mode);
                if (mode.equals("steady")) System.out.println("SCRIPT_EFFECT sync_slip");
            });
        }
    }
}

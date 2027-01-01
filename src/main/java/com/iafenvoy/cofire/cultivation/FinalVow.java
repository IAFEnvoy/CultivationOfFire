package com.iafenvoy.cofire.cultivation;

import com.iafenvoy.cofire.crafting.CraftJournal;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Locale;
import java.util.Optional;

public final class FinalVow {
    public enum Path {STAY, TEACH, ASCEND}

    public record Vow(Path path, Optional<GlobalPos> anchor) {
        public static final Codec<Vow> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(Path::valueOf, Path::name).fieldOf("path").forGetter(Vow::path),
                GlobalPos.CODEC.optionalFieldOf("anchor").forGetter(Vow::anchor)
        ).apply(i, Vow::new));
    }

    public record Request(Path path, GlobalPos site, long expires) {
    }

    public static Optional<Vow> current(ServerPlayer p) {
        return p.hasData(CofireAttachments.FINAL_VOW.get()) ? p.getData(CofireAttachments.FINAL_VOW.get()) : Optional.empty();
    }

    private static boolean complete(ServerPlayer p) {
        CultivationAttachment spirit = p.getData(MxtAttachments.CULTIVATION);
        return DailyAura.find(p)
                .filter(a -> FinalPractice.applies(spirit, a) && spirit.cultivationProgress(a) >= FinalPractice.LIMIT).isPresent();
    }

    private static boolean near(ServerPlayer p, GlobalPos site) {
        return p.isAlive() && !p.isSpectator() && site.dimension() == p.level().dimension()
                && site.pos().closerToCenterThan(p.position(), 8) && p.level().hasChunkAt(site.pos())
                && p.level().getBlockState(site.pos()).is(Blocks.LODESTONE)
                && WorldAccess.allows(p.level(), p, site.pos(), FormationProtection.Action.INTERACT);
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !p.hasData(CofireAttachments.FINAL_VOW.get()))
            return;
        protect(p);
    }

    public static void protect(ServerPlayer p) {
        current(p).filter(v -> v.path() == Path.STAY).flatMap(Vow::anchor).filter(site -> near(p, site))
                .filter(site -> complete(p) && WatchMeals.ledger(p).running()).ifPresent(site ->
                        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, true, false)));
    }

    private static Component name(Path path) {
        return Component.translatable("cofire.vow." + path.name().toLowerCase(Locale.ROOT));
    }

    public static void report(ServerPlayer p) {
        if (!complete(p)) return;
        p.sendSystemMessage(Component.translatable("cofire.vow.guide"));
        current(p).ifPresent(v -> {
            p.sendSystemMessage(Component.translatable("cofire.vow.current", name(v.path())));
            if (v.path() == Path.ASCEND && p.isShiftKeyDown() && p.getOffhandItem().is(Items.FEATHER) && !p.onGround())
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, true));
        });
    }

    public static boolean canAttend(ServerPlayer teacher, ServerPlayer student, GlobalPos site) {
        return teacher != student && student.getOffhandItem().is(Items.PAPER) && near(student, site)
                && near(teacher, site) && current(teacher).filter(v -> v.path() == Path.TEACH)
                .flatMap(Vow::anchor).filter(site::equals).isPresent() && complete(teacher);
    }

    public static void choose(ServerPlayer p, BlockPos at) {
        GlobalPos site = GlobalPos.of(p.level().dimension(), at.immutable());
        if (!near(p, site)) {
            p.removeData(CofireAttachments.VOW_REQUEST.get());
            return;
        }
        ItemStack hand = p.getOffhandItem();
        if (hand.is(Items.PAPER)) {
            p.removeData(CofireAttachments.VOW_REQUEST.get());
            boolean present = false;
            for (ServerPlayer teacher : p.level().players()) {
                if (!canAttend(teacher, p, site)) continue;
                present = true;
                if (CraftJournal.lecture(teacher, p)) return;
            }
            p.sendSystemMessage(Component.translatable(present ? "cofire.vow.known" : "cofire.vow.absent"));
            return;
        }
        if (!complete(p)) {
            p.removeData(CofireAttachments.VOW_REQUEST.get());
            p.sendSystemMessage(Component.translatable("cofire.vow.early"));
            return;
        }
        Path path = hand.isEmpty() ? Path.STAY : hand.is(Items.BOOK) ? Path.TEACH : hand.is(Items.FEATHER) ? Path.ASCEND : null;
        Request request = p.getData(CofireAttachments.VOW_REQUEST.get()).orElse(null);
        p.removeData(CofireAttachments.VOW_REQUEST.get());
        if (path == null) {
            report(p);
            return;
        }
        if (WatchMeals.ledger(p).running() || WatchRelay.linked(p) || MonthlyStudy.seated(p)
                || p.getData(MxtAttachments.CULTIVATION).cultivating()
                || p.getData(MxtAttachments.TRIBULATION).tribulation().isPresent()) {
            p.sendSystemMessage(Component.translatable("cofire.vow.busy"));
            return;
        }
        if (path == Path.TEACH && CraftJournal.of(p).entries().stream().noneMatch(e -> e.successes() >= 3)) {
            p.sendSystemMessage(Component.translatable("cofire.journal.required"));
            return;
        }
        long now = p.level().getGameTime();
        if (request == null || request.path() != path || !site.equals(request.site()) || request.expires() <= now) {
            p.setData(CofireAttachments.VOW_REQUEST.get(), Optional.of(new Request(path, site, now + 200)));
            p.sendSystemMessage(Component.translatable("cofire.vow.confirm", name(path)));
            return;
        }
        p.setData(CofireAttachments.FINAL_VOW.get(), Optional.of(new Vow(path, path == Path.ASCEND ? Optional.empty() : Optional.of(site))));
        p.level().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 32, .5, 1, .5, .03);
        p.sendSystemMessage(Component.translatable("cofire.vow.current", name(path)));
    }
}

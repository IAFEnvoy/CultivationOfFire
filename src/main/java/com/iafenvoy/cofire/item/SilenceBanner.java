package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.cultivation.RealmAccess;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireControlEffects;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireRealmStageTags;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.Optional;
import java.util.UUID;

import static com.iafenvoy.cofire.registry.CofireControlEffects.SILENCE;

public final class SilenceBanner extends Item {
    public record Stitch(GlobalPos desk, long ready) {
    }

    public record Field(long end, boolean spent) {
    }

    public SilenceBanner(Properties props) {
        super(props);
    }

    public static void step(VanillaGameEvent e) {
        if (e.getVanillaEvent().equals(GameEvent.STEP) && e.getCause() instanceof LivingEntity mob && CofireControlEffects.mufflesSteps(mob))
            e.setCanceled(true);
    }

    private static void hint(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.banner." + key, args), true);
    }

    public static void sew(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getEntity().isShiftKeyDown()
                || !e.getItemStack().is(CofireItems.MOON_SILK.get())
                || !e.getLevel().getBlockState(e.getPos()).is(Blocks.SMITHING_TABLE)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        BlockPos pos = e.getPos();
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || !p.mayBuild()
                || p.getEyePosition().distanceToSqr(pos.getCenter()) > 25
                || !WorldAccess.allows(p.level(), p, pos, FormationProtection.Action.INTERACT, FormationProtection.Action.ITEM_USE))
            return;
        Inventory inv = p.getInventory();
        int slot = inv.findSlotMatchingItem(CofireItems.TIMBER.get().getDefaultInstance());
        if (slot < 0 || e.getItemStack().getCount() < 2 || !p.getOffhandItem().is(CofireItems.CELL.get())) {
            hint(p, "needs");
            return;
        }
        GlobalPos desk = GlobalPos.of(p.level().dimension(), pos.immutable());
        long now = p.level().getGameTime();
        Stitch job = p.getData(CofireAttachments.BANNER_STITCH.get()).orElse(null);
        if (job == null || !desk.equals(job.desk()) || now > job.ready() + 2400) {
            job = new Stitch(desk, now + 2800);
            p.setData(CofireAttachments.BANNER_STITCH.get(), Optional.of(job));
        }
        if (now < job.ready()) {
            hint(p, "wait", (job.ready() - now + 19) / 20);
            return;
        }
        p.removeData(CofireAttachments.BANNER_STITCH.get());
        e.getItemStack().consume(2, p);
        p.getOffhandItem().consume(1, p);
        inv.getItem(slot).consume(1, p);
        ItemStack banner = CofireItems.G_SILENCE.get().getDefaultInstance();
        Workshop.finish(new UseOnContext(p, InteractionHand.MAIN_HAND, e.getHitVec()), Workshop.Craft.FORGING, UUID.randomUUID(), banner, true);
        inv.placeItemBackInInventory(banner, false);
        hint(p, "done");
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player user, @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !user.isShiftKeyDown()) return InteractionResult.PASS;
        if (!(user instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stack = p.getMainHandItem();
        if (!p.isAlive() || p.isSpectator() || p.getCooldowns().isOnCooldown(stack)
                || FormationProtection.prevented(p.level(), FormationProtection.Action.ITEM_USE, p.blockPosition(), p.getUUID()))
            return InteractionResult.FAIL;
        if (!RealmAccess.matches(p, CofireRealmStageTags.SILENCE_BANNER)) {
            hint(p, "realm");
            return InteractionResult.FAIL;
        }
        p.getCooldowns().addCooldown(stack, 360);
        stack.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        p.setData(CofireAttachments.BANNER_UNTIL.get(), new Field(level.getGameTime() + 120, stack.isEmpty()));
        pulse(p, 120);
        hint(p, "quiet");
        return InteractionResult.SUCCESS;
    }

    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.hasData(CofireAttachments.BANNER_UNTIL.get())) return;
        Field field = p.getData(CofireAttachments.BANNER_UNTIL.get());
        long left = field.end() - p.level().getGameTime();
        if (left <= 0 || !p.isAlive() || p.isSpectator() || FormationProtection.prevented(p.level(), FormationProtection.Action.ITEM_USE, p.blockPosition(), p.getUUID())
                || !field.spent() && !p.getMainHandItem().is(CofireItems.G_SILENCE.get())) {
            p.removeData(CofireAttachments.BANNER_UNTIL.get());
            return;
        }
        pulse(p, (int) left);
    }

    private static void pulse(ServerPlayer p, int left) {
        ServerLevel world = p.level();
        quiet(p, p, left);
        for (LivingEntity target : world.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3),
                t -> t != p && t.isAlive() && !t.isSpectator() && p.distanceToSqr(t) <= 9)) {
            if (FormationProtection.prevented(world, FormationProtection.Action.ATTACK_ENTITY, target.blockPosition(), p.getUUID()))
                continue;
            quiet(p, target, left);
        }
        if (left % 10 == 0) for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8;
            world.sendParticles(ParticleTypes.ENCHANT, p.getX() + 3 * Math.cos(angle),
                    p.getY() + .25, p.getZ() + 3 * Math.sin(angle), 1, 0, 0, 0, 0);
        }
    }

    private static void quiet(ServerPlayer p, LivingEntity target, int left) {
        if (MindPagoda.blocksBanner(target, p)) return;
        MobEffectInstance old = target.getEffect(SILENCE);
        if (old == null || !old.isInfiniteDuration() && old.getDuration() <= 1)
            target.addEffect(new MobEffectInstance(SILENCE, Math.min(3, left), 0, false, false, true), p);
    }
}

package com.iafenvoy.cofire.item;

import com.iafenvoy.cofire.crafting.CraftJournal;
import com.iafenvoy.cofire.cultivation.*;
import com.iafenvoy.cofire.registry.CofireCriteriaTriggers;
import com.iafenvoy.cofire.registry.CofireResourceKeys;
import com.iafenvoy.cofire.registry.tag.CofirePhysiqueTags;
import com.iafenvoy.mxt.attachment.CultivationAttachment;
import com.iafenvoy.mxt.attachment.SpiritIdentityAttachment;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.data.cultivation.Cultivation;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.cultivation.CultivationMethodService;
import com.iafenvoy.mxt.runtime.cultivation.CultivationModeService;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.saturn.data.cost.CostDisplay;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.runtime.resulting.Result;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

public final class ManualItem extends Item {

    @Override
    public @NonNull InteractionResult onItemUseFirst(@NonNull ItemStack stack, UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        BlockState state = level.getBlockState(ctx.getClickedPos());
        if (state.is(Blocks.LODESTONE) && ctx.getHand() == InteractionHand.MAIN_HAND) {
            if (player instanceof ServerPlayer server) FinalVow.choose(server, ctx.getClickedPos());
            return InteractionResult.SUCCESS;
        }
        if (state.is(Blocks.CRAFTING_TABLE) && ctx.getHand() == InteractionHand.MAIN_HAND) {
            if (!level.isClientSide()) CraftJournal.study(player);
            return InteractionResult.SUCCESS;
        }
        if (state.getBlock() instanceof CampfireBlock
                && state.getValue(CampfireBlock.LIT) && ctx.getHand() == InteractionHand.MAIN_HAND) {
            if (player instanceof ServerPlayer server) WatchRelay.tap(server, ctx.getClickedPos());
            return InteractionResult.SUCCESS;
        }
        if (state.is(Blocks.CHISELED_STONE_BRICKS) && ctx.getHand() == InteractionHand.MAIN_HAND) {
            if (player instanceof ServerPlayer server) SoloTrial.handOver(server, ctx.getClickedPos());
            return InteractionResult.SUCCESS;
        }
        boolean listen = state.is(BlockTags.BASE_STONE_OVERWORLD);
        if (!listen && !(state.getBlock() instanceof AbstractFurnaceBlock))
            return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
        SpiritIdentityAttachment body = player.getData(MxtAttachments.SPIRIT_IDENTITY);
        if (body.physiques().stream().noneMatch(p -> p.is(listen ? CofirePhysiqueTags.WATER_HEARING : CofirePhysiqueTags.FIRE_SIGHT))) {
            player.sendSystemMessage(Component.translatable(listen ? "cofire.sense.ear" : "cofire.sense.sight"));
            return InteractionResult.SUCCESS;
        }
        player.getCooldowns().addCooldown(stack, 60);
        if (!listen) {
            player.sendSystemMessage(Component.translatable(state.getValue(AbstractFurnaceBlock.LIT) ? "cofire.sense.lit" : "cofire.sense.out"));
            return InteractionResult.SUCCESS;
        }
        BlockPos here = player.blockPosition();
        int distance = 37;
        String direction = "cofire.sense.none";
        for (BlockPos pos : BlockPos.betweenClosed(here.offset(-6, -6, -6), here.offset(6, 6, 6))) {
            int dx = pos.getX() - here.getX(), dy = pos.getY() - here.getY(), dz = pos.getZ() - here.getZ();
            int r = dx * dx + dy * dy + dz * dz;
            if (r >= distance || !level.hasChunkAt(pos) || !level.getFluidState(pos).is(FluidTags.WATER))
                continue;
            distance = r;
            direction = (r == 0 ? "cofire.sense.feet" : Math.abs(dy) > Math.max(Math.abs(dx), Math.abs(dz)) ?
                    (dy > 0 ? "cofire.sense.above" : "cofire.sense.below") : Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "cofire.sense.east" : "cofire.sense.west") : (dz > 0 ? "cofire.sense.south" : "cofire.sense.north"));
        }
        player.sendSystemMessage(Component.translatable(direction));
        return InteractionResult.SUCCESS;
    }

    private static final Identifier HEARTH = CofireResourceKeys.HEARTH.identifier();

    private static Component progress(ServerPlayer player, Holder<Aura> aura, CultivationService.BreakthroughPreview status, double qi, boolean active) {
        MutableComponent name = status.currentRealm() == null ? Component.translatable("cofire.manual.mortal") : Component.translatable(status.currentRealm().toLanguageKey("mxt.realm_stage"));
        CultivationAttachment spirit = player.getData(MxtAttachments.CULTIVATION);
        if (status.minorStage() != null)
            name.append(Component.translatable("cofire.manual.stage", status.minorStage() + 1));
        int locked = WatchMeals.ledger(player).locked();
        double available = Math.max(0, qi - locked);
        name.append(Component.translatable("cofire.manual.qi", (int) available));
        if (locked > 0) name.append(Component.translatable("cofire.manual.reserved", locked));
        if (status.nextRealm() == null && FinalPractice.applies(spirit, aura)) {
            name.append(Component.translatable("cofire.manual.progress", (int) status.progress(), FinalPractice.LIMIT));
            if (status.progress() >= FinalPractice.LIMIT) name.append(Component.translatable("cofire.manual.complete"));
        } else if (status.requiredProgress() != null) {
            name.append(Component.translatable("cofire.manual.progress", (int) status.progress(), status.requiredProgress().intValue()));
            if (status.progress() >= status.requiredProgress()) {
                double fee = status.resourceCosts().getOrDefault(HEARTH, 0.0);
                if (status.failure().isPresent()) {
                    if (available < fee)
                        name.append(Component.translatable("cofire.manual.short", (int) Math.ceil(fee - available)));
                    for (CostDisplay cost : status.costs())
                        for (CostDisplay.ItemPreview item : cost.items())
                            name.append(Component.translatable("cofire.manual.offering",
                                    item.item().create().getHoverName(), item.amount()));
                    if (available >= fee)
                        name.append(" · ").append(status.failure().orElseThrow().message());
                } else if (active) name.append(" · ").append(Component.translatable("cofire.manual.stop_first"));
                else name.append(Component.translatable("cofire.manual.ready"));
            }
        }
        return name;
    }

    public static void display(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 0
                || !(player.getMainHandItem().getItem() instanceof ManualItem)) return;
        CultivationAttachment spirit = player.getData(MxtAttachments.CULTIVATION);
        if (!spirit.cultivating() || spirit.cultivation().filter(method -> method.is(HEARTH)).isEmpty()) return;
        Optional<Holder.Reference<Aura>> aura = DailyAura.find(player);
        aura.ifPresent(a -> player.sendSystemMessage(progress(player, a, CultivationService.preview(player, a, FormulaContext.of(player)),
                player.getData(SaturnAttachments.RESOURCE_HOLDER).get(a.value().resource()), true), true));
    }

    public ManualItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level world, @NonNull Player user, @NonNull InteractionHand hand) {
        if (!(user instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        Identifier id = HEARTH;
        Optional<Holder.Reference<Aura>> aura = DailyAura.find(player);
        Optional<Holder.Reference<Cultivation>> method = world.registryAccess().lookupOrThrow(MxtResourceKeys.CULTIVATION).get(ResourceKey.create(MxtResourceKeys.CULTIVATION, id));
        if (aura.isEmpty() || method.isEmpty()) return InteractionResult.FAIL;
        FormulaContext ctx = FormulaContext.of(player);
        CultivationAttachment spirit = player.getData(MxtAttachments.CULTIVATION);
        if (spirit.cultivating() && spirit.cultivation().filter(m -> m.is(id)).isEmpty()) {
            player.sendSystemMessage(Component.translatable("cofire.manual.other_method"));
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && spirit.cultivating()) {
            player.sendSystemMessage(Component.translatable("cofire.manual.stop_first"));
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            if (FinalPractice.applies(spirit, aura.get())) FinalVow.report(player);
            else if (!SoloTrial.handle(player, aura.get()))
                CultivationService.attempt(player, spirit, player.getData(SaturnAttachments.RESOURCE_HOLDER), aura.get(), ctx, () -> true)
                        .ifFailure(failure -> player.sendSystemMessage(failure.message()));
        } else if (!CultivationModeService.stopIfCultivating(player)) {
            Result<CultivationMethodService.CultivationStep> start = CultivationModeService.startNamed(player, method.get());
            CultivationModeService.notifyFailure(player, start);
            if (spirit.cultivating() && spirit.cultivation().filter(m -> m.is(id)).isPresent())
                CofireCriteriaTriggers.MEDITATE.get().trigger(player, id);
        }
        CultivationService.BreakthroughPreview status = CultivationService.preview(player, aura.get(), ctx);
        double qi = player.getData(SaturnAttachments.RESOURCE_HOLDER).get(aura.get().value().resource());
        player.sendSystemMessage(Component.translatable(spirit.cultivating() ? "cofire.manual.active" : "cofire.manual.rest").append(progress(player, aura.get(), status, qi, spirit.cultivating())));
        if (!player.isShiftKeyDown() && !spirit.cultivating() && FinalPractice.applies(spirit, aura.get()))
            FinalVow.report(player);
        if (status.nextRealm() != null)
            player.sendSystemMessage(Component.translatable(status.nextRealm().toLanguageKey("guide")));
        return InteractionResult.SUCCESS;
    }
}

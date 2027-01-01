package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.formation.BladeArray;
import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.registry.tag.CofireItemTags;
import com.iafenvoy.cofire.world.WorldAccess;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

public final class LensWork {

    public record Mark(ServerLevel level, BlockPos pos, Item main, Item off, long until) {
    }

    static boolean allowed(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.level();
        return level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos) && WorldAccess.allows(level, p, pos, FormationProtection.Action.INTERACT);
    }

    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()) return;
        ItemStack held = event.getItemStack();
        BlockPos pos = event.getPos();
        boolean eye = held.is(CofireItems.ARR_EYE.get());
        if (eye && event.getLevel().getBlockState(pos).is(Blocks.CHISELED_STONE_BRICKS)) return;
        if (!eye && (!(held.is(CofireItemTags.LENS_HERBS) || held.is(CofireItems.ROUGH_9.get()))
                || !event.getLevel().getBlockState(pos).is(Blocks.CAULDRON))) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !p.mayBuild() || p.isSpectator()
                || p.getEyePosition().distanceToSqr(pos.getCenter()) > 25 || !allowed(p, pos)) return;
        ServerLevel level = p.level();
        ItemStack off = p.getOffhandItem();
        Mark mark = p.getData(CofireAttachments.LENS_MARK.get()).filter(m -> m.level == level && level.getGameTime() < m.until
                && held.is(m.main) && (eye || off.is(m.off))).orElse(null);
        Mark next = new Mark(level, pos.immutable(), held.getItem(), off.getItem(), level.getGameTime() + (eye ? 600 : 200));
        if (eye) {
            BlockState here = level.getBlockState(pos);
            if (kind(here) == null) {
                tell(p, "target");
                return;
            }
            if (mark == null || mark.pos.equals(pos) || mark.pos.distSqr(pos) > 32 * 32 || !allowed(p, mark.pos)) {
                p.setData(CofireAttachments.LENS_MARK.get(), Optional.of(next));
                tell(p, "mark", pos.toShortString());
                BladeArray.beginMeasurement(p);
                return;
            }
            BlockState first = level.getBlockState(mark.pos);
            if (!kind(here).equals(kind(first))) {
                tell(p, "mismatch");
                return;
            }
            int a = value(first), b = value(here);
            tell(p, a == b ? "same" : "different", Component.translatable("cofire.lens." + kind(here)), a, b);
            p.removeData(CofireAttachments.LENS_MARK.get());
            BladeArray.bind(p, new Reading(mark.pos, pos.immutable(), kind(here), a, b));
            return;
        }
        if (!allowed(p, pos.below()) || !level.getBlockState(pos.below()).is(Blocks.POLISHED_ANDESITE)) {
            tell(p, "base");
            return;
        }
        if (held.is(CofireItems.ROUGH_9.get()) ? !off.is(CofireItems.ROUGH_5.get()) : !off.is(CofireItemTags.LENS_DEW)) {
            tell(p, "liquid");
            return;
        }
        double x = event.getHitVec().getLocation().x - pos.getX();
        if (x < .5) {
            p.setData(CofireAttachments.LENS_MARK.get(), Optional.of(next));
            tell(p, "polish");
        } else {
            if (mark == null || !mark.pos.equals(pos)) {
                tell(p, "west");
                return;
            }
            p.removeData(CofireAttachments.LENS_MARK.get());
            finish(p, CofireItems.CLEAR_LENS.get(), 1);
            tell(p, "mount");
        }
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .55F, x < .5 ? .8F : 1.3F);
    }

    public static void clearEyeMark(ServerPlayer p) {
        if (p.getData(CofireAttachments.LENS_MARK.get()).filter(m -> m.main == CofireItems.ARR_EYE.get()).isPresent())
            p.removeData(CofireAttachments.LENS_MARK.get());
    }

    public record Reading(BlockPos first, BlockPos second, String type, int left, int right) {
        public boolean matches(ServerPlayer p) {
            if (!allowed(p, this.first) || !allowed(p, this.second)) return false;
            BlockState a = p.level().getBlockState(this.first);
            BlockState b = p.level().getBlockState(this.second);
            return this.type.equals(kind(a)) && this.type.equals(kind(b)) && this.left == value(a) && this.right == value(b);
        }
    }

    private static String kind(BlockState state) {
        if (state.is(Blocks.CAULDRON) || state.is(Blocks.WATER_CAULDRON)) return "water";
        if (state.hasProperty(BlockStateProperties.LIT)) return "lit";
        if (state.hasProperty(BlockStateProperties.POWER) || state.hasProperty(BlockStateProperties.POWERED))
            return "power";
        return null;
    }

    private static int value(BlockState state) {
        if (state.is(Blocks.CAULDRON)) return 0;
        if (state.is(Blocks.WATER_CAULDRON)) return state.getValue(BlockStateProperties.LEVEL_CAULDRON);
        if (state.hasProperty(BlockStateProperties.LIT)) return state.getValue(BlockStateProperties.LIT) ? 1 : 0;
        if (state.hasProperty(BlockStateProperties.POWER)) return state.getValue(BlockStateProperties.POWER);
        return state.getValue(BlockStateProperties.POWERED) ? 15 : 0;
    }

    private static void tell(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("cofire.lens." + key, args), true);
    }

    public static boolean mount(ServerPlayer p, BlockHitResult hit, boolean hot) {
        ItemStack main = p.getMainHandItem();
        ItemStack off = p.getOffhandItem();
        if (!main.is(CofireItems.ALLOY.get()) || !off.is(CofireItems.CLEAR_LENS.get())) return false;
        BlockPos pos = hit.getBlockPos();
        if (!allowed(p, pos) || !p.isAlive()) return true;
        if (hot || off.getCount() < 2) {
            p.removeData(CofireAttachments.LENS_MARK.get());
            tell(p, "mount");
            return true;
        }
        double x = hit.getLocation().x - pos.getX();
        if (x < 1.0 / 3) {
            p.setData(CofireAttachments.LENS_MARK.get(), Optional.of(new Mark(p.level(), pos.immutable(), main.getItem(), off.getItem(), p.level().getGameTime() + 200)));
            tell(p, "east");
        } else if (x > 2.0 / 3 && p.getData(CofireAttachments.LENS_MARK.get()).filter(m -> m.level == p.level() && m.pos.equals(pos)
                && main.is(m.main) && off.is(m.off) && p.level().getGameTime() < m.until).isPresent()) {
            p.removeData(CofireAttachments.LENS_MARK.get());
            finish(p, CofireItems.ARR_EYE.get(), 2);
            tell(p, "target");
        } else {
            tell(p, "mount");
            return true;
        }
        p.level().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .8F, x < .5 ? .8F : 1.3F);
        return true;
    }

    private static void finish(ServerPlayer p, Item output, int count) {
        ItemStack main = p.getMainHandItem();
        main.consume(1, p);
        p.getOffhandItem().consume(count, p);
        ItemStack result = output.getDefaultInstance();
        if (main.isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, result);
        else p.getInventory().placeItemBackInInventory(result, false);
    }
}

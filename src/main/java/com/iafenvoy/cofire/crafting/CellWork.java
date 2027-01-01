package com.iafenvoy.cofire.crafting;

import com.iafenvoy.cofire.registry.CofireAttachments;
import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.data.aura.Aura;
import com.iafenvoy.mxt.item.SpiritStoneItem;
import com.iafenvoy.mxt.registry.MxtItems;
import com.iafenvoy.mxt.runtime.cultivation.ItemAuraService;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Optional;

public final class CellWork {
    public record Job(GlobalPos table, boolean clay, long ready) {
    }

    public record MoldJob(GlobalPos table, boolean guard, long ready) {
    }

    public record Inspection(GlobalPos mill, boolean vein, long ready) {
    }

    public record Glaze(GlobalPos bowl, long ready) {
    }

    public static void settle(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.hasData(CofireAttachments.GLAZE_JOB.get())) return;
        Glaze job = p.getData(CofireAttachments.GLAZE_JOB.get()).orElse(null);
        if (job == null) return;
        ServerLevel level = p.level();
        BlockPos at = job.bowl.pos();
        long remaining = job.ready - level.getGameTime();
        if (!p.isAlive() || !level.dimension().equals(job.bowl.dimension()) || !level.hasChunkAt(at)
                || !level.getBlockState(at).is(Blocks.WATER_CAULDRON) || remaining < -600) {
            p.removeData(CofireAttachments.GLAZE_JOB.get());
            return;
        }
        if (remaining % 10 != 0 || p.distanceToSqr(at.getCenter()) > 36) return;
        double surface = at.getY() + (6 + 3 * level.getBlockState(at).getValue(LayeredCauldronBlock.LEVEL)) / 16.0;
        level.sendParticles(p, ParticleTypes.SNOWFLAKE, false, false,
                at.getX() + .5, surface + .02, at.getZ() + .5, remaining > 0 ? 1 : 6, .16, .01, .16, 0);
        if (remaining == 0) p.sendSystemMessage(Component.translatable("cofire.glaze.scrape"), true);
    }

    public static void use(PlayerInteractEvent.RightClickBlock event) {
        Player user = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !user.isShiftKeyDown()) return;
        BlockPos at = event.getPos();
        BlockState state = event.getLevel().getBlockState(at);
        ItemStack main = event.getItemStack();
        boolean vein = main.is(CofireItems.BOLT_GLASS.get());
        boolean sand = state.is(Blocks.GRINDSTONE) && (vein || main.is(CofireBlocks.BOLT_GLASS.get().asItem()));
        boolean mill = state.is(Blocks.GRINDSTONE) && main.is(MxtItems.SPIRIT_STONE.get());
        boolean cast = state.is(Blocks.SMITHING_TABLE) && main.is(CofireItems.ORE_EMBER.get());
        boolean guard = state.is(Blocks.SMITHING_TABLE) && (main.is(CofireItems.EMBER_CORE.get()) || main.is(CofireItems.HERB_COAL.get()));
        boolean glaze = state.is(Blocks.WATER_CAULDRON) && main.is(CofireItems.NATURE_ICE.get());
        if (!sand && !glaze && !guard && !cast && !mill && !(state.is(Blocks.SMITHING_TABLE) && main.is(CofireItems.SHARD.get())))
            return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(user instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || !p.mayBuild()
                || !p.level().mayInteract(p, at) || p.getEyePosition().distanceToSqr(at.getCenter()) > 25) return;
        ServerLevel level = p.level();
        ItemStack off = p.getOffhandItem();
        if (sand) {
            if (FormationProtection.prevented(level,
                    FormationProtection.Action.ITEM_USE, at, p.getUUID())) return;
            boolean cooled = false;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos neighbor = at.relative(dir);
                if (level.hasChunkAt(neighbor) && level.getBlockState(neighbor).is(Blocks.WATER_CAULDRON))
                    cooled = true;
            }
            if (!cooled || !off.is(CofireItems.NATURE_CALM.get())) {
                p.removeData(CofireAttachments.BOLT_INSPECTION.get());
                p.sendSystemMessage(Component.translatable("cofire.sand.needs"), true);
                return;
            }
            GlobalPos here = GlobalPos.of(level.dimension(), at.immutable());
            Inspection inspection = p.getData(CofireAttachments.BOLT_INSPECTION.get()).orElse(null);
            long time = level.getGameTime();
            if (inspection == null || !inspection.mill.equals(here) || inspection.vein != vein || time > inspection.ready + 160) {
                inspection = new Inspection(here, vein, time + 40);
                p.setData(CofireAttachments.BOLT_INSPECTION.get(), Optional.of(inspection));
            }
            if (time < inspection.ready) {
                level.sendParticles(ParticleTypes.END_ROD, at.getX() + .5, at.getY() + 1, at.getZ() + .5, 6, .2, .05, .2, .01);
                p.sendSystemMessage(Component.translatable("cofire.sand.inspect", (inspection.ready - time + 19) / 20), true);
                return;
            }
            p.removeData(CofireAttachments.BOLT_INSPECTION.get());
            main.consume(1, p);
            off.consume(1, p);
            give(p, CofireItems.THUNDER_SAND.get().getDefaultInstance());
            level.playSound(null, at, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .6F, .8F);
            return;
        }
        if (glaze) {
            if (FormationProtection.prevented(level,
                    FormationProtection.Action.ITEM_USE, at, p.getUUID())) return;
            if (!off.is(CofireItems.SALT.get()) || !p.getInventory().contains(Items.BOWL.getDefaultInstance())) {
                p.removeData(CofireAttachments.GLAZE_JOB.get());
                p.sendSystemMessage(Component.translatable("cofire.glaze.needs"));
                return;
            }
            GlobalPos bowl = GlobalPos.of(level.dimension(), at.immutable());
            Glaze pending = p.getData(CofireAttachments.GLAZE_JOB.get()).orElse(null);
            long now = level.getGameTime();
            if (pending == null || !pending.bowl.equals(bowl) || now > pending.ready + 600) {
                pending = new Glaze(bowl, now + 120);
                p.setData(CofireAttachments.GLAZE_JOB.get(), Optional.of(pending));
            }
            if (now < pending.ready || event.getFace() != Direction.UP) {
                p.sendSystemMessage(Component.translatable(now < pending.ready ? "cofire.glaze.wait" : "cofire.glaze.scrape",
                        Math.ceilDiv(pending.ready - now, 20)));
                return;
            }
            p.removeData(CofireAttachments.GLAZE_JOB.get());
            LayeredCauldronBlock.lowerFillLevel(state, level, at);
            main.consume(1, p);
            off.consume(1, p);
            give(p, CofireItems.SALT_GLAZE.get().getDefaultInstance());
            level.playSound(null, at, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 1);
            p.sendSystemMessage(Component.translatable("cofire.glaze.done"));
            return;
        }
        if (cast || guard) {
            if (FormationProtection.prevented(level,
                    FormationProtection.Action.ITEM_USE, at, p.getUUID())) return;
            if (!off.is((guard ? CofireItems.ROUGH_3 : CofireItems.ROUGH_0).get())) {
                p.removeData(CofireAttachments.CAST_JOB.get());
                p.sendSystemMessage(Component.translatable(guard ? "cofire.guard.help" : "cofire.cast.help"));
                return;
            }
            GlobalPos bench = GlobalPos.of(level.dimension(), at.immutable());
            MoldJob pending = p.getData(CofireAttachments.CAST_JOB.get()).orElse(null);
            long time = level.getGameTime();
            if (pending == null || !pending.table.equals(bench) || pending.guard != guard) {
                pending = new MoldJob(bench, guard, time + (guard ? 500 : 600));
                p.setData(CofireAttachments.CAST_JOB.get(), Optional.of(pending));
            }
            if (time < pending.ready) {
                p.sendSystemMessage(Component.translatable(guard ? "cofire.guard.wait" : "cofire.cast.wait", Math.ceilDiv(pending.ready - time, 20)));
                return;
            }
            p.removeData(CofireAttachments.CAST_JOB.get());
            main.consume(1, p);
            off.consume(1, p);
            give(p, (guard ? CofireItems.COAL_CAP : CofireItems.SPARE_CAST).get().getDefaultInstance());
            level.playSound(null, at, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 1);
            p.sendSystemMessage(Component.translatable(guard ? "cofire.guard.done" : "cofire.cast.done"));
            return;
        }
        if (mill) {
            ItemStack single = main.copyWithCount(1);
            Optional<Holder<Aura>> aura = ItemAuraService.type(p.registryAccess(), single);
            SpiritStoneItem stone = MxtItems.SPIRIT_STONE.get();
            ItemStack piece = CofireItems.SHARD.get().getDefaultInstance();
            double capacity = ItemAuraService.capacity(p.registryAccess(), single);
            if (aura.isEmpty() || !aura.get().is(Identifier.parse("mxt:common"))
                    || capacity != 100
                    || stone.storedAura(p.registryAccess(), single, aura.get()) != capacity) {
                p.sendSystemMessage(Component.translatable("cofire.cell.empty"));
                return;
            }
            main.consume(1, p);
            give(p, piece.copyWithCount(10));
            level.playSound(null, at, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1, 1);
            p.sendSystemMessage(Component.translatable("cofire.cell.help"));
            return;
        }
        boolean clay = off.is(CofireItems.CLAY.get());
        GlobalPos table = GlobalPos.of(level.dimension(), at.immutable());
        Job job = p.getData(CofireAttachments.CELL_JOB.get()).orElse(null);
        if (!clay && !off.is(CofireItems.ROUGH_3.get())) {
            if (off.isEmpty() && job != null && job.table.equals(table)) {
                p.removeData(CofireAttachments.CELL_JOB.get());
                p.sendSystemMessage(Component.translatable("cofire.cell.cancel"));
            } else p.sendSystemMessage(Component.translatable("cofire.cell.help"));
            return;
        }
        long now = level.getGameTime();
        if (job == null || !job.table.equals(table) || job.clay != clay) {
            job = new Job(table, clay, now + (clay ? 480 : 800));
            p.setData(CofireAttachments.CELL_JOB.get(), Optional.of(job));
        }
        if (now < job.ready) {
            p.sendSystemMessage(Component.translatable("cofire.cell.wait", (job.ready - now + 19) / 20));
            return;
        }
        p.removeData(CofireAttachments.CELL_JOB.get());
        main.consume(1, p);
        off.consume(1, p);
        give(p, CofireItems.CELL.get().getDefaultInstance());
        level.playSound(null, at, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 1);
        p.sendSystemMessage(Component.translatable("cofire.cell.done"));
    }

    private static void give(ServerPlayer p, ItemStack result) {
        p.getInventory().placeItemBackInInventory(result, false);
    }
}

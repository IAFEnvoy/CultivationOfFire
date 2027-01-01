package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.registry.CofireBlocks;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.DoubleConsumer;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

final class PagodaRestart {
    static void run(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos desk = new BlockPos(8, 100, 8);
        level.setChunkForced(0, 0, true);
        TestSession session = TestSession.scribe(level, desk);
        ServerPlayer p = session.player();
        Holder.Reference<RealmStage> stage = level.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE)
                .getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:zhuji")));
        p.getData(MxtAttachments.CULTIVATION).setRealmStage(stage);
        ResourceHolderAttachment pool = p.getData(SaturnAttachments.RESOURCE_HOLDER);
        Holder<Resource> qi = stage.value().aura().value().resource();
        DoubleConsumer align = z -> p.gameMode.useItemOn(p, level, p.getMainHandItem(), MAIN_HAND,
                new BlockHitResult(desk.getCenter().add(.35, .5, z), Direction.UP, desk, false));
        if (level.isEmptyBlock(desk)) {
            level.setBlockAndUpdate(desk, CofireBlocks.FORGE_BENCH.get().defaultBlockState());
            level.setBlockAndUpdate(desk.east(), Blocks.BARREL.defaultBlockState());
            pool.set(qi, 17);
            p.setItemInHand(MAIN_HAND, CofireItems.STRIDE_CORE.get().getDefaultInstance());
            p.setItemInHand(OFF_HAND, CofireItems.ORE_HOLLOW.get().getDefaultInstance());
            p.getInventory().setItem(2, CofireItems.ORE_ROOT.get().getDefaultInstance());
            align.accept(.35);
            helper.runAfterDelay(800, () -> align.accept(0));
            helper.runAfterDelay(1200, () -> {
                ItemStack blank = p.getMainHandItem();
                if (!blank.is(CofireItems.PAGODA_BLANK.get()) || pool.get(qi) != 0
                        || !p.getOffhandItem().isEmpty() || !p.getInventory().getItem(2).isEmpty())
                    throw new IllegalStateException("pagoda payment");
                ((BarrelBlockEntity) level.getBlockEntity(desk.east())).setItem(0, blank.copyAndClear());
                System.out.println("PAGODA_SAVED second layer");
                session.channel().finishAndReleaseAll();
                helper.succeed();
            });
        } else {
            BarrelBlockEntity barrel = (BarrelBlockEntity) level.getBlockEntity(desk.east());
            ItemStack blank = barrel.removeItem(0, 1);
            p.setItemInHand(MAIN_HAND, blank);
            CustomData before = blank.get(DataComponents.CUSTOM_DATA);
            int wait = Math.toIntExact(before.copyTag().getLongOr("cofire:pagoda_ready", -1) - level.getGameTime());
            if (wait < 1 || wait > 400) throw new IllegalStateException("pagoda time " + wait);
            align.accept(-.35);
            if (!before.equals(blank.get(DataComponents.CUSTOM_DATA))) throw new IllegalStateException("early strike");
            helper.runAfterDelay(wait, () -> align.accept(-.35));
            helper.runAfterDelay(wait + 800, () -> {
                align.accept(0);
                if (!p.getMainHandItem().is(CofireItems.ARMS_MIND_PAGODA.get()) || !barrel.isEmpty())
                    throw new IllegalStateException("pagoda completion");
                System.out.println("PAGODA_FINISHED remaining ticks " + wait);
                session.channel().finishAndReleaseAll();
                helper.succeed();
            });
        }
    }
}

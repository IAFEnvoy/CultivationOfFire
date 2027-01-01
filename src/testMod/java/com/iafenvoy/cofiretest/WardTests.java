package com.iafenvoy.cofiretest;

import com.google.gson.JsonObject;
import com.iafenvoy.cofire.crafting.FlowTrial;
import com.iafenvoy.cofire.crafting.InkState;
import com.iafenvoy.cofire.crafting.PaperStock;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.cofire.talisman.Ward;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtAttachments;
import com.iafenvoy.mxt.registry.MxtDataComponents;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import com.iafenvoy.mxt.runtime.formation.FormationInstance;
import com.iafenvoy.saturn.attachment.ResourceHolderAttachment;
import com.iafenvoy.saturn.data.resource.Resource;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import static com.iafenvoy.cofiretest.Tests.item;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

final class WardTests {
    static FormationInstance protection() {
        JsonObject spec = new JsonObject();
        spec.addProperty("formation", "cofire_test:hook_ward");
        spec.addProperty("radius", 5);
        return FormationInstance.CODEC.parse(JsonOps.INSTANCE, spec).getOrThrow();
    }


    static void check(boolean ok, String why) {
        if (!ok) throw new IllegalStateException("ward " + why);
    }

    static void run(GameTestHelper h) {
        ServerLevel world = h.getLevel();
        BlockPos table = h.absolutePos(new BlockPos(2, 1, 2));
        BlockPos mill = table.west();
        BlockPos rack = table.east();
        Tests.room(world, table, Direction.EAST);
        TestSession session = TestSession.scribe(world, table);
        ServerPlayer p = session.player();
        EmbeddedChannel channel = session.channel();
        Registry<RealmStage> ranks = world.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE);
        Holder.Reference<RealmStage> rank = ranks.getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:jindan")));
        Holder<Resource> qi = rank.value().aura().value().resource();
        ResourceHolderAttachment funds = p.getData(SaturnAttachments.RESOURCE_HOLDER);
        p.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
        funds.set(qi, 30);
        ItemStack cloth = Tests.make(world, "cloth", Items.STRING, Items.STRING, Items.STRING);
        Item paper = item("reed_paper");
        CraftingInput input = CraftingInput.of(2, 2, List.of(paper.getDefaultInstance(), paper.getDefaultInstance(), paper.getDefaultInstance(), cloth));
        ItemStack silk = world.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, world).orElseThrow().value().assemble(input);
        check(silk.is(item("sig_silk")) && silk.getCount() == 3, "three silk sheets");
        Consumer<ItemStack> dip = stack -> {
            p.setItemInHand(MAIN_HAND, stack);
            p.gameMode.useItemOn(p, world, stack, MAIN_HAND, new BlockHitResult(mill.getCenter().add(0, .5, 0), Direction.UP, mill, false));
        };
        IntConsumer write = n -> {
            Vec3 point = Vec3.atLowerCornerOf(table).add(((n - 1) % 3 + .5) / 3, 1, ((n - 1) / 3 + .5) / 3);
            BlockHitResult hit = new BlockHitResult(point, Direction.UP, table, false);
            ItemStack held = p.getMainHandItem();
            held.getItem().onItemUseFirst(held, new UseOnContext(p, MAIN_HAND, hit));
        };
        dip.accept(Items.WATER_BUCKET.getDefaultInstance());
        for (boolean ground : List.of(false, true)) {
            dip.accept(item("cinnabar").getDefaultInstance());
            if (ground) {
                dip.accept(silk);
                check(p.getMainHandItem().getCount() == 3, "stacked paper");
            }
            dip.accept(ground ? silk.copyWithCount(1) : paper.getDefaultInstance());
            check(p.getMainHandItem().is(item(ground ? "ink_silk" : "ink_paper")), "ink");
            String path = ground ? "12365478" : "4123658";
            PaperStock stock = PaperStock.lookup(world.registryAccess(), p.getMainHandItem()).orElseThrow();
            check(stock.capacity() == (ground ? 16 : 12), "sheet capacity");
            write.accept(path.charAt(0) - '0');
            if (ground) {
                p.setShiftKeyDown(true);
                Tests.seal(p, mill);
                Tests.seal(p, mill);
                p.setShiftKeyDown(false);
                check(world.getBlockState(mill).toString().contains("measures=9"), "one extra measure");
            }
            for (char c : path.substring(1).toCharArray()) write.accept(c - '0');
            InkState ink = Workshop.ink(p.getMainHandItem()).orElseThrow();
            check(ink.moisture().size() == path.length() && ink.moisture().getFirst() == (ground ? 1 : 2)
                    && ink.moisture().getLast() == 2 && ink.left(stock.capacity()) == (ground ? 8 : 5), "moisture history");
            check(Workshop.inspect(p.getMainHandItem()).strokes().equals(path), "route " + path);
            p.setShiftKeyDown(true);
            write.accept(5);
            p.setShiftKeyDown(false);
            check(Workshop.trial(p.getMainHandItem()).flatMap(FlowTrial::design).isPresent(), "trial");
            if (ground) {
                p.getData(MxtAttachments.CULTIVATION).setRealmStage(ranks.getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE, Identifier.parse("cofire:lianqi"))));
                Tests.seal(p, rack);
                check(funds.get(qi) == 24 && !p.getMainHandItem().isEmpty(), "rank refusal");
                p.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
            }
            Tests.seal(p, rack);
            check(p.getMainHandItem().isEmpty() && funds.get(qi) == (ground ? 14 : 24), "seal");
        }
        dip.accept(item("cinnabar").getDefaultInstance());
        dip.accept(silk.copyWithCount(1));
        ItemStack pending = p.getMainHandItem();
        BlockPos lamp = mill.south();
        world.setBlockAndUpdate(lamp, BuiltInRegistries.BLOCK.getOptional(Identifier.parse("cofire:rain_lamp")).orElseThrow().defaultBlockState());
        p.setItemInHand(InteractionHand.OFF_HAND, item("brush").getDefaultInstance());
        p.setShiftKeyDown(true);
        Tests.seal(p, mill);
        check(!pending.has(BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(Identifier.parse("cofire:ink_dilution")).orElseThrow()), "cold mill");
        p.setShiftKeyDown(false);
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        ItemStack vial = item("fire_vial").getDefaultInstance();
        @SuppressWarnings("unchecked")
        DataComponentType<Identifier> flame = (DataComponentType<Identifier>) BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(Identifier.parse("cofire:flame")).orElseThrow();
        vial.set(flame, Identifier.parse("cofire:rain"));
        p.setItemInHand(MAIN_HAND, vial);
        Tests.collect(p, lamp);
        p.setItemInHand(MAIN_HAND, Items.CHARCOAL.getDefaultInstance());
        Tests.collect(p, lamp);
        check(RainLamp.active(world, lamp) != null, "burning lamp");
        p.setItemInHand(MAIN_HAND, pending);
        p.setItemInHand(InteractionHand.OFF_HAND, item("brush").getDefaultInstance());
        p.setShiftKeyDown(true);
        Tests.seal(p, mill);
        p.setShiftKeyDown(false);
        write.accept(1);
        check(Workshop.inspect(pending).strokes().isEmpty(), "silk too dry");
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        Tests.seal(p, mill);
        p.setShiftKeyDown(false);
        write.accept(1);
        check(Workshop.ink(pending).orElseThrow().moisture().equals(List.of(1)), "revive dry brush");
        check(world.getBlockState(mill).toString().contains("measures=7"), "revive costs water");
        p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        Zombie foe = EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND);
        DamageSources sources = world.damageSources();
        Runnable use = () -> {
            for (int i = 0; i < 100; i++) p.getCooldowns().tick();
            p.getMainHandItem().getItem().use(world, p, MAIN_HAND);
        };
        BiFunction<DamageSource, Float, Float> hit = (src, amount) -> {
            p.invulnerableTime = 0;
            p.setHealth(p.getMaxHealth());
            float hp = p.getHealth();
            p.hurtServer(world, src, amount);
            return hp - p.getHealth();
        };
        h.runAfterDelay(82, () -> {
            Tests.collect(p, rack);
            check(p.getMainHandItem().has(MxtDataComponents.TALISMAN), "first sheet");
            ItemStack shell = p.getMainHandItem().copy();
            use.run();
            check(p.getMainHandItem().isEmpty() && Ward.current(p).isPresent(), "armed");
            p.setItemInHand(MAIN_HAND, shell.copy());
            use.run();
            check(!p.getMainHandItem().isEmpty(), "no stack");
            check(hit.apply(sources.fall(), 4f) == 4 && Ward.current(p).isPresent(), "fall");
            check(hit.apply(sources.mobAttack(foe), 7f) == 4 && Ward.current(p).isEmpty(), "first hit");
            check(hit.apply(sources.mobAttack(foe), 7f) == 7, "one hit only");
            use.run();
            check(hit.apply(sources.mobAttack(foe), 2f) == 1, "floor");
            p.setItemInHand(MAIN_HAND, shell);
            use.run();
            check(hit.apply(sources.mobAttack(foe), .5f) == .5f, "no amplification");
        });
        h.runAfterDelay(122, () -> {
            Tests.collect(p, rack);
            check(p.getMainHandItem().has(MxtDataComponents.TALISMAN), "second sheet");
            ItemStack ground = p.getMainHandItem().copy();
            p.setOnGround(false);
            use.run();
            check(!p.getMainHandItem().isEmpty() && Ward.current(p).isEmpty(), "airborne");
            p.setOnGround(true);
            use.run();
            check(p.getMainHandItem().isEmpty() && Ward.current(p).orElseThrow().ward().grounding(), "ground");
            check(hit.apply(sources.mobAttack(foe), 4f) == 4 && Ward.current(p).isPresent(), "wrong source");
            p.setOnGround(false);
            check(hit.apply(sources.lightningBolt(), 6f) == 6 && Ward.current(p).isPresent(), "loss of contact");
            p.setOnGround(true);
            Ward.Pending original = Ward.current(p).orElseThrow();
            check(hit.apply(sources.lightningBolt(), 6f) == 3 && Ward.current(p).isEmpty(), "discharge");
            ItemStack iron = new ItemStack(CofireItems.FIND_SKY_IRON.get(), 2);
            p.setItemInHand(MAIN_HAND, iron);
            Runnable mend = () -> iron.getItem().use(world, p, MAIN_HAND);
            p.setOnGround(false);
            mend.run();
            check(iron.getCount() == 2 && Ward.current(p).isEmpty(), "airborne repair refused");
            p.setOnGround(true);
            mend.run();
            check(iron.getCount() == 1 && Ward.current(p).orElseThrow().equals(original), "repair preserves deadline");
            check(hit.apply(sources.lightningBolt(), 6f) == 3 && Ward.current(p).isEmpty(), "repaired discharge");
            mend.run();
            check(iron.getCount() == 1 && Ward.current(p).isEmpty(), "single repair per sheet");
            p.setItemInHand(MAIN_HAND, ground);
            use.run();
        });
        h.runAfterDelay(321, () -> check(Ward.current(p).isPresent(), "last tick"));
        h.runAfterDelay(322, () -> {
            check(Ward.current(p).isEmpty() && hit.apply(sources.lightningBolt(), 6f) == 6, "expired");
            FaunaChecks.run(p, table);
            NatureChecks.run(p, table);
            BladeChecks.run(p, table.above(5));
            channel.finishAndReleaseAll();
            h.succeed();
        });
    }
}

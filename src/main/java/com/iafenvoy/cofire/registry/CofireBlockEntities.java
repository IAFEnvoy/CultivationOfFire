package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.block.BerryStill;
import com.iafenvoy.cofire.block.LotusFurnace;
import com.iafenvoy.cofire.crafting.DryingRack;
import com.iafenvoy.cofire.crafting.ScriptDesk;
import com.iafenvoy.cofire.forge.ForgeBench;
import com.iafenvoy.cofire.forge.ProofStand;
import com.iafenvoy.cofire.talisman.RainLamp;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CofireBlockEntities {
    private CofireBlockEntities() {
    }

    public static final DeferredRegister<BlockEntityType<?>> REGISTRY = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CultivationOfFire.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BerryStill.Brew>> STILL = REGISTRY.register(CofireBlocks.BERRY_STILL.getId().getPath(),
            () -> new BlockEntityType<>(BerryStill.Brew::new, CofireBlocks.BERRY_STILL.get(), CofireBlocks.GREAT_STILL.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DryingRack.Rack>> RACK = REGISTRY.register(CofireBlocks.DRYING_RACK.getId().getPath(),
            () -> new BlockEntityType<>(DryingRack.Rack::new, CofireBlocks.DRYING_RACK.get(), CofireBlocks.WIDE_RACK.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ForgeBench.Job>> JOB = REGISTRY.register(CofireBlocks.FORGE_BENCH.getId().getPath(),
            () -> new BlockEntityType<>(ForgeBench.Job::new, CofireBlocks.FORGE_BENCH.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ScriptDesk.Desk>> DESK = REGISTRY.register(CofireBlocks.SCRIPT_DESK.getId().getPath(),
            () -> new BlockEntityType<>(ScriptDesk.Desk::new, CofireBlocks.SCRIPT_DESK.get(), CofireBlocks.LINGWEN_DESK.get(), CofireBlocks.TIANYAN_DESK.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LotusFurnace.Batch>> BATCH = REGISTRY.register(CofireBlocks.LOTUS_FURNACE.getId().getPath(),
            () -> new BlockEntityType<>(LotusFurnace.Batch::new, CofireBlocks.LOTUS_FURNACE.get(), CofireBlocks.GREAT_FURNACE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProofStand.Trial>> TRIAL = REGISTRY.register(CofireBlocks.PROOF_STAND.getId().getPath(),
            () -> new BlockEntityType<>(ProofStand.Trial::new, CofireBlocks.PROOF_STAND.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RainLamp.Seed>> SEED = REGISTRY.register(CofireBlocks.RAIN_LAMP.getId().getPath(),
            () -> new BlockEntityType<>(RainLamp.Seed::new, CofireBlocks.RAIN_LAMP.get()));
}

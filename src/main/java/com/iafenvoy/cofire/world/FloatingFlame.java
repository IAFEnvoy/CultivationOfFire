package com.iafenvoy.cofire.world;

import com.iafenvoy.cofire.item.FlameEgg;
import com.iafenvoy.cofire.talisman.RainLamp;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;

public final class FloatingFlame extends Entity {
    private static final EntityDataAccessor<String> KEY = SynchedEntityData.defineId(FloatingFlame.class, EntityDataSerializers.STRING);

    public FloatingFlame(EntityType<? extends FloatingFlame> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KEY, "cofire:rain");
    }

    public Identifier flameId() {
        return Identifier.parse(this.entityData.get(KEY));
    }

    public void setFlame(Identifier id) {
        this.entityData.set(KEY, id.toString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        input.read("flame", Identifier.CODEC).ifPresent(this::setFlame);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("flame", Identifier.CODEC, this.flameId());
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        Identifier id = this.flameId();
        return Flame.lookup(this.level().registryAccess(), id).map(f -> FlameEgg.stack(id, f)).orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean hurtServer(@NonNull ServerLevel level, DamageSource source, float damage) {
        if (!(source.getEntity() instanceof Player p) || !p.isCreative()) return false;
        if (!WorldAccess.allows(level, p, this.blockPosition(), FormationProtection.Action.BREAK)) return false;
        this.discard();
        return true;
    }

    @Override
    public @NonNull InteractionResult interact(@NonNull Player player, @NonNull InteractionHand hand, @NonNull Vec3 hit) {
        if (!this.level().isClientSide()) {
            Identifier id = this.flameId();
            Flame.lookup(this.level().registryAccess(), id).ifPresent(flame -> {
                if (player.isCreative() && player.getItemInHand(hand).is(Items.GLASS_BOTTLE)
                        && player.getInventory().getFreeSlot() >= 0)
                    player.getInventory().add(RainLamp.vial(id, flame));
                else player.sendSystemMessage(RainLamp.describe(player, id, flame));
            });
        }
        return InteractionResult.SUCCESS;
    }
}

package com.iafenvoy.cofire.voyage;

import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

public final class DepositSlip extends Item {
    public DepositSlip(Properties properties){super(properties);}
    public static void issue(ServerPlayer owner,BlockPos pos,int slot,ItemStack goods){
        var slip=CofireItems.WRIT_STORE.get().getDefaultInstance();
        CustomData.update(DataComponents.CUSTOM_DATA,slip,t->{
            t.putString("cofire:depositor",owner.getStringUUID());
            t.putLong("cofire:store",pos.asLong());
            t.putInt("cofire:slot",slot);
            t.putString("cofire:goods",BuiltInRegistries.ITEM.getKey(goods.getItem()).toString());
        });
        if(!owner.getInventory().add(slip))owner.drop(slip,false);
    }
    @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
        return inspect(player,hand,null);
    }
    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext ctx){
        if(ctx.getPlayer()==null || !ctx.getPlayer().isShiftKeyDown())return InteractionResult.PASS;
        return inspect(ctx.getPlayer(),ctx.getHand(),ctx.getClickedPos());
    }
    private static InteractionResult inspect(Player user,InteractionHand hand,BlockPos clicked){
        if(!(user instanceof ServerPlayer p))return InteractionResult.SUCCESS;
        var slip=p.getItemInHand(hand);
        var data=slip.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        int slot=data.getIntOr("cofire:slot",-1);
        if(!p.getStringUUID().equals(data.getStringOr("cofire:depositor","")) || !data.contains("cofire:store") || slot<0){
            p.sendSystemMessage(Component.translatable("cofire.freight.invalid"));
            return InteractionResult.SUCCESS;
        }
        var pos=BlockPos.of(data.getLongOr("cofire:store",0));
        var level=p.level();
        if(level.dimension()!=Level.OVERWORLD || !pos.equals(clicked)){
            p.sendSystemMessage(Component.translatable("cofire.freight.store",pos.toShortString(),slot+1));
            return InteractionResult.SUCCESS;
        }
        if(!p.isAlive() || p.isSpectator() || !p.isWithinBlockInteractionRange(pos,0) || !level.mayInteract(p,pos)
                || FormationProtection.prevented(level,FormationProtection.Action.INTERACT,pos,p.getUUID())
                || !(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel) || slot>=barrel.getContainerSize()
                || barrel.getLootTable()!=null || !barrel.canOpen(p))return InteractionResult.FAIL;
        var goods=barrel.getItem(slot);
        if(goods.isEmpty() || !BuiltInRegistries.ITEM.getKey(goods.getItem()).toString().equals(data.getStringOr("cofire:goods",""))){
            slip.shrink(1);
            p.sendSystemMessage(Component.translatable("cofire.freight.closed"));
        }else p.sendSystemMessage(Component.translatable("cofire.freight.present",slot+1,goods.getHoverName(),goods.getCount()));
        return InteractionResult.SUCCESS;
    }
}

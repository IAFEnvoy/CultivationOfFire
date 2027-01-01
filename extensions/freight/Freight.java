package com.iafenvoy.cofire.voyage;

import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.mxt.runtime.formation.FormationProtection;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Independent-world freight. No voucher ever creates goods or grants access. */
public final class Freight {
    private static final String SURVEY="cofire:survey", LOAD="cofire:freight", DOC="cofire:waybill";

    public static void register(){
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,PlayerInteractEvent.RightClickBlock.class,Freight::use);
    }
    private static void say(ServerPlayer p,String key,Object... args){
        p.sendSystemMessage(Component.translatable("cofire.freight."+key,args));
    }
    private static String dimension(ServerPlayer p){return p.level().dimension().identifier().toString();}
    private static void give(ServerPlayer p,ItemStack item,CompoundTag data){
        CustomData.update(DataComponents.CUSTOM_DATA,item,t->t.put(DOC,data.copy()));
        if(!p.getInventory().add(item))p.drop(item,false);
    }
    private static void use(PlayerInteractEvent.RightClickBlock e){
        var user=e.getEntity();
        if(e.getHand()!=InteractionHand.MAIN_HAND || !user.isShiftKeyDown() || user.isSpectator())return;
        var main=user.getMainHandItem();
        var off=user.getOffhandItem();
        boolean survey=main.is(CofireItems.REED_PAPER.get()) && off.is(CofireItems.CINNABAR_MATERIAL.get());
        boolean map=main.is(CofireItems.TEXT_ROAD.get()),pass=main.is(CofireItems.WRIT_PASS.get());
        if(!survey && !map && !pass && !main.is(CofireItems.WRIT_BILL.get()))return;
        var at=e.getPos();
        var block=e.getLevel().getBlockState(at);
        boolean table=block.is(Blocks.CRAFTING_TABLE);
        if(!block.is(Blocks.BARREL) && !(table && survey))return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if(!(user instanceof ServerPlayer p) || !p.isAlive() || !p.mayBuild())return;
        var level=p.level();
        if(!p.isWithinBlockInteractionRange(at,0) || !level.mayInteract(p,at)
                || FormationProtection.prevented(level,FormationProtection.Action.INTERACT,at,p.getUUID()))return;
        if(table){draw(p,at);return;}
        if(!(level.getBlockEntity(at) instanceof BarrelBlockEntity barrel)
                || barrel.getLootTable()!=null || !barrel.canOpen(p)){say(p,"locked");return;}
        var player=p.getPersistentData();
        if(survey){
            var pending=player.getCompound(LOAD).orElse(null);
            if(pending!=null){
                var previous=pending.getCompound("route").orElse(null);
                if(previous!=null && dimension(p).equals(previous.getStringOr("world",""))
                        && previous.getLongOr("from",Long.MIN_VALUE)==at.asLong()){
                    player.remove(LOAD);
                    say(p,"void");
                    return;
                }
                say(p,"pending");return;
            }
            var route=player.getCompound(SURVEY).orElseGet(CompoundTag::new);
            if(!dimension(p).equals(route.getStringOr("world","")) || route.contains("to")){
                route=new CompoundTag();
                route.putString("world",dimension(p));
                route.putLong("from",at.asLong());
                say(p,"first",at.toShortString());
            }else{
                if(route.getLongOr("from",0)==at.asLong()){say(p,"different");return;}
                route.putLong("to",at.asLong());
                say(p,"second",at.toShortString());
            }
            player.put(SURVEY,route);
            return;
        }
        var doc=main.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(DOC).orElse(null);
        if(doc==null || !doc.contains("from") || !doc.contains("to") || !dimension(p).equals(doc.getStringOr("world",""))){
            say(p,"invalid");return;
        }
        var from=BlockPos.of(doc.getLongOr("from",0));
        var to=BlockPos.of(doc.getLongOr("to",0));
        if(map){
            say(p,"route",from.toShortString(),to.toShortString());
            if(!at.equals(from))return;
            if(off.isEmpty()){
                var pending=player.getCompound(LOAD).orElse(null);
                if(pending!=null && pending.getCompound("route").filter(doc::equals).isPresent()){
                    player.remove(LOAD);
                    say(p,"void");
                }
                return;
            }
            if(player.contains(LOAD)){
                var previous=player.getCompound(LOAD).flatMap(t->t.getCompound("route")).orElse(null);
                if(previous!=null)say(p,"origin",previous.getStringOr("world",""),BlockPos.of(previous.getLongOr("from",0)).toShortString());
                return;
            }
            if(!off.getItem().canFitInsideContainerItems() || off.has(DataComponents.CONTAINER)
                    || off.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().contains(DOC)){say(p,"loose");return;}
            int paper=p.getInventory().findSlotMatchingItem(CofireItems.REED_PAPER.get().getDefaultInstance());
            if(paper<0){say(p,"paper");return;}
            var encoded=ItemStack.CODEC.encodeStart(p.registryAccess().createSerializationContext(NbtOps.INSTANCE),off).result();
            if(encoded.isEmpty()){say(p,"loose");return;}
            var job=new CompoundTag();
            String id=UUID.randomUUID().toString();
            job.putString("id",id);
            job.put("cargo",encoded.get());
            job.put("route",doc.copy());
            player.put(LOAD,job);
            p.getInventory().getItem(paper).consume(1,p);
            doc.putString("id",id);
            give(p,CofireItems.WRIT_PASS.get().getDefaultInstance(),doc);
            say(p,"signed",off.getHoverName(),off.getCount(),to.toShortString());
            return;
        }
        if(!at.equals(to)){say(p,"destination",to.toShortString());return;}
        if(!pass){
            int slot=doc.getIntOr("slot",-1);
            if(slot<0 || slot>=barrel.getContainerSize()){say(p,"invalid");return;}
            var stored=barrel.getItem(slot);
            int count=doc.getIntOr("count",0);
            if(count<1 || count>99){say(p,"invalid");return;}
            var ops=p.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            int remaining=!stored.isEmpty() && ItemStack.CODEC.encodeStart(ops,stored.copyWithCount(count)).result()
                    .filter(tag->tag.equals(doc.get("cargo"))).isPresent()?stored.getCount():0;
            say(p,"bill",slot+1,count,remaining,count-remaining);
            return;
        }
        var job=player.getCompound(LOAD).orElse(null);
        if(job==null || !job.getStringOr("id","").equals(doc.getStringOr("id","?"))){say(p,"invalid");return;}
        var route=job.getCompound("route").orElse(null);
        doc.remove("id");
        if(!doc.equals(route)){say(p,"invalid");return;}
        var ops=p.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        if(off.isEmpty() || !ItemStack.CODEC.encodeStart(ops,off).result().filter(t->t.equals(job.get("cargo"))).isPresent()){
            say(p,"mismatch");return;
        }
        for(int i=0;i<barrel.getContainerSize();i++){
            if(!barrel.getItem(i).isEmpty() || !barrel.canPlaceItem(i,off) || off.getCount()>Math.min(off.getMaxStackSize(),barrel.getMaxStackSize()))continue;
            doc.putInt("slot",i);
            doc.putInt("count",off.getCount());
            doc.put("cargo",job.get("cargo").copy());
            barrel.setItem(i,off.split(off.getCount()));
            barrel.setChanged();
            player.remove(LOAD);
            main.shrink(1);
            give(p,CofireItems.WRIT_BILL.get().getDefaultInstance(),doc);
            say(p,"done",i+1);
            return;
        }
        say(p,"full");
    }
    private static void draw(ServerPlayer p,BlockPos at){
        var data=p.getPersistentData();
        var survey=data.getCompound(SURVEY).orElse(null);
        if(survey==null || !survey.contains("to") || !dimension(p).equals(survey.getStringOr("world",""))){
            say(p,"different");return;
        }
        long now=p.level().getGameTime();
        if(!survey.contains("ready") || survey.getLongOr("desk",0)!=at.asLong()){
            survey.putLong("desk",at.asLong());
            survey.putLong("ready",now+400);
            data.put(SURVEY,survey);
            say(p,"wait",20);return;
        }
        long left=survey.getLongOr("ready",0)-now;
        if(left>0){say(p,"wait",(left+19)/20);return;}
        survey.remove("desk");
        survey.remove("ready");
        data.remove(SURVEY);
        p.getMainHandItem().consume(1,p);
        p.getOffhandItem().consume(1,p);
        give(p,CofireItems.TEXT_ROAD.get().getDefaultInstance(),survey);
        say(p,"drawn");
    }
}

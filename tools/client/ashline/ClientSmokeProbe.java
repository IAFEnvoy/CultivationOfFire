package dev.codex.clienttest;

import com.mojang.logging.LogUtils;
import com.iafenvoy.cofire.crafting.Workshop;
import com.iafenvoy.cofire.registry.CofireDataComponents;
import com.iafenvoy.cofire.forge.Forge;
import com.iafenvoy.cofire.talisman.BankTrace;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.EntityType;
import com.iafenvoy.mxt.registry.*;
import com.iafenvoy.mxt.data.item.TalismanComponent;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import static net.minecraft.world.InteractionHand.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/** Isolated 26.1.2 client regression. Loaded only through the testMod init script. */
@EventBusSubscriber(modid = "cofire_test", value = Dist.CLIENT)
public final class ClientSmokeProbe {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SCENARIO = System.getProperty("codex.scenario","ashline");
    private static final boolean UPDATE=SCENARIO.equals("waterupdate");
    private static final boolean WATER=UPDATE || SCENARIO.equals("water");
    private static int bathLevel(Minecraft mc){
        return mc.level.getBlockState(site.east()).getValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL);
    }
    private static final boolean PAN=SCENARIO.equals("pan");
    private static final boolean VESSEL=PAN || SCENARIO.equals("pot");
    private static final boolean BANK = "bank".equals(SCENARIO);
    private static final boolean GROUND=SCENARIO.equals("ground");
    private static final boolean WARD=GROUND || SCENARIO.equals("shell");
    private static final String PAPER = GROUND?"ink_silk":BANK?"ink_foil":"ink_paper";
    private static final String DESIGN = WARD?"sg_"+SCENARIO:BANK?"bank_trace":"ash_wall";
    private static BlockPos shore;
    private static final long TIMEOUT_NANOS = 160_000_000_000L;
    private static final AtomicInteger SCREENSHOTS = new AtomicInteger();
    private static int stage;
    private static int ticks;
    private static long started;
    private static boolean finished;
    private static boolean completing;
    private static CompletableFuture<Void> serverWork;

    private ClientSmokeProbe() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("codex.clientSmoke") || finished) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (started == 0L) started = System.nanoTime();
        try {
            minecraft.options.pauseOnLostFocus = false;
            if (System.nanoTime() - started > (SCENARIO.equals("chimesave")?360_000_000_000L:SCENARIO.equals("soul")?850_000_000_000L:SCENARIO.equals("core")?550_000_000_000L:(SCENARIO.equals("fishing") || SCENARIO.equals("paper") || SCENARIO.equals("firstbreath") || SCENARIO.equals("geode") || SCENARIO.equals("foundation") || SCENARIO.equals("bullion") || SCENARIO.equals("mint") || SCENARIO.equals("provisions") || SCENARIO.equals("grotto"))?300_000_000_000L:TIMEOUT_NANOS))
                throw new AssertionError("Timeout, stage=" + stage + ", screen=" + minecraft.screen);
            if (serverWork != null) {
                if (!serverWork.isDone()) return;
                serverWork.join();
                serverWork = null;
            }
            if (completing) {
                if (SCREENSHOTS.get() != 0) return;
                finished = true;
                LOGGER.info("CLIENT_SMOKE_PASS scenario={}", SCENARIO);
                minecraft.stop();
                return;
            }
            if (minecraft.player == null || minecraft.level == null) return;
            ticks++;
            if(SCENARIO.equals("shaft")) shaft(minecraft); else if(SCENARIO.equals("ascent")) ascent(minecraft); else if(SCENARIO.equals("bullion")) bullion(minecraft); else if(SCENARIO.equals("provisions")) provisions(minecraft); else if(SCENARIO.equals("grotto")) grotto(minecraft); else if(SCENARIO.equals("hunt")) hunt(minecraft); else if(SCENARIO.equals("soul")) soul(minecraft); else if(SCENARIO.equals("mint")) mint(minecraft); else if(SCENARIO.equals("foundation") || SCENARIO.equals("core")) breakthrough(minecraft,SCENARIO.equals("core")); else if(SCENARIO.equals("iron")) naturalIron(minecraft); else if(SCENARIO.equals("geode")) geode(minecraft); else if(SCENARIO.equals("firstbreath")) firstBreath(minecraft); else if(SCENARIO.equals("paper")) paper(minecraft); else if(SCENARIO.equals("charcoal")) charcoal(minecraft); else if(SCENARIO.equals("survival")) survival(minecraft); else if(SCENARIO.equals("guard")) guard(minecraft); else if(SCENARIO.equals("patch")) patch(minecraft); else if(SCENARIO.equals("sail")) sail(minecraft); else if(SCENARIO.equals("blade")) blade(minecraft); else if(SCENARIO.equals("lens")) lens(minecraft); else if(SCENARIO.equals("alloy")) alloy(minecraft); else if(SCENARIO.equals("trial")) trial(minecraft); else if(SCENARIO.equals("fishing")) fishing(minecraft); else if(SCENARIO.equals("fauna")) fauna(minecraft); else if(SCENARIO.equals("divert")) divert(minecraft); else if(SCENARIO.equals("mudtrail")) mudtrail(minecraft); else if(SCENARIO.equals("silkdesk") || SCENARIO.equals("wetdesk") || SCENARIO.equals("bridgedesk") || SCENARIO.equals("handdesk") || SCENARIO.equals("splitdesk") || SCENARIO.equals("desk") || SCENARIO.equals("darkdesk")) desk(minecraft); else if(SCENARIO.equals("chimesave") || SCENARIO.equals("chimeresume")) chimeSave(minecraft); else if(SCENARIO.equals("chime")) chime(minecraft); else if(SCENARIO.equals("stepdesk")) stepDesk(minecraft); else if(SCENARIO.equals("bowdesk")) bowDesk(minecraft); else if(SCENARIO.equals("hookdesk")) hookDesk(minecraft); else if(SCENARIO.equals("jawdesk") || SCENARIO.equals("tongsdesk")) tongsDesk(minecraft); else if(SCENARIO.startsWith("glaze")) glaze(minecraft); else if(SCENARIO.equals("stations")) stations(minecraft); else if(SCENARIO.equals("brine")) brine(minecraft); else if(SCENARIO.equals("winter")) winter(minecraft); else if(SCENARIO.equals("course")) course(minecraft); else if(SCENARIO.equals("index")) index(minecraft); else if(SCENARIO.equals("treasures")) treasures(minecraft); else if(SCENARIO.startsWith("flame")) flame(minecraft); else if(SCENARIO.equals("library") || SCENARIO.equals("reader")) library(minecraft); else if(SCENARIO.equals("keel")) keel(minecraft); else if(BUOY || PLUMB || SCENARIO.equals("pole")) pole(minecraft); else if(SCENARIO.startsWith("watch")) watch(minecraft); else if(VEIL || SCENARIO.equals("inner")) inner(minecraft); else if(VESSEL || WATER || SCENARIO.equals("forge")) forge(minecraft); else runScenario(minecraft);
        } catch (Throwable failure) {
            finished = true;
            LOGGER.error("CLIENT_SMOKE_FAIL scenario=" + SCENARIO + " stage=" + stage
                    + " screen=" + minecraft.screen, failure);
            minecraft.stop();
        }
    }

    static BlockPos site;
    static SmallFireball front,side;
    static Identifier id(String name){return Identifier.parse("cofire:"+name);}
    static boolean active(net.minecraft.world.entity.LivingEntity p){
        return p.hasEffect(BuiltInRegistries.MOB_EFFECT.getOrThrow(ResourceKey.create(net.minecraft.core.registries.Registries.MOB_EFFECT,id("ash_wall"))));
    }
    static void hit(Minecraft mc,BlockPos target,double x,double y,double z){
        var p=mc.player;
        Vec3 delta=Vec3.atLowerCornerOf(target).add(x,y,z).subtract(p.getEyePosition());
        p.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        p.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
        var ray=(BlockHitResult)p.pick(4.5,1,false);
        check(ray.getBlockPos().equals(target) && ray.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK,"ray "+ray.getLocation()+" "+ray.getDirection());
        mc.gameMode.useItemOn(p,MAIN_HAND,ray);
    }
    static SmallFireball shoot(ServerPlayer p,double offset){
        var fire=new SmallFireball(EntityType.SMALL_FIREBALL,p.level());
        fire.setPos(p.position().add(offset,1.2,4));
        fire.setDeltaMovement(0,0,-.35);
        p.level().addFreshEntity(fire);
        return fire;
    }
    static double balance,regen,spent;
    static int payments;
    static ServerPlayer observed;
    @SubscribeEvent
    public static void account(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
        if(observed==null)return;
        double value=qi(observed);
        double delta=value-balance;
        if(delta<0){
            spent+=regen-delta;
            payments++;
            LOGGER.info("Seal tick {} -> {}, prior regen {}",balance,value,regen);
        }else regen=delta;
        balance=value;
    }
    static double qi(ServerPlayer user){
        var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("heti")));
        return user.getData(SaturnAttachments.RESOURCE_HOLDER).get(realm.value().aura().value().resource());
    }
    static int stroke;
    static String path=WARD?(GROUND?"12365478":"4123658"):BANK?"8541258":"8W41v563v";
    static java.util.UUID batch;
    static ItemStack item(String name){return BuiltInRegistries.ITEM.getOptional(id(name)).orElseThrow().getDefaultInstance();}
    static void select(Minecraft mc,int index){mc.player.getInventory().setSelectedSlot(index);}
    static void center(Minecraft mc,BlockPos block){hit(mc,block,.5,1,.5);}
    private static volatile com.iafenvoy.cofire.forge.Forge snapshot;
    static void readForge(){
        server(user->snapshot=((com.iafenvoy.cofire.forge.ForgeBench.Job)user.level().getBlockEntity(site)).inspect().forge().orElseThrow());
    }
    static int preQuench;
    static int delivered;
    static double deliveryBalance;
    static AutoCloseable watch;
    static void camp(Minecraft mc){hit(mc,site.south().west(),.5,.4375,.5);}
    static void forge(Minecraft mc){
        if(mc.screen!=null)return;
        var p=mc.player;
        if(ticks%80==0) LOGGER.info("FORGE_WAIT {} {} {}",stage,p.getMainHandItem(),snapshot);
        if(ticks>420)throw new AssertionError("forge timeout "+stage);
        switch(stage){
            case 0 -> {
                if(ticks<20)return;
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    site=user.blockPosition().north(2);
                    var level=user.level();
                    level.setBlockAndUpdate(site,BuiltInRegistries.BLOCK.getOptional(id("forge_bench")).orElseThrow().defaultBlockState());
                    level.setBlockAndUpdate(site.west(),Blocks.FURNACE.defaultBlockState());
                    level.setBlockAndUpdate(site.east(),WATER?Blocks.WATER_CAULDRON.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL,3):Blocks.CAULDRON.defaultBlockState());
                    level.setBlockAndUpdate(site.east(2),BuiltInRegistries.BLOCK.getOptional(id("proof_stand")).orElseThrow().defaultBlockState());
                    var resource=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA,id("hearth"))).value().resource();
                    user.getData(SaturnAttachments.RESOURCE_HOLDER).set(resource,40);
                    if(VESSEL){
                        level.setBlockAndUpdate(site.south().west(),Blocks.CAMPFIRE.defaultBlockState());
                        level.setBlockAndUpdate(site.south().east(2),Blocks.WATER_CAULDRON.defaultBlockState());
                        user.getInventory().setItem(5,Items.DANDELION.getDefaultInstance());
                        user.getInventory().setItem(6,Items.SWEET_BERRIES.getDefaultInstance());
                    }
                    user.getInventory().setItem(0,item("billet"));
                    user.getInventory().setItem(1,Items.STICK.getDefaultInstance());
                    user.getInventory().setItem(2,Items.SHEARS.getDefaultInstance());
                    user.getInventory().setItem(3,WATER?Items.GLASS_BOTTLE.getDefaultInstance():item("quench_oil").copyWithCount(2));
                    user.inventoryMenu.broadcastChanges();
                });advance();
            }
            case 1 -> {if(!p.getMainHandItem().is(item("billet").getItem())||ticks<8)return;center(mc,site);advance();}
            case 2 -> {if(!p.getMainHandItem().isEmpty())return;select(mc,1);advance();}
            case 3 -> {if(ticks<5)return;hit(mc,site,.125,1,.16);advance();}
            case 4 -> {
                if(snapshot==null||snapshot.secondsLeft()>118){readForge();return;}
                check(snapshot.west()==130 && snapshot.heat()==30 && snapshot.east()==20,"local heat and conduction");
                screenshot(mc,"west.png");hit(mc,site,.875,1,.16);advance();
            }
            case 5 -> {
                if(snapshot.coldest()<620){readForge();return;}
                check(snapshot.peak()<=780,"plastic window "+snapshot);
                screenshot(mc,"plastic.png");hit(mc,site,.875,1,.84);advance();
            }
            case 6 -> {if(ticks<10)return;select(mc,0);advance();}
            case 7 -> {if(ticks<6)return;if(!VESSEL)center(mc,site);advance();}
            case 8 -> {if(ticks<5)return;hit(mc,site,.16,1,.5);advance();}
            case 9 -> {
                if(ticks<25){readForge();return;}
                check((VESSEL?snapshot.left()==1:snapshot.tip()==5) && snapshot.strain().west()==1,"light press on front");
                select(mc,2);stage=50;ticks=0;
            }
            case 50 -> {if(ticks<6)return;center(mc,site);advance();}
            case 51 -> {
                if(ticks<6){readForge();return;}
                check(snapshot.strain().flipped(),"turned with shears");
                select(mc,0);advance();
            }
            case 52 -> {if(ticks<6)return;hit(mc,site,.84,1,.5);stage=10;ticks=0;}
            case 10 -> {
                if(ticks<30){readForge();return;}
                check((VESSEL?!snapshot.welded() && snapshot.left()==1 && snapshot.right()==1 && snapshot.strain().east()==-1
                        :snapshot.welded() && snapshot.tip()==5 && snapshot.heel()==7 && snapshot.strain().center()==-1)
                        && snapshot.strain().west()==1 && snapshot.stress()==2,"independent opposite forces");
                screenshot(mc,"bent.png");stage=53;ticks=0;
            }
            case 53 -> {
                if(snapshot.stress()==2){readForge();return;}
                check(snapshot.stress()==1 && (VESSEL?snapshot.strain().east():snapshot.strain().center())==-1,"first zone relaxed");
                screenshot(mc,"first.png");
                if(WATER){
                    select(mc,2);stage=90;ticks=0;return;
                }
                advance();
            }
            case 90 -> {if(ticks<5)return;center(mc,site);advance();}
            case 91 -> {if(ticks<5)return;select(mc,1);advance();}
            case 92 -> {if(ticks<5)return;hit(mc,site,.375,1,.16);advance();}
            case 93 -> {
                if(snapshot.heat()<=snapshot.west()){readForge();return;}
                hit(mc,site,.875,1,.84);stage=54;ticks=0;
            }
            case 54 -> {
                if(snapshot.stress()>(WATER?1:0)){readForge();return;}
                if(WATER)check(snapshot.strain().west()==0 && snapshot.strain().center()==-1
                        && snapshot.heat()==snapshot.peak() && !snapshot.strain().flipped(),"reserved center "+snapshot);
                if(!WATER)check(snapshot.peak()<=780 && snapshot.coldest()>=620,"balanced and plastic");
                preQuench=snapshot.peak();screenshot(mc,"hold.png");select(mc,3);stage=11;ticks=0;
            }
            case 11 -> {
                if(ticks<(WATER?2:6))return;
                hit(mc,site,.84,1,.16);advance();
            }
            case 12 -> {
                if(ticks<(WATER?8:26))return;
                if(WATER)check(bathLevel(mc)==3 && p.getMainHandItem().is(Items.GLASS_BOTTLE),"water preview");
                else check(p.getMainHandItem().getCount()==2,"preview kept oil");
                if(UPDATE){
                    if(!notice.startsWith("Preview · 1 water level"))return;
                    screenshot(mc,"preview.png");stage=94;ticks=0;return;
                }
                screenshot(mc,"preview.png");
                hit(mc,site,.84,1,.16);stage=55;ticks=0;
            }
            case 94 -> {
                if(snapshot.peak()==preQuench){readForge();return;}
                check(snapshot.stress()==1,"strain held until new forecast");
                preQuench=snapshot.peak();
                hit(mc,site,.84,1,.16);advance();
            }
            case 95 -> {
                if(!notice.contains("Changed · No cost yet") || ticks<8)return;
                check(bathLevel(mc)==3 && notice.contains("/"+(preQuench-300)+"/")
                        && notice.contains("Front 0/0/0"),"revised forecast "+notice);
                screenshot(mc,"updated.png");
                hit(mc,site,.84,1,.16);stage=55;ticks=0;
            }
            case 55 -> {
                if(ticks<6){readForge();return;}
                if(WATER)check(snapshot.peak()==preQuench-300 && snapshot.stress()==0 && bathLevel(mc)==2,
                        "water quench "+snapshot);
                else check(snapshot.peak()==preQuench-180 && snapshot.stress()==0 && p.getMainHandItem().getCount()==1,"oil drop and debit "+snapshot+" "+p.getMainHandItem());
                check(p.getInventory().countItem(Items.GLASS_BOTTLE)==1,"bottle returned");
                hit(mc,site,.84,1,.16);advance();
            }
            case 56 -> {
                if(ticks<7)return;
                check(p.getMainHandItem().getCount()==1 && (!WATER || bathLevel(mc)==2),"replay refused");
                select(mc,4);advance();
            }
            case 57 -> {
                if(snapshot.peak()>=60){readForge();return;}
                check(ticks>=(WATER?150:230) && snapshot.stress()==0 && p.getMainHandItem().isEmpty(),"real air cooldown "+ticks);
                screenshot(mc,"cooled.png");
                if(VESSEL && !PAN)hit(mc,site,.16,1,.84);stage=13;ticks=0;
            }
            case 13 -> {if(ticks<8)return;hit(mc,site,.84,1,.84);stage=60;ticks=0;}
            case 60 -> {
                if(p.getMainHandItem().isEmpty())return;
                check(p.getMainHandItem().is(item("billet").getItem()),"bench returned untested billet");
                if(VESSEL)check(Workshop.inspect(p.getMainHandItem()).forge().orElseThrow().sealed()==!PAN,"divider choice");
                batch=Workshop.inspect(p.getMainHandItem()).batch().orElseThrow();
                center(mc,site.east(2));advance();
            }
            case 61 -> {
                if(!p.getMainHandItem().isEmpty() || ticks<6)return;
                hit(mc,site.east(2),.2,1,.5);advance();
            }
            case 62 -> {
                if(ticks<10)return;
                screenshot(mc,"west_load.png");hit(mc,site.east(2),.8,1,.5);advance();
            }
            case 63 -> {
                if(ticks<44)return;
                server(user->{
                    var rig=(com.iafenvoy.cofire.forge.ProofStand.Trial)user.level().getBlockEntity(site.east(2));
                    check(rig.sides()==3 && rig.elapsed()>0 && rig.elapsed()<60 && rig.inspect().batch().orElseThrow().equals(batch),"both ends loaded");
                });
                screenshot(mc,"balance.png");center(mc,site.east(2));advance();
            }
            case 64 -> {
                if(ticks<24)return;
                check(p.getMainHandItem().isEmpty(),"early delivery refused");
                server(user->{
                    balance=qi(user);
                    watch=Workshop.subscribe(event->{
                        if(event.batch().equals(batch)){
                            delivered++;
                            deliveryBalance=qi(user);
                        }
                    });
                });
                center(mc,site.east(2));stage=14;ticks=0;
            }
            case 14 -> {
                if(p.getMainHandItem().isEmpty() || ticks<12)return;
                String product=PAN?"single_pan":VESSEL?"double_pot":"smoke_sword";
                check(p.getMainHandItem().is(item(product).getItem()) && p.getMainHandItem().has(MxtDataComponents.QUALITY),"finished "+product);
                check(p.getMainHandItem().get(MxtDataComponents.QUALITY).is(id(PAN?"high":"perfect")),"delivery grade");
                server(user->{
                    try{watch.close();}catch(Exception e){throw new IllegalStateException(e);}
                    check(delivered==1 && Math.abs(balance-deliveryBalance-18)<.0001,"one delivery cost "+balance+" -> "+deliveryBalance);
                    check(java.util.Collections.frequency(com.iafenvoy.cofire.crafting.CraftJournal.of(user).recent(),batch)==1,"single forge journal entry");
                });
                if(UPDATE)check(notice.equals("Balance test passed · Smokeridge Sword"),"English delivery "+notice);
                screenshot(mc,"sword.png");advance();
            }
            case 15 -> {
                if(!VESSEL){complete();return;}
                select(mc,5);advance();
            }
            case 16,20 -> {
                if(ticks<6)return;
                mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
                        net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,BlockPos.ZERO,net.minecraft.core.Direction.DOWN));
                advance();
            }
            case 17,21 -> {
                if(!p.getOffhandItem().is(stage==17?Items.DANDELION:Items.SWEET_BERRIES))return;
                select(mc,4);advance();
            }
            case 18,22 -> {if(ticks<6)return;camp(mc);advance();}
            case 19 -> {
                if(Workshop.inspect(p.getMainHandItem()).brewing()!=1 || ticks<6)return;
                camp(mc);stage=27;ticks=0;
            }
            case 27 -> {
                if(Workshop.inspect(p.getMainHandItem()).brewing()!=2)return;
                select(mc,6);stage=20;ticks=0;
            }
            case 23 -> {
                if(Workshop.inspect(p.getMainHandItem()).brewing()!=3 || ticks<6)return;
                check(p.getOffhandItem().isEmpty(),"herbs consumed");
                camp(mc);advance();
            }
            case 24 -> {
                if(Workshop.inspect(p.getMainHandItem()).brewing()!=4 || ticks<8)return;
                screenshot(mc,"set.png");camp(mc);advance();
            }
            case 25 -> {
                if(ticks<12)return;
                check(Workshop.inspect(p.getMainHandItem()).brewing()==(PAN?5:4),"extra firing "+SCENARIO);
                screenshot(mc,"extra.png");
                hit(mc,site.south().east(2),.14,1,.5);advance();
            }
            case 26 -> {
                if(ticks<12 || p.getOffhandItem().isEmpty())return;
                var out=p.getOffhandItem();
                if(PAN)check(out.is(MxtItems.ALCHEMY_DREGS.get()),"pan scorched");
                else check(out.has(MxtDataComponents.PILL) && out.get(MxtDataComponents.PILL).pill().orElseThrow().is(id("dew")),"double pot dew");
                check(Workshop.inspect(p.getMainHandItem()).brewing()==0,"vessel reset");
                screenshot(mc,"dose.png");complete();
            }
        }
    }

    private static net.minecraft.client.KeyMapping inspectKey;
    private static final boolean VEIL=SCENARIO.equals("veil");
    private static net.minecraft.world.entity.animal.bee.Bee guardBee;
    private static int reports;
    // Continuation of the seed 1 shoreline run. All actions use client inputs.
    private static final BlockPos TREE=new BlockPos(161,71,157), TABLE=new BlockPos(158,71,153), KILN=new BlockPos(159,70,152);
    private static int findSlot(Minecraft mc,net.minecraft.world.item.Item item){
        var slots=mc.player.containerMenu.slots;
        for(int i=slots.size()-36;i<slots.size();i++)if(slots.get(i).getItem().is(item))return i;
        return -1;
    }
    private static void clickSlot(Minecraft mc,int index,int button,boolean quick){
        mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId,index,button,
                quick?net.minecraft.world.inventory.ContainerInput.QUICK_MOVE:net.minecraft.world.inventory.ContainerInput.PICKUP,mc.player);
    }
    private static void spread(Minecraft mc,net.minecraft.world.item.Item item,int... cells){
        int from=findSlot(mc,item);
        check(from>=0,"material "+item);
        clickSlot(mc,from,0,false);
        for(int cell:cells)clickSlot(mc,cell,1,false);
        if(!mc.player.containerMenu.getCarried().isEmpty())clickSlot(mc,from,0,false);
    }
    private static void faceNatural(Minecraft mc,BlockPos pos){
        var d=pos.getCenter().subtract(mc.player.getEyePosition());
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        mc.player.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
    }
    private static void mineNatural(Minecraft mc,BlockPos pos){
        faceNatural(mc,pos);
        var hit=mc.player.pick(4.5,1,false);
        mc.options.keyAttack.setDown(hit instanceof net.minecraft.world.phys.BlockHitResult b &&
                (b.getBlockPos().equals(pos)||mc.level.getBlockState(b.getBlockPos()).is(net.minecraft.tags.BlockTags.LEAVES)));
    }
    private static void interactNatural(Minecraft mc,BlockPos pos,net.minecraft.world.item.Item item){
        if(item!=null){
            int index=findSlot(mc,item);
            check(index>=36,"hotbar "+item+" slot "+index);
            select(mc,index-36);
        }
        faceNatural(mc,pos);
        if(ticks%10!=0)return;
        if(mc.player.pick(4.5,1,false) instanceof net.minecraft.world.phys.BlockHitResult b && b.getBlockPos().equals(pos))
            mc.gameMode.useItemOn(mc.player,MAIN_HAND,b);
    }
    private static final BlockPos CANE=new BlockPos(281,63,109), CANE_TABLE=new BlockPos(282,64,109);
    private static final int[][] SHORE_PATH={{162,153},{180,146},{201,138},{249,103},{259,94},{279,96},{280,108}};
    private static int leg;
    private static boolean walkShore(Minecraft mc,double x,double z,double stop){
        var p=mc.player;
        double dx=x-p.getX(),dz=z-p.getZ();
        boolean walk=Math.hypot(dx,dz)>stop;
        p.setYRot((float)Math.toDegrees(Math.atan2(-dx,dz)));
        p.setXRot(10);
        mc.options.keyUp.setDown(walk);
        mc.options.keyJump.setDown(p.isInWater() || walk && p.horizontalCollision && p.onGround());
        return !walk;
    }
    private static void paper(Minecraft mc){
        var p=mc.player;
        var menu=p.containerMenu;
        if(ticks%100==0)LOGGER.info("PAPER stage={} leg={} pos={} cane={} hand={} screen={}",stage,leg,p.position(),
                p.getInventory().countItem(Items.SUGAR_CANE),p.getMainHandItem(),mc.screen);
        if(ticks>(stage==2?2500:400) || !p.isAlive())throw new AssertionError("paper stage "+stage+" leg "+leg+" "+p.position());
        if(ticks<6)return;
        switch(stage){
            case 0 -> {
                if(ticks<50 || mc.screen!=null)return;
                check(!p.isCreative() && findSlot(mc,Items.CHARCOAL)>=0 && findSlot(mc,Items.PAPER)<0
                    && findSlot(mc,Items.SUGAR_CANE)<0,"resume from charcoal");
                select(mc,0);
                advance();
            }
            case 1 -> {
                if(!mc.level.getBlockState(TABLE).isAir()){mineNatural(mc,TABLE);return;}
                mc.options.keyAttack.setDown(false);
                if(findSlot(mc,Items.CRAFTING_TABLE)<0){walkShore(mc,158.5,153.5,.15);return;}
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);
                screenshot(mc,"pack.png");advance();
            }
            case 2 -> {
                int[] goal=SHORE_PATH[leg];
                if(walkShore(mc,goal[0]+.5,goal[1]+.5,leg==6?.6:1.1)){
                    if(leg==3)screenshot(mc,"sea.png");
                    if(++leg==SHORE_PATH.length)advance();
                }
            }
            case 3 -> {
                faceNatural(mc,CANE);
                if(ticks==12)screenshot(mc,"cane.png");
                if(ticks>18 && mc.level.getBlockState(CANE).is(net.minecraft.world.level.block.Blocks.SUGAR_CANE)){
                    mineNatural(mc,CANE);return;
                }
                mc.options.keyAttack.setDown(false);
                if(ticks<20)return;
                if(p.getInventory().countItem(Items.SUGAR_CANE)>=3){
                    mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);advance();return;
                }
                var drops=mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(5),
                        ent->ent.getItem().is(Items.SUGAR_CANE));
                if(!drops.isEmpty())walkShore(mc,drops.getFirst().getX(),drops.getFirst().getZ(),.2);
                else walkShore(mc,281.5,109.5,.25);
            }
            case 4 -> {
                if(walkShore(mc,281.5,109.5,.35)&&p.onGround()){
                    mc.options.keyJump.setDown(false);advance();
                }
            }
            case 5 -> {
                if(mc.level.getBlockState(CANE_TABLE).is(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE)){advance();return;}
                interactNatural(mc,CANE_TABLE.below(),Items.CRAFTING_TABLE);
            }
            case 6 -> {
                if(menu instanceof net.minecraft.world.inventory.CraftingMenu){advance();return;}
                interactNatural(mc,CANE_TABLE,null);
            }
            case 7 -> {spread(mc,Items.SUGAR_CANE,1,2,3);advance();}
            case 8 -> {
                if(!menu.getSlot(0).getItem().is(Items.PAPER))return;
                screenshot(mc,"sheets.png");clickSlot(mc,0,0,true);advance();
            }
            case 9 -> {
                if(menu!=p.inventoryMenu){p.closeContainer();return;}
                server(user->check(user.getInventory().countItem(Items.PAPER)==3 &&
                        user.getInventory().countItem(Items.CHARCOAL)==1,"three sheets with charcoal intact"));
                advance();
            }
            case 10 -> complete();
        }
    }

    private static final int[][] FOREST_PATH={{281,116},{287,116},{287,129},{317,129},{317,159},{349,159},{349,171},{355,171},{355,180}};
    private static void firstBreath(Minecraft mc){
        var p=mc.player;
        var menu=p.inventoryMenu;
        var manual=item("manual").getItem();
        if(ticks%100==0)LOGGER.info("BREATH stage={} leg={} pos={} hand={} screen={}",stage,leg,p.position(),p.getMainHandItem(),mc.screen);
        if(ticks>1800 || !p.isAlive())throw new AssertionError("breath stage "+stage+" leg "+leg+" "+p.position());
        if(ticks<8)return;
        switch(stage){
            case 0 -> {
                if(ticks<50 || mc.screen!=null)return;
                check(!p.isCreative() && p.getInventory().countItem(Items.PAPER)==3 && findSlot(mc,Items.CHARCOAL)>=0
                        && findSlot(mc,Items.LEATHER)<0 && findSlot(mc,manual)<0,"resume from paper");
                select(mc,findSlot(mc,Items.WOODEN_PICKAXE)-36);
                advance();
            }
            case 1 -> {
                var goal=FOREST_PATH[leg];
                if(walkShore(mc,goal[0]+.5,goal[1]+.5,.34) && ++leg==FOREST_PATH.length){
                    screenshot(mc,"pasture.png");advance();
                }
            }
            case 2 -> {
                if(findSlot(mc,Items.LEATHER)>=0){
                    mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);
                    screenshot(mc,"hide.png");advance();return;
                }
                var drops=mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(15),
                        ent->ent.getItem().is(Items.LEATHER));
                if(!drops.isEmpty()){
                    var drop=drops.getFirst();
                    walkShore(mc,drop.getX(),drop.getZ(),.2);return;
                }
                var cow=mc.level.getEntitiesOfClass(net.minecraft.world.entity.animal.cow.Cow.class,p.getBoundingBox().inflate(30),
                        ent->ent.isAlive() && !ent.isBaby()).stream().min(java.util.Comparator.comparingDouble(e->p.distanceToSqr(e))).orElse(null);
                if(cow==null)return;
                walkShore(mc,cow.getX(),cow.getZ(),1.4);
                var delta=cow.getBoundingBox().getCenter().subtract(p.getEyePosition());
                p.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
                if(mc.crosshairPickEntity==cow && p.distanceToSqr(cow)<8 && p.getAttackStrengthScale(0)>=.99f){
                    mc.gameMode.attack(p,cow);p.swing(MAIN_HAND);
                }
            }
            case 3 -> {spread(mc,Items.PAPER,1,2,3);spread(mc,Items.LEATHER,4);advance();}
            case 4 -> {
                if(!menu.getSlot(0).getItem().is(Items.BOOK))return;
                clickSlot(mc,0,0,true);advance();
            }
            case 5 -> {
                if(findSlot(mc,Items.BOOK)<0)return;
                spread(mc,Items.BOOK,1);spread(mc,Items.CHARCOAL,2);
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(p));advance();
            }
            case 6 -> {
                if(!menu.getSlot(0).getItem().is(manual))return;
                screenshot(mc,"book.png");clickSlot(mc,0,0,true);advance();
            }
            case 7 -> {
                if(mc.screen!=null){p.closeContainer();return;}
                int n=findSlot(mc,manual);
                if(n<0)return;
                if(n<36)mc.gameMode.handleContainerInput(menu.containerId,n,0,net.minecraft.world.inventory.ContainerInput.SWAP,p);
                select(mc,n<36?0:n-36);advance();
            }
            case 8 -> {
                if(!p.getMainHandItem().is(manual) || !p.onGround())return;
                mc.gameMode.useItem(p,MAIN_HAND);advance();
            }
            case 9 -> {
                if(ticks<300)return;
                server(user->{
                    var aura=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(
                            net.minecraft.resources.ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                    var status=com.iafenvoy.mxt.runtime.cultivation.CultivationService.preview(user,aura,
                            com.iafenvoy.saturn.util.formula.FormulaContext.of(user));
                    check(status.currentRealm()==null && status.progress()>=10,"natural cultivation "+status.progress());
                    check(user.getMainHandItem().is(manual) && user.getInventory().countItem(Items.CHARCOAL)==0,"manual crafted");
                    for(String key:java.util.List.of("natural_manual","meditate"))
                        check(user.getAdvancements().getOrStartProgress(java.util.Objects.requireNonNull(
                                user.level().getServer().getAdvancements().get(id("guide/"+key)))).isDone(),"natural "+key);
                });
                screenshot(mc,"breath.png");advance();
            }
            case 10 -> complete();
        }
    }

    private static int oreLeg;
    private static final int[][] ORE_ROUTE={{429,27,206},{428,28,206},{427,29,206},{427,29,207},{426,29,207},{425,29,207}};
    private static boolean clearStone(Minecraft mc,BlockPos pos){
        if(!mc.level.getBlockState(pos).isAir()){mineNatural(mc,pos);return false;}
        mc.options.keyAttack.setDown(false);return true;
    }
    private static void shaft(Minecraft mc){
        var p=mc.player;
        var menu=p.containerMenu;
        var kiln=new BlockPos(430,26,205);
        if(ticks%80==0)LOGGER.info("SHAFT stage={} leg={} pos={} hit={} raw={} coal={}",stage,oreLeg,p.position(),
                p.pick(4.5,1,false) instanceof BlockHitResult h?h.getBlockPos():null,p.getInventory().countItem(Items.RAW_IRON),p.getInventory().countItem(Items.COAL));
        if(ticks<7)return;
        switch(stage){
            case 0 -> {
                if(ticks<45||mc.screen!=null)return;
                check(!p.isCreative() && findSlot(mc,Items.RAW_IRON)<0 && findSlot(mc,Items.IRON_INGOT)<0,"resume before second iron vein");
                server(user->{
                    var aura=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                    check(user.getData(MxtAttachments.CULTIVATION).realmStage(aura).is(id("zhuji")),"saved foundation");
                });
                equipNatural(mc,Items.STONE_PICKAXE);advance();
            }
            case 1 -> {
                var cell=ORE_ROUTE[oreLeg];
                var pos=new BlockPos(cell[0],cell[1],cell[2]);
                if(oreLeg<3){
                    if(!clearStone(mc,pos.east().above()))return;
                    if(!clearStone(mc,pos)||!clearStone(mc,pos.above()))return;
                }else if(!clearStone(mc,pos.above())||!clearStone(mc,pos))return;
                if(walkShore(mc,cell[0]+.5,cell[2]+.5,.25)&&p.onGround()&&++oreLeg==ORE_ROUTE.length)advance();
            }
            case 2 -> {
                if(!clearStone(mc,new BlockPos(425,31,207)))return;
                if(p.getInventory().countItem(Items.RAW_IRON)<3||p.getInventory().countItem(Items.COAL)<2)return;
                screenshot(mc,"vein.png");advance();
            }
            case 3 -> {if(walkShore(mc,427.5,207.5,.26))advance();}
            case 4 -> {if(walkShore(mc,427.5,206.5,.26))advance();}
            case 5 -> {if(walkShore(mc,430.5,206.5,.27)&&p.onGround())advance();}
            case 6 -> {
                if(menu instanceof net.minecraft.world.inventory.FurnaceMenu){advance();return;}
                interactNatural(mc,kiln,null);
            }
            case 7 -> {spread(mc,Items.RAW_IRON,0,0,0);spread(mc,Items.COAL,1);advance();}
            case 8 -> {
                var out=menu.getSlot(2).getItem();
                if(!out.is(Items.IRON_INGOT)||out.getCount()!=3||++coalReady<8)return;
                screenshot(mc,"smelt.png");clickSlot(mc,2,0,true);p.closeContainer();advance();
            }
            case 9 -> {
                server(user->check(user.getInventory().countItem(Items.IRON_INGOT)==3,"iron for pickaxe"));
                advance();
            }
            case 10 -> complete();
        }
    }

    private static void ascent(Minecraft mc){
        var p=mc.player;
        var menu=p.containerMenu;
        var world=mc.level;
        var trunkBase=new BlockPos(385,68,198);
        var table=new BlockPos(388,68,198);
        if(ticks%80==0)LOGGER.info("ASCENT stage={} pos={} hit={} hand={}",stage,p.position(),
                p.pick(4.5,1,false) instanceof BlockHitResult h?h.getBlockPos():null,p.getMainHandItem());
        if(ticks<7)return;
        switch(stage){
            case 0 -> {
                if(ticks<45||mc.screen!=null)return;
                check(!p.isCreative() && p.getInventory().countItem(Items.IRON_INGOT)==3,"resume at furnace");
                select(mc,1);advance();
            }
            case 1 -> {
                if(!clearStone(mc,new BlockPos(430,26,207)))return;
                if(findSlot(mc,Items.CRAFTING_TABLE)<0)return;
                equipNatural(mc,Items.STONE_PICKAXE);advance();
            }
            case 2 -> {if(clearStone(mc,new BlockPos(430,26,205)))advance();}
            case 3 -> {if(walkShore(mc,430.5,201.6,.27))advance();}
            case 4 -> {if(walkShore(mc,429.5,200.5,.23)&&p.onGround())advance();}
            case 5 -> {
                for(int y=26;y>=25;y--){
                    var bud=new BlockPos(429,y,199);
                    if(world.getBlockState(bud).isAir())continue;
                    faceCluster(mc,bud);
                    mc.options.keyAttack.setDown(p.pick(4.5,1,false) instanceof BlockHitResult h && h.getBlockPos().equals(bud));
                    return;
                }
                mc.options.keyAttack.setDown(false);select(mc,2);advance();
            }
            case 6 -> {if(walkShore(mc,429.5,199.54,.18))advance();}
            case 7 -> {
                var base=new BlockPos(429,24,199);
                while(base.getY()<27 && world.getBlockState(base.above()).is(Blocks.COBBLESTONE))base=base.above();
                if(base.getY()==27){
                    mc.options.keyJump.setDown(false);
                    if(p.onGround()){screenshot(mc,"stairs.png");advance();}
                    return;
                }
                faceNatural(mc,base);
                mc.options.keyJump.setDown(true);
                if(p.getY()>base.getY()+2 && p.pick(4.5,1,false) instanceof BlockHitResult h && h.getBlockPos().equals(base))
                    mc.gameMode.useItemOn(p,MAIN_HAND,h);
            }
            case 8 -> {
                if(walkShore(mc,387.6,199.5,.32)&&p.onGround()){
                    check(findSlot(mc,Items.FURNACE)>=0,"recovered furnace");
                    select(mc,1);advance();
                }
            }
            case 9 -> {
                for(int y:new int[]{1,0,2}){
                    var log=trunkBase.above(y);
                    if(world.getBlockState(log).is(net.minecraft.tags.BlockTags.LOGS)){mineNatural(mc,log);return;}
                }
                mc.options.keyAttack.setDown(false);
                if(p.getInventory().countItem(Items.OAK_LOG)<2){walkShore(mc,385.5,198.5,.25);return;}
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);advance();
            }
            case 10 -> {if(walkShore(mc,386.5,198.5,.31))advance();}
            case 11 -> {
                if(world.getBlockState(table).is(Blocks.CRAFTING_TABLE)){advance();return;}
                equipNatural(mc,Items.CRAFTING_TABLE);interactNatural(mc,table.below(),null);
            }
            case 12 -> {
                if(menu instanceof net.minecraft.world.inventory.CraftingMenu){advance();return;}
                interactNatural(mc,table,null);
            }
            case 13 -> {spread(mc,Items.OAK_LOG,1,1);advance();}
            case 14,16,18 -> {
                var expected=stage==14?Items.OAK_PLANKS:stage==16?Items.STICK:Items.IRON_PICKAXE;
                if(!menu.getSlot(0).getItem().is(expected))return;
                clickSlot(mc,0,0,true);advance();
            }
            case 15 -> {spread(mc,Items.OAK_PLANKS,1,4);advance();}
            case 17 -> {spread(mc,Items.IRON_INGOT,1,2,3);spread(mc,Items.STICK,5,8);advance();}
            case 19 -> {p.closeContainer();advance();}
            case 20 -> {
                equipNatural(mc,Items.IRON_PICKAXE);
                if(ticks<22)return;
                server(user->check(user.getMainHandItem().is(Items.IRON_PICKAXE)&&user.getInventory().countItem(Items.IRON_INGOT)==0,"crafted iron pickaxe"));
                screenshot(mc,"pickaxe.png");advance();
            }
            case 21 -> complete();
        }
    }

    private static int goldStep;
    private static BlockPos goldTarget(int step){
        if(step<35)return new BlockPos(430,Math.max(17,25-step),207+step);
        if(step<46)return new BlockPos(431+step-35,17,241);
        return new BlockPos(441,17,240);
    }
    private static void bullion(Minecraft mc){
        var p=mc.player;
        if(ticks%120==0)LOGGER.info("BULLION stage={} step={} pos={} hit={} raw={}",stage,goldStep,p.position(),
                p.pick(4.5,1,false) instanceof BlockHitResult h?h.getBlockPos():null,p.getInventory().countItem(Items.RAW_GOLD));
        if(ticks<7)return;
        switch(stage){
            case 0 -> {
                if(ticks<40||mc.screen!=null)return;
                check(!p.isCreative() && findSlot(mc,Items.RAW_GOLD)<0 && findSlot(mc,Items.GOLD_INGOT)<0,"resume before gold");
                select(mc,1);advance();
            }
            case 1 -> {
                if(!clearStone(mc,new BlockPos(388,68,198)))return;
                if(findSlot(mc,Items.CRAFTING_TABLE)<0){walkShore(mc,388.5,198.5,.25);return;}
                equipNatural(mc,Items.IRON_PICKAXE);advance();
            }
            case 2 -> {if(walkShore(mc,388.5,199.5,.24))advance();}
            case 3 -> {if(walkShore(mc,429.48,199.5,.24)&&p.onGround())advance();}
            case 4 -> {
                if(!clearStone(mc,new BlockPos(429,29,200)))return;
                if(walkShore(mc,429.5,200.55,.25)&&p.onGround())advance();
            }
            case 5 -> {if(walkShore(mc,430.5,202.45,.25)&&p.onGround())advance();}
            case 6 -> {if(walkShore(mc,430.5,206.45,.25)&&p.onGround())advance();}
            case 7 -> {
                var cell=goldTarget(goldStep);
                for(int h=goldStep<9?2:1;h>=0;h--)if(!clearStone(mc,cell.above(h)))return;
                if(walkShore(mc,cell.getX()+.5,cell.getZ()+.5,.24)&&p.onGround()&&p.getY()<=cell.getY()+.1){
                    if(++goldStep==46){screenshot(mc,"gold.png");advance();}
                }
            }
            case 8 -> {
                var cell=goldTarget(goldStep);
                if(!clearStone(mc,cell.above())||!clearStone(mc,cell))return;
                if(walkShore(mc,cell.getX()+.5,cell.getZ()+.5,.23)){
                    advance();
                }
            }
            case 9 -> {
                var cell=new BlockPos(442,17,240);
                if(!clearStone(mc,cell.above())||!clearStone(mc,cell))return;
                if(walkShore(mc,442.5,240.5,.24))advance();
            }
            case 10 -> {
                var cell=new BlockPos(442,17,241);
                if(!clearStone(mc,cell.above())||!clearStone(mc,cell))return;
                if(walkShore(mc,442.5,241.5,.24))advance();
            }
            case 11 -> {
                var cell=new BlockPos(442,17,242);
                if(!clearStone(mc,cell.above())||!clearStone(mc,cell))return;
                if(walkShore(mc,442.5,242.5,.24))advance();
            }
            case 12 -> {
                if(ticks<30)return;
                server(user->check(user.getInventory().countItem(Items.RAW_GOLD)>=9,"gold for jindan"));
                equipNatural(mc,Items.RAW_GOLD);advance();
            }
            case 13 -> {if(ticks>16){screenshot(mc,"raw.png");advance();}}
            case 14 -> complete();
        }
    }

    private static void mint(Minecraft mc){
        var p=mc.player;
        var menu=p.containerMenu;
        var kiln=new BlockPos(441,17,241);
        var bench=new BlockPos(442,17,242);
        if(ticks%160==0)LOGGER.info("MINT stage={} pos={} output={}",stage,p.position(),menu.getSlot(2).getItem());
        if(ticks<7)return;
        switch(stage){
            case 0 -> {
                if(ticks<45||mc.screen!=null)return;
                check(!p.isCreative() && p.getInventory().countItem(Items.RAW_GOLD)>=9 && findSlot(mc,Items.GOLD_BLOCK)<0,"resume with mined gold");
                advance();
            }
            case 1 -> {if(walkShore(mc,442.5,241.5,.23))advance();}
            case 2,3 -> {
                var block=stage==2?Blocks.FURNACE:Blocks.CRAFTING_TABLE;
                var pos=stage==2?kiln:bench;
                if(mc.level.getBlockState(pos).is(block)){advance();return;}
                equipNatural(mc,block.asItem());interactNatural(mc,pos.below(),null);
            }
            case 4 -> {
                if(menu instanceof net.minecraft.world.inventory.FurnaceMenu){advance();return;}
                interactNatural(mc,kiln,null);
            }
            case 5 -> {
                spread(mc,Items.RAW_GOLD,0,0,0,0,0,0,0,0,0);
                spread(mc,Items.OAK_PLANKS,1,1,1,1,1,1);advance();
            }
            case 6 -> {
                var out=menu.getSlot(2).getItem();
                if(!out.is(Items.GOLD_INGOT)||out.getCount()!=9||++coalReady<8)return;
                screenshot(mc,"ingots.png");clickSlot(mc,2,0,true);p.closeContainer();advance();
            }
            case 7 -> {
                if(menu instanceof net.minecraft.world.inventory.CraftingMenu){advance();return;}
                interactNatural(mc,bench,null);
            }
            case 8 -> {spread(mc,Items.GOLD_INGOT,1,2,3,4,5,6,7,8,9);advance();}
            case 9 -> {
                if(!menu.getSlot(0).getItem().is(Items.GOLD_BLOCK)||ticks<15)return;
                screenshot(mc,"block.png");clickSlot(mc,0,0,true);p.closeContainer();advance();
            }
            case 10 -> {
                server(user->check(user.getInventory().countItem(Items.GOLD_BLOCK)==1 && user.getInventory().countItem(Items.GOLD_INGOT)==0,"crafted gold block"));
                advance();
            }
            case 11 -> complete();
        }
    }

    private static void provisions(Minecraft mc){
        var p=mc.player;
        var menu=p.containerMenu;
        var kiln=new BlockPos(441,17,241);
        var bench=new BlockPos(442,17,242);
        if(ticks%100==0)LOGGER.info("PROVISIONS stage={} pos={} hand={} hit={}",stage,p.position(),p.getMainHandItem(),
                p.pick(4.5,1,false) instanceof BlockHitResult h?h.getBlockPos():null);
        if(ticks<7)return;
        switch(stage){
            case 0 -> {
                if(ticks<45||mc.screen!=null)return;
                check(!p.isCreative() && findSlot(mc,Items.ENDER_PEARL)<0,"resume before hunt");
                server(user->{
                    var aura=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                    check(user.getData(MxtAttachments.CULTIVATION).realmStage(aura).is(id("jindan")),"saved jindan");
                });
                advance();
            }
            case 1 -> {
                if(menu instanceof net.minecraft.world.inventory.FurnaceMenu){advance();return;}
                interactNatural(mc,kiln,null);
            }
            case 2 -> {spread(mc,Items.BEEF,0,0,0,0,0,0);spread(mc,Items.COAL,1);advance();}
            case 3 -> {
                if(menu.getSlot(2).getItem().getCount()!=6||++coalReady<8)return;
                screenshot(mc,"steak.png");clickSlot(mc,2,0,true);p.closeContainer();advance();
            }
            case 4 -> {
                if(menu instanceof net.minecraft.world.inventory.CraftingMenu){advance();return;}
                interactNatural(mc,bench,null);
            }
            case 5 -> {spread(mc,Items.COBBLESTONE,1,2,4);spread(mc,Items.STICK,5,8);advance();}
            case 6 -> {
                if(!menu.getSlot(0).getItem().is(Items.STONE_AXE))return;
                clickSlot(mc,0,0,true);p.closeContainer();advance();
            }
            case 7 -> {equipNatural(mc,Items.STONE_AXE);advance();}
            case 8 -> {
                if(!clearStone(mc,bench))return;
                equipNatural(mc,Items.IRON_PICKAXE);advance();
            }
            case 9 -> {if(clearStone(mc,kiln))advance();}
            case 10 -> {if(walkShore(mc,430.5,241.5,.25))advance();}
            case 11 -> {if(walkShore(mc,430.5,201.45,.25)&&p.onGround())advance();}
            case 12 -> {if(walkShore(mc,429.5,200.5,.2)&&p.onGround()){select(mc,2);advance();}}
            case 13 -> {
                var base=new BlockPos(429,24,200);
                while(base.getY()<27 && mc.level.getBlockState(base.above()).is(Blocks.COBBLESTONE))base=base.above();
                if(base.getY()==27){
                    mc.options.keyJump.setDown(false);
                    if(p.onGround())advance();
                    return;
                }
                faceNatural(mc,base);mc.options.keyJump.setDown(true);
                if(p.getY()>base.getY()+2 && p.pick(4.5,1,false) instanceof BlockHitResult h && h.getBlockPos().equals(base))
                    mc.gameMode.useItemOn(p,MAIN_HAND,h);
            }
            case 14 -> {if(walkShore(mc,429.5,199.5,.25))advance();}
            case 15 -> {if(walkShore(mc,388.45,199.5,.27)&&p.onGround())advance();}
            case 16 -> {
                server(user->check(user.getInventory().countItem(Items.COOKED_BEEF)==6 && user.getInventory().countItem(Items.STONE_AXE)==1,"food and axe"));
                screenshot(mc,"surface.png");advance();
            }
            case 17 -> complete();
        }
    }

    private static final int[][] HUNT_PATH={{378,199},{378,179},{344,179},{344,166},{334,166},{334,157}};
    private static int caveZ=158;
    private static void grotto(Minecraft mc){
        var p=mc.player;
        if(ticks%100==0)LOGGER.info("GROTTO stage={} leg={} step={} pos={} hit={}",stage,leg,caveZ,p.position(),
                p.pick(4.5,1,false) instanceof BlockHitResult h?h.getBlockPos():null);
        if(ticks<7)return;
        switch(stage){
            case 0 -> {
                if(ticks<45||mc.screen!=null)return;
                check(!p.isCreative() && findSlot(mc,Items.ENDER_PEARL)<0 && findSlot(mc,Items.STONE_AXE)>=0,"resume at surface");
                equipNatural(mc,Items.IRON_PICKAXE);advance();
            }
            case 1 -> {
                var cell=HUNT_PATH[leg];
                if(walkShore(mc,cell[0]+.5,cell[1]+.5,.32)&&++leg==HUNT_PATH.length){
                    screenshot(mc,"woods.png");advance();
                }
            }
            case 2 -> {
                int y=223-caveZ;
                for(int h=2;h>=0;h--){
                    var pos=new BlockPos(334,y+h,caveZ);
                    if(mc.level.getBlockState(pos).isAir())continue;
                    select(mc,mc.level.getBlockState(pos).is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)?0:1);
                    mineNatural(mc,pos);return;
                }
                mc.options.keyAttack.setDown(false);
                if(walkShore(mc,334.5,caveZ+.5,.25)&&p.onGround()&&p.getY()<=y+.1&&++caveZ==180)advance();
            }
            case 3 -> {
                select(mc,1);
                var lower=new BlockPos(334,44,180);
                if(!mc.level.getBlockState(lower).isAir()){
                    var d=lower.getCenter().add(0,0,-.46).subtract(p.getEyePosition());
                    p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
                    p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
                    mc.options.keyAttack.setDown(p.pick(4.5,1,false) instanceof BlockHitResult h && h.getBlockPos().equals(lower));
                    return;
                }
                mc.options.keyAttack.setDown(false);
                equipNatural(mc,Items.STONE_AXE);advance();
            }
            case 4 -> {
                if(ticks<25)return;
                check(p.getY()==44 && p.isAlive(),"cave entrance");
                screenshot(mc,"entrance.png");advance();
            }
            case 5 -> complete();
        }
    }

    private static final double[][] LEDGE={{334.5,180.5},{334.5,181.5},{339.5,181.5},{339.5,180.5},{342.45,180.5},{342.5,179.5},{343.5,179.5},{345.5,179.5}};
    private static int ledge,stare;
    private static boolean sawHunter;
    private static int strikes;
    private static void hunt(Minecraft mc){
        var p=mc.player;
        if(ticks<8)return;
        switch(stage){
            case 0 -> {
                if(ticks<45||mc.screen!=null)return;
                check(!p.isCreative() && findSlot(mc,Items.ENDER_PEARL)<0,"before enderman");
                equipNatural(mc,Items.STONE_AXE);advance();
            }
            case 1 -> {
                if(ticks%80==0)LOGGER.info("HUNT pos={} ledge={}",p.position(),ledge);
                if(ledge==5){
                    equipNatural(mc,Items.IRON_PICKAXE);
                    if(!clearStone(mc,new BlockPos(342,44,179))||!clearStone(mc,new BlockPos(342,43,179)))return;
                }
                if(ledge==0 && !mc.level.getBlockState(new BlockPos(334,43,179)).isAir()){
                    equipNatural(mc,Items.IRON_PICKAXE);
                    mineNatural(mc,new BlockPos(334,43,179));return;
                }
                mc.options.keyAttack.setDown(false);
                equipNatural(mc,Items.STONE_AXE);
                var goal=LEDGE[ledge];
                if(walkShore(mc,goal[0],goal[1],.21)&&p.onGround()&&++ledge==LEDGE.length){ledge-=2;advance();}
            }
            case 2 -> {
                if(findSlot(mc,Items.ENDER_PEARL)>=0){
                    mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);
                    equipNatural(mc,Items.ENDER_PEARL);advance();return;
                }
                var drops=mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(9),
                        d->d.getItem().is(Items.ENDER_PEARL));
                if(!drops.isEmpty()){
                    var d=drops.getFirst();walkShore(mc,d.getX(),d.getZ(),.18);return;
                }
                var mob=mc.level.getEntitiesOfClass(net.minecraft.world.entity.monster.EnderMan.class,p.getBoundingBox().inflate(32),
                        e->e.isAlive()).stream().min(java.util.Comparator.comparingDouble(e->p.distanceToSqr(e))).orElse(null);
                if(ticks%40==0)LOGGER.info("HUNT pos={} health={} target={} hits={} hp={}",p.position(),p.getHealth(),
                        mob==null?null:mob.position(),strikes,mob==null?0:mob.getHealth());
                if(ticks>640)throw new AssertionError("no pearl after "+strikes+" attacks");
                if((strikes>0 || stare>=22) && ledge>=5){
                    var goal=LEDGE[ledge];
                    if(walkShore(mc,goal[0],goal[1],.21))ledge--;
                    return;
                }
                if(mob==null)return;
                var aim=(strikes==0 && stare%36<15?mob.getEyePosition():mob.getBoundingBox().getCenter()).subtract(p.getEyePosition());
                p.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
                p.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
                stare++;
                if(ticks>12&&!sawHunter){screenshot(mc,"hunt.png");sawHunter=true;}
                if(mc.crosshairPickEntity==mob&&p.distanceToSqr(mob)<10&&p.getAttackStrengthScale(0)>=.99f){
                    mc.gameMode.attack(p,mob);p.swing(MAIN_HAND);strikes++;
                }
            }
            case 3 -> {
                if(ticks<25)return;
                server(user->check(user.isAlive() && user.getInventory().countItem(Items.ENDER_PEARL)>0 && strikes>0,"natural pearl"));
                screenshot(mc,"pearl.png");advance();
            }
            case 4 -> complete();
        }
    }

    private static int lightningHits;
    private static float lastHealth;
    private static void soul(Minecraft mc){
        var p=mc.player;
        if(stage>=1){breakthrough(mc,false);return;}
        if(ticks<50||mc.screen!=null)return;
        var shelter=new BlockPos(341,43,179);
        var door=shelter.east();
        if(ticks%100==0)LOGGER.info("SHELTER pos={} hit={}",p.position(),p.pick(4.5,1,false) instanceof BlockHitResult h?h.getBlockPos():null);
        if(p.getX()>342.6){
            walkShore(mc,342.4,179.5,.15);return;
        }
        mc.options.keyUp.setDown(false);
        if(!mc.level.getBlockState(shelter.above()).isAir()||!mc.level.getBlockState(shelter).isAir()){
            equipNatural(mc,Items.IRON_PICKAXE);
            if(!clearStone(mc,shelter.above()))return;
            clearStone(mc,shelter);return;
        }
        mc.options.keyAttack.setDown(false);
        if(!walkShore(mc,341.5,179.5,.2))return;
        select(mc,2);
        if(mc.level.getBlockState(door).isAir()){interactNatural(mc,door.below(),null);return;}
        if(mc.level.getBlockState(door.above()).isAir()){
            // Place against the ceiling in the doorway.
            p.setYRot(-90);p.setXRot(-23);
            if(ticks%8==0 && p.pick(4.5,1,false) instanceof BlockHitResult hit && hit.getBlockPos().equals(door.above(2)))
                mc.gameMode.useItemOn(p,MAIN_HAND,hit);
            return;
        }
        breakthrough(mc,false);
    }

    private static volatile boolean breathing, readyToAdvance;
    private static void breakthrough(Minecraft mc,boolean core){
        var p=mc.player;
        boolean soul=SCENARIO.equals("soul");
        var offering=soul?Items.ENDER_PEARL:core?Items.GOLD_BLOCK:item("ringing_iron").getItem();
        int expected=(core||soul)?1:2;
        String from=soul?"jindan":core?"zhuji":"lianqi", to=soul?"yuanying":core?"jindan":"zhuji";
        if(ticks<8)return;
        switch(stage){
            case 0 -> {
                if(ticks<50||mc.screen!=null)return;
                check(!p.isCreative() && p.getInventory().countItem(offering)==expected,"natural offering "+offering);
                equipNatural(mc,item("manual").getItem());
                server(user->{
                    var spirit=user.getData(MxtAttachments.CULTIVATION);
                    var aura=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(
                            ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                    check(spirit.realmStage(aura).is(id(from)),"resume "+from);
                    breathing=spirit.cultivating();
                });
                advance();
            }
            case 1 -> {
                if(!breathing)mc.gameMode.useItem(p,MAIN_HAND);
                advance();
            }
            case 2 -> {
                if(ticks%100!=0)return;
                server(user->{
                    var aura=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(
                            ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                    var status=com.iafenvoy.mxt.runtime.cultivation.CultivationService.preview(user,aura,
                            com.iafenvoy.saturn.util.formula.FormulaContext.of(user));
                    double qi=user.getData(SaturnAttachments.RESOURCE_HOLDER).get(aura.value().resource());
                    LOGGER.info("BREAKTHROUGH progress={} qi={} active={}",status.progress(),qi,user.getData(MxtAttachments.CULTIVATION).cultivating());
                    readyToAdvance=status.progress()>=(soul?480:core?240:120) && qi>=(soul?45:core?35:20);
                });
                if(readyToAdvance){
                    screenshot(mc,"ready.png");
                    if(p.getData(MxtAttachments.CULTIVATION).cultivating())mc.gameMode.useItem(p,MAIN_HAND);
                    advance();
                }
            }
            case 3 -> {
                if(ticks<20)return;
                LOGGER.info("BREAKTHROUGH stopped={} screen={}",!p.getData(MxtAttachments.CULTIVATION).cultivating(),mc.screen);
                mc.options.keyShift.setDown(true);advance();
            }
            case 4 -> {
                if(!p.isShiftKeyDown()){
                    if(ticks%40==0)LOGGER.info("BREAKTHROUGH waiting for shift screen={} key={}",mc.screen,mc.options.keyShift.isDown());
                    mc.options.keyShift.setDown(true);return;
                }
                mc.gameMode.useItem(p,MAIN_HAND);advance();
            }
            case 5 -> {
                mc.options.keyShift.setDown(false);
                if(ticks<30)return;
                server(user->{
                    var aura=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(
                            ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                    check(user.getData(MxtAttachments.CULTIVATION).realmStage(aura).is(id(to)),"natural "+to);
                    check(user.getInventory().countItem(offering)==expected-1,"one offering consumed");
                    check(user.getAdvancements().getOrStartProgress(java.util.Objects.requireNonNull(
                            user.level().getServer().getAdvancements().get(id("guide/realm_"+to)))).isDone(),to+" advancement");
                });
                lastHealth=p.getHealth();
                screenshot(mc,SCENARIO+".png");advance();
            }
            case 6 -> {
                if(!soul){complete();return;}
                if(ticks==10)server(user->check(user.getData(MxtAttachments.TRIBULATION).tribulation()
                        .filter(h->h.is(id("ember_thunder"))).isPresent(),"natural thunder started"));
                if(p.getHealth()<lastHealth){
                    lightningHits++;
                    LOGGER.info("NATURAL THUNDER hit={} health={} tick={}",lightningHits,p.getHealth(),ticks);
                    if(lightningHits==1)screenshot(mc,"storm.png");
                }
                lastHealth=p.getHealth();
                if(ticks<170)return;
                server(user->{
                    check(user.getData(MxtAttachments.TRIBULATION).tribulation().isEmpty(),"natural thunder ended");
                    check(user.isAlive() && lightningHits==3,"survived three lightning hits");
                });
                screenshot(mc,"after.png");advance();
            }
            case 7 -> complete();
        }
    }

    private static int drift=203;
    private static void naturalIron(Minecraft mc){
        var p=mc.player;
        var menu=p.containerMenu;
        var world=mc.level;
        var table=new BlockPos(430,26,207);
        var kiln=new BlockPos(430,26,205);
        var iron=item("ringing_iron").getItem();
        if(ticks%100==0)LOGGER.info("IRON stage={} face={} pos={} hand={} hit={} raw={}",stage,drift,p.position(),p.getMainHandItem(),
                p.pick(4.5,1,false) instanceof BlockHitResult hit?hit.getBlockPos():null,p.getInventory().countItem(Items.RAW_IRON));
        if(ticks<6)return;
        switch(stage){
            case 0 -> {
                if(ticks<45||mc.screen!=null)return;
                check(!p.isCreative() && findSlot(mc,Items.RAW_IRON)<0 && findSlot(mc,Items.IRON_INGOT)<0 && findSlot(mc,iron)<0,"resume before mining iron");
                server(user->{
                    var aura=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(
                            ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                    check(user.getData(MxtAttachments.CULTIVATION).realmStage(aura).is(id("lianqi")),"saved lianqi");
                });
                equipNatural(mc,Items.STONE_PICKAXE);advance();
            }
            case 1 -> {if(walkShore(mc,430.5,202.45,.32)&&p.onGround())advance();}
            case 2 -> {
                for(int layer=0;layer<2;layer++){
                    int y=drift==203?26+layer:27-layer;
                    var pos=new BlockPos(430,y,drift);
                    if(!world.getBlockState(pos).isAir()){mineNatural(mc,pos);return;}
                }
                mc.options.keyAttack.setDown(false);
                if(walkShore(mc,430.5,drift+.4,.25)&&p.onGround()&&++drift==207)advance();
            }
            case 3 -> {
                var vein=new BlockPos(430,28,206);
                if(!world.getBlockState(vein).isAir()){mineNatural(mc,vein);return;}
                mc.options.keyAttack.setDown(false);
                if(p.getInventory().countItem(Items.RAW_IRON)<2)return;
                screenshot(mc,"ore.png");advance();
            }
            case 4 -> {
                if(!world.getBlockState(table.above()).isAir()){mineNatural(mc,table.above());return;}
                if(!world.getBlockState(table).isAir()){mineNatural(mc,table);return;}
                mc.options.keyAttack.setDown(false);advance();
            }
            case 5,9 -> {
                var pos=stage==5?table:kiln;
                var block=stage==5?Blocks.CRAFTING_TABLE:Blocks.FURNACE;
                if(world.getBlockState(pos).is(block)){advance();return;}
                equipNatural(mc,block.asItem());interactNatural(mc,pos.below(),null);
            }
            case 6 -> {
                if(menu instanceof net.minecraft.world.inventory.CraftingMenu){advance();return;}
                interactNatural(mc,table,null);
            }
            case 7 -> {spread(mc,Items.COBBLESTONE,1,2,3,4,6,7,8,9);advance();}
            case 8,15 -> {
                if(!menu.getSlot(0).getItem().is(stage==8?Items.FURNACE:iron))return;
                clickSlot(mc,0,0,true);p.closeContainer();advance();
            }
            case 10 -> {
                if(menu instanceof net.minecraft.world.inventory.FurnaceMenu){advance();return;}
                interactNatural(mc,kiln,null);
            }
            case 11 -> {spread(mc,Items.RAW_IRON,0,0);spread(mc,Items.OAK_PLANKS,1,1);advance();}
            case 12 -> {
                var out=menu.getSlot(2).getItem();
                if(!out.is(Items.IRON_INGOT)||out.getCount()!=2||++coalReady<8)return;
                screenshot(mc,"ingots.png");clickSlot(mc,2,0,true);p.closeContainer();advance();
            }
            case 13 -> {mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(p));advance();}
            case 14 -> {spread(mc,Items.IRON_INGOT,1,2);spread(mc,Items.AMETHYST_SHARD,3);advance();}
            case 16 -> {
                equipNatural(mc,iron);
                if(ticks<20)return;
                server(user->{
                    check(user.getInventory().countItem(iron)==2,"two ringing iron");
                    check(user.getInventory().countItem(Items.IRON_INGOT)==0,"spent iron");
                });
                screenshot(mc,"ringing.png");advance();
            }
            case 17 -> complete();
        }
    }

    private static void faceCluster(Minecraft mc,BlockPos pos){
        // South-facing crystals only occupy the north seven pixels of this block.
        var d=pos.getCenter().add(0,0,-.27).subtract(mc.player.getEyePosition());
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        mc.player.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
    }
    private static int stair=389,shardsBefore;
    private static final int[][] FOREST={{383,180},{383,199},{388,199}};
    private static void equipNatural(Minecraft mc,net.minecraft.world.item.Item item){
        int n=findSlot(mc,item);
        if(n<0)throw new AssertionError("missing "+item);
        if(n<36)mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId,n,0,net.minecraft.world.inventory.ContainerInput.SWAP,mc.player);
        select(mc,n<36?0:n-36);
    }
    private static void geode(Minecraft mc){
        var p=mc.player;
        var menu=p.containerMenu;
        var world=mc.level;
        var table=new BlockPos(399,58,199);
        if(ticks%100==0)LOGGER.info("GEODE stage={} step={} pos={} hand={} hit={} screen={}",stage,stair,p.position(),p.getMainHandItem(),p.pick(4.5,1,false) instanceof BlockHitResult hit?hit.getBlockPos():null,mc.screen);
        if(ticks<6)return;
        switch(stage){
            case 0 -> {
                if(ticks<45||mc.screen!=null)return;
                check(!p.isCreative() && findSlot(mc,Items.AMETHYST_SHARD)<0,"resume mortal");
                if(p.getData(MxtAttachments.CULTIVATION).cultivating())mc.gameMode.useItem(p,MAIN_HAND);
                select(mc,1);advance();
            }
            case 1 -> {
                var log=new BlockPos(362,68,183);
                if(world.getBlockState(log).is(net.minecraft.tags.BlockTags.LOGS)){mineNatural(mc,log);return;}
                mc.options.keyAttack.setDown(false);
                if(p.getInventory().countItem(Items.OAK_LOG)==0){walkShore(mc,362.5,182.6,.25);return;}
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);advance();
            }
            case 2 -> {if(walkShore(mc,362.5,180.5,.4))advance();}
            case 3 -> {
                var dest=FOREST[leg];
                if(walkShore(mc,dest[0]+.5,dest[1]+.5,.35)&&++leg==FOREST.length)advance();
            }
            case 4 -> {
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(p));advance();
            }
            case 5 -> {spread(mc,Items.OAK_LOG,1);advance();}
            case 6,8,12 -> {
                var item=stage==6?Items.OAK_PLANKS:stage==8?Items.CRAFTING_TABLE:Items.STONE_PICKAXE;
                if(!menu.getSlot(0).getItem().is(item))return;
                clickSlot(mc,0,0,true);advance();
            }
            case 7 -> {spread(mc,Items.OAK_PLANKS,1,2,3,4);advance();}
            case 9,13 -> {p.closeContainer();advance();}
            case 10,14 -> {
                if(mc.screen!=null&&!(menu instanceof net.minecraft.world.inventory.CraftingMenu))return;
                if(stage==10 && stair==399){
                    if(world.getBlockState(table).is(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE)){
                        if(menu instanceof net.minecraft.world.inventory.CraftingMenu){advance();return;}
                        interactNatural(mc,table,null);return;
                    }
                    if(world.getBlockState(table).isAir()&&world.getBlockState(table.above()).isAir()){
                        mc.options.keyAttack.setDown(false);
                        equipNatural(mc,Items.CRAFTING_TABLE);interactNatural(mc,table.below(),null);return;
                    }
                }
                int floor=456-stair;
                for(int y=floor+2;y>=floor;y--){
                    var pos=new BlockPos(stair,y,199);
                    var state=world.getBlockState(pos);
                    if(state.isAir()||state.is(net.minecraft.world.level.block.Blocks.LEAF_LITTER))continue;
                    mc.options.keyUp.setDown(false);
                    if(state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE))equipNatural(mc,stage==10?Items.WOODEN_PICKAXE:Items.STONE_PICKAXE);
                    else select(mc,1);
                    mineNatural(mc,pos);
                    if(p.pick(4.5,1,false) instanceof BlockHitResult hit && world.getBlockState(hit.getBlockPos()).is(Blocks.LEAF_LITTER))
                        mc.options.keyAttack.setDown(true);
                    return;
                }
                mc.options.keyAttack.setDown(false);
                if(walkShore(mc,stair+.42,199.5,.28)&&p.onGround()&&p.getY()<=floor+.1){
                    if(++stair==429)advance();
                }
            }
            case 11 -> {spread(mc,Items.COBBLESTONE,1,2,3);spread(mc,Items.STICK,5,8);advance();}
            case 15 -> {
                var crystal=new BlockPos(429,26,199);
                // Open the two blocks above the cluster and step onto the inner ledge.
                for(int y=29;y>=28;y--){
                    var wall=new BlockPos(429,y,199);
                    if(!world.getBlockState(wall).isAir()){mineNatural(mc,wall);ticks=5;return;}
                }
                if(ticks==6){
                    mc.options.keyAttack.setDown(false);
                    if(!walkShore(mc,429.57,199.5,.15)){ticks=5;return;}
                    faceCluster(mc,crystal);return;
                }
                if(ticks==16)screenshot(mc,"crystal.png");
                if(ticks<22)return;
                if(world.getBlockState(crystal).is(net.minecraft.world.level.block.Blocks.AMETHYST_CLUSTER)){faceCluster(mc,crystal);
                    mc.options.keyAttack.setDown(p.pick(4.5,1,false) instanceof BlockHitResult h && h.getBlockPos().equals(crystal));
                    return;}
                mc.options.keyAttack.setDown(false);
                if(findSlot(mc,Items.AMETHYST_SHARD)<0){walkShore(mc,429.65,199.5,.16);return;}
                mc.options.keyUp.setDown(false);advance();
            }
            case 16 -> {
                check(p.getInventory().countItem(Items.AMETHYST_SHARD)>=2,"shards for breakthrough and alloy");
                shardsBefore=p.getInventory().countItem(Items.AMETHYST_SHARD);
                select(mc,5);mc.options.keyShift.setDown(true);advance();
            }
            case 17 -> {
                if(!p.isShiftKeyDown())return;
                mc.gameMode.useItem(p,MAIN_HAND);advance();
            }
            case 18 -> {
                mc.options.keyShift.setDown(false);
                if(ticks<30)return;
                server(user->{
                    var aura=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(
                            net.minecraft.resources.ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                    check(user.getData(MxtAttachments.CULTIVATION).realmStage(aura).is(id("lianqi")),"natural lianqi");
                    check(user.getInventory().countItem(Items.AMETHYST_SHARD)==shardsBefore-1,"one shard consumed");
                    check(user.getAdvancements().getOrStartProgress(java.util.Objects.requireNonNull(
                            user.level().getServer().getAdvancements().get(id("guide/realm_lianqi")))).isDone(),"natural realm advancement");
                });
                screenshot(mc,"lianqi.png");advance();
            }
            case 19 -> complete();
        }
    }

    private static int stoneStep,coalReady;
    private static void charcoal(Minecraft mc){
        var p=mc.player;
        var menu=p.containerMenu;
        var world=mc.level;
        if(ticks%50==0)LOGGER.info("SHORE stage={} pos={} hand={} screen={} hit={}",stage,p.position(),p.getMainHandItem(),mc.screen,p.pick(4.5,1,false));
        if(ticks>450)throw new AssertionError("shore stage "+stage+" pos "+p.position());
        if(ticks<6)return;
        switch(stage){
            case 0 -> {
                if(ticks<45||mc.screen!=null)return;
                check(!p.isCreative() && findSlot(mc,Items.CRAFTING_TABLE)>=0 && findSlot(mc,Items.OAK_LOG)<0,"resume at table");
                advance();
            }
            case 1 -> {
                for(int y:new int[]{0,2,3}){
                    var pos=TREE.above(y);
                    if(world.getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS)){mineNatural(mc,pos);return;}
                }
                mc.options.keyAttack.setDown(false);
                if(p.getInventory().countItem(Items.OAK_LOG)<3){
                    faceNatural(mc,TREE);mc.options.keyUp.setDown(true);return;
                }
                mc.options.keyUp.setDown(false);screenshot(mc,"wood.png");advance();
            }
            case 2 -> {
                var goal=new BlockPos(160,71,153);
                faceNatural(mc,goal);
                boolean walking=goal.getCenter().subtract(p.position()).horizontalDistance()>.5;
                mc.options.keyUp.setDown(walking);
                mc.options.keyAttack.setDown(walking && p.pick(4.5,1,false) instanceof net.minecraft.world.phys.BlockHitResult b &&
                        world.getBlockState(b.getBlockPos()).is(net.minecraft.tags.BlockTags.LEAVES));
                if(!walking)advance();
            }
            case 3 -> {
                if(world.getBlockState(TABLE).is(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE)){advance();return;}
                interactNatural(mc,TABLE.below(),Items.CRAFTING_TABLE);
            }
            case 4,12 -> {
                if(menu instanceof net.minecraft.world.inventory.CraftingMenu){advance();return;}
                interactNatural(mc,TABLE,null);
            }
            case 5 -> {spread(mc,Items.OAK_LOG,1,1);advance();}
            case 6,8,10,14 -> {
                var expected=switch(stage){case 6->Items.OAK_PLANKS;case 8->Items.STICK;case 10->Items.WOODEN_PICKAXE;default->Items.FURNACE;};
                if(!menu.getSlot(0).getItem().is(expected))return;
                clickSlot(mc,0,0,true);advance();
            }
            case 7 -> {spread(mc,Items.OAK_PLANKS,1,4);advance();}
            case 9 -> {spread(mc,Items.OAK_PLANKS,1,2,3);spread(mc,Items.STICK,5,8);advance();}
            case 11 -> {
                if(menu!=p.inventoryMenu){p.closeContainer();return;}
                int pick=findSlot(mc,Items.WOODEN_PICKAXE);
                if(ticks==12)check(pick>=36,"crafted pick "+pick);
                select(mc,pick-36);
                int count=p.getInventory().countItem(Items.COBBLESTONE);
                if(ticks==12)screenshot(mc,"pick.png");
                if(ticks%40==0)LOGGER.info("QUARRY step={} collected={}",stoneStep,count);
                // Open a shallow pit and walk over each drop at its own height.
                int[] dx={0,-1,-1,0,1,1,1,0,-1,0};
                int[] dz={0,0,-1,-1,-1,0,1,1,1,0};
                if(stoneStep==dx.length){
                    if(count>=8){screenshot(mc,"stone.png");advance();}
                    return;
                }
                var pos=new BlockPos(160+dx[stoneStep],70,153+dz[stoneStep]);
                if(!world.getBlockState(pos).isAir()){
                    faceNatural(mc,pos);
                    mc.options.keyAttack.setDown(true);
                    return;
                }
                mc.options.keyAttack.setDown(false);
                faceNatural(mc,pos);
                boolean walk=p.position().subtract(pos.getCenter()).horizontalDistance()>.32;
                mc.options.keyUp.setDown(walk);
                if(!walk && p.onGround() && p.getY()<70.1)stoneStep++;
            }
            case 13 -> {spread(mc,Items.COBBLESTONE,1,2,3,4,6,7,8,9);advance();}
            case 15 -> {
                if(menu!=p.inventoryMenu){p.closeContainer();return;}
                if(world.getBlockState(KILN).is(net.minecraft.world.level.block.Blocks.FURNACE)){advance();return;}
                interactNatural(mc,KILN.below(),Items.FURNACE);
            }
            case 16 -> {
                if(menu instanceof net.minecraft.world.inventory.FurnaceMenu){advance();return;}
                interactNatural(mc,KILN,null);
            }
            case 17 -> {spread(mc,Items.OAK_LOG,0);spread(mc,Items.OAK_PLANKS,1);advance();}
            case 18 -> {
                if(!menu.getSlot(2).getItem().is(Items.CHARCOAL) || ++coalReady<6)return;
                screenshot(mc,"coal.png");clickSlot(mc,2,0,true);advance();
            }
            case 19 -> {
                if(menu!=p.inventoryMenu){p.closeContainer();return;}
                server(user->{
                    check(user.getInventory().countItem(Items.CHARCOAL)==1,"smelted charcoal");
                    for(String key:java.util.List.of("natural_pickaxe","natural_furnace"))
                        check(user.getAdvancements().getOrStartProgress(java.util.Objects.requireNonNull(
                                user.level().getServer().getAdvancements().get(id("guide/"+key)))).isDone(),"natural "+key);
                });
                advance();
            }
            case 20 -> complete();
        }
    }

    private static BlockPos trunk;
    private static void slot(Minecraft mc,int slot,boolean shift) {
        mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId,slot,0,
                shift ? net.minecraft.world.inventory.ContainerInput.QUICK_MOVE : net.minecraft.world.inventory.ContainerInput.PICKUP,mc.player);
    }
    private static void survival(Minecraft mc) {
        var p=mc.player;
        var menu=p.inventoryMenu;
        var logs=net.minecraft.tags.ItemTags.LOGS;
        var planks=net.minecraft.tags.ItemTags.PLANKS;
        if(ticks>350) throw new AssertionError("survival timeout "+stage+" "+p.position()+" "+trunk);
        if(ticks%50==0) LOGGER.info("NATURAL stage={} pos={} target={} hand={} screen={}",stage,p.position(),trunk,p.getMainHandItem(),mc.screen);
        if(mc.screen!=null || ticks<8)return;
        switch(stage) {
            case 0 -> {
                if(ticks<60 || !p.onGround())return;
                check(!p.isCreative() && !p.isSpectator() && p.getInventory().isEmpty(),"empty survival spawn "+p.position());
                screenshot(mc,"spawn.png");
                var origin=p.blockPosition();
                double best=1e6;
                for(var pos:BlockPos.betweenClosed(origin.offset(-32,-6,-32),origin.offset(32,7,32))){
                    if(!mc.level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS))continue;
                    var ray=mc.level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),pos.getCenter(),
                            net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                    double score=pos.distSqr(origin.above())+(ray.getBlockPos().equals(pos)?0:36);
                    if(score<best){best=score;trunk=pos.immutable();}
                }
                check(trunk!=null,"natural tree "+trunk);
                advance();
            }
            case 1 -> {
                var delta=trunk.getCenter().subtract(p.getEyePosition());
                p.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
                p.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
                mc.options.keyUp.setDown(delta.horizontalDistance()>1.1 || mc.level.getBlockState(trunk).isAir());
                mc.options.keyJump.setDown(p.horizontalCollision && p.onGround());
                var hit=p.pick(4.5,1,false);
                if(hit instanceof net.minecraft.world.phys.BlockHitResult b && hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK
                        && (mc.level.getBlockState(b.getBlockPos()).is(net.minecraft.tags.BlockTags.LOGS) || mc.level.getBlockState(b.getBlockPos()).is(net.minecraft.tags.BlockTags.LEAVES)
                            || b.getBlockPos().closerThan(trunk,3) && mc.level.getBlockState(b.getBlockPos()).is(net.minecraft.tags.BlockTags.DIRT))){
                    if(ticks%20==0) LOGGER.info("Natural harvest target {}",b.getBlockPos());
                    mc.options.keyAttack.setDown(true);
                } else mc.options.keyAttack.setDown(false);
                if(p.getInventory().contains(stack->stack.is(logs))){
                    mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);
                    mc.options.keyAttack.setDown(false);
                    mc.gameMode.stopDestroyBlock();
                    screenshot(mc,"timber.png");advance();
                }
            }
            case 2 -> {
                for(int n=9;n<45;n++)if(menu.getSlot(n).getItem().is(logs)){
                    slot(mc,n,false);slot(mc,1,false);advance();return;
                }
            }
            case 3 -> {
                if(!menu.getSlot(0).getItem().is(planks))return;
                slot(mc,0,true);advance();
            }
            case 4 -> {
                for(int n=9;n<45;n++)if(menu.getSlot(n).getItem().is(planks)){
                    slot(mc,n,false);
                    for(int j=1;j<=4;j++)mc.gameMode.handleContainerInput(menu.containerId,j,1,
                            net.minecraft.world.inventory.ContainerInput.PICKUP,p);
                    advance();return;
                }
            }
            case 5 -> {
                if(!menu.getSlot(0).getItem().is(Items.CRAFTING_TABLE))return;
                slot(mc,0,true);advance();
            }
            case 6 -> {
                if(!p.getInventory().contains(Items.CRAFTING_TABLE.getDefaultInstance()))return;
                screenshot(mc,"table.png");
                server(user->{
                    var manager=user.level().getServer().getAdvancements();
                    for(String name:java.util.List.of("natural_wood","start"))
                        check(user.getAdvancements().getOrStartProgress(java.util.Objects.requireNonNull(manager.get(id("guide/"+name)))).isDone(),"natural "+name);
                    for(String key:java.util.List.of("manual","field_notes"))
                        check(user.getRecipeBook().contains(net.minecraft.resources.ResourceKey.create(
                                net.minecraft.core.registries.Registries.RECIPE,id(key))),"unlocked "+key);
                });
                advance();
            }
            case 7 -> {if(ticks>30){screenshot(mc,"recipes.png");complete();}}
        }
    }

    private static void guard(Minecraft mc){
        var p=mc.player;
        var held=p.getMainHandItem();
        var lit=net.minecraft.world.level.block.CampfireBlock.LIT;
        if(ticks>300)throw new AssertionError("guard stage "+stage+" pos "+p.position()+" held "+held+" rain "+mc.level.getRainLevel(1));
        if(stage==0){
            if(ticks<35)return;
            site=p.blockPosition();
            server(user->{
                user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                var world=user.level();
                world.getServer().getCommands().performPrefixedCommand(world.getServer().createCommandSourceStack(),"time set noon");
                world.getServer().setWeatherParameters(0,2000,true,false);
                for(int z=-2;z<=16;z++)for(int x=-2;x<=2;x++){
                    var at=site.offset(x,0,z);
                    world.setBlockAndUpdate(at.below(2),Blocks.STONE.defaultBlockState());
                    world.setBlockAndUpdate(at.below(),Blocks.STONE_BRICKS.defaultBlockState());
                    world.setBlockAndUpdate(at,Blocks.AIR.defaultBlockState());
                    world.setBlockAndUpdate(at.above(),Blocks.AIR.defaultBlockState());
                }
                for(int z=11;z<=15;z++)for(int x=-1;x<=1;x++)
                    world.setBlockAndUpdate(site.offset(x,-1,z),Blocks.WATER.defaultBlockState());
                world.setBlockAndUpdate(site.east().south(2),Blocks.CAMPFIRE.defaultBlockState());
                world.setBlockAndUpdate(site.east().south(9),Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(lit,false));
                user.teleportTo(site.getX()+.5,site.getY(),site.getZ()+.5);
                user.setItemInHand(MAIN_HAND,item("coal_cap").copyWithCount(2));
                user.inventoryMenu.broadcastChanges();
            });
            advance();
            return;
        }
        var from=site.east().south(2);
        var to=site.east().south(9);
        switch(stage){
            case 1 -> {
                if(ticks<30 || mc.level.getRainLevel(1)<.8 || held.getCount()!=2)return;
                server(user->check(user.level().isRainingAt(user.blockPosition()),"rain on carrier"));
                hit(mc,from,.5,.35,.5);
                advance();
            }
            case 2 -> {
                if(ticks<12 || !held.hasFoil() || mc.level.getBlockState(from).getValue(lit))return;
                check(held.getCount()==1 && held.getMaxStackSize()==1 && p.getInventory().countItem(held.getItem())==2,"split and glint");
                screenshot(mc,"loaded.png");
                advance();
            }
            case 3 -> {
                if(ticks<8)return;
                p.setYRot(0);p.setXRot(15);
                mc.options.keyUp.setDown(true);
                advance();
            }
            case 4 -> {
                if(p.getZ()<site.getZ()+6.8)return;
                mc.options.keyUp.setDown(false);
                advance();
            }
            case 5 -> {
                if(ticks<16)return;
                check(held.hasFoil(),"rain kept ember");
                server(user->check(user.level().isRainingAt(user.blockPosition()) && user.getZ()>site.getZ()+6,"walked in rain"));
                screenshot(mc,"rain.png");
                advance();
            }
            case 6 -> {
                if(ticks<8)return;
                hit(mc,to,.5,.35,.5);
                advance();
            }
            case 7 -> {
                if(!held.isEmpty() || !mc.level.getBlockState(to).getValue(lit) || ticks<14)return;
                screenshot(mc,"delivered.png");
                advance();
            }
            case 8 -> {
                if(ticks<8)return;
                select(mc,1);
                advance();
            }
            case 9 -> {
                if(ticks<8)return;
                check(held.is(item("coal_cap").getItem()) && !held.hasFoil(),"spare guard");
                hit(mc,to,.5,.35,.5);
                advance();
            }
            case 10 -> {
                if(!held.hasFoil() || mc.level.getBlockState(to).getValue(lit))return;
                p.setYRot(0);p.setXRot(35);
                mc.options.keyUp.setDown(true);
                advance();
            }
            case 11 -> {
                if(!p.isInWater())return;
                mc.options.keyUp.setDown(false);
                advance();
            }
            case 12 -> {
                if(ticks<12 || held.hasFoil())return;
                check(held.is(item("coal_cap").getItem()) && held.getMaxStackSize()==64,"empty guard restored");
                server(user->check(user.isInWater() && !user.getMainHandItem().has(com.iafenvoy.cofire.registry.CofireDataComponents.EMBER_UNTIL.get()),"water extinguished"));
                screenshot(mc,"wet.png");
                advance();
            }
            default -> {if(ticks>12)complete();}
        }
    }

    private static void patch(Minecraft mc){
        var p=mc.player;
        if(ticks>200)throw new AssertionError("patch stage "+stage+" pos "+p.position()+" held "+p.getMainHandItem()+" notice "+notice);
        switch(stage){
            case 0 -> {
                if(ticks<35)return;
                site=p.blockPosition().below().south(2);
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var world=user.level();
                    world.getServer().getCommands().performPrefixedCommand(world.getServer().createCommandSourceStack(),"time set noon");
                    for(int z=-2;z<=13;z++)for(int x=-3;x<=3;x++){
                        var at=site.offset(x,0,z);
                        boolean bank=z==-2 || z==13 || Math.abs(x)==3;
                        world.setBlockAndUpdate(at.below(),Blocks.STONE.defaultBlockState());
                        world.setBlockAndUpdate(at,(bank?Blocks.OAK_PLANKS:Blocks.WATER).defaultBlockState());
                        if(z==13)world.setBlockAndUpdate(at.above(),Blocks.OAK_PLANKS.defaultBlockState());
                    }
                    testBoat=EntityType.OAK_BOAT.create(world,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    testBoat.setPos(site.getCenter().add(0,.1,0));
                    testBoat.setYRot(0);
                    check(world.addFreshEntity(testBoat),"oak boat");
                    user.getInventory().setItem(1,item("seal_clay").copyWithCount(2));
                    user.setItemInHand(MAIN_HAND,ItemStack.EMPTY);
                    user.inventoryMenu.broadcastChanges();
                });
                advance();
            }
            case 1 -> {
                if(ticks<25)return;
                var boats=mc.level.getEntitiesOfClass(AbstractBoat.class,p.getBoundingBox().inflate(4));
                if(boats.size()!=1)return;
                var boat=boats.getFirst();
                var delta=boat.getBoundingBox().getCenter().subtract(p.getEyePosition());
                p.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
                p.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
                var point=boat.getBoundingBox().clip(p.getEyePosition(),p.getEyePosition().add(p.getLookAngle().scale(p.entityInteractionRange()))).orElseThrow();
                mc.gameMode.interact(p,boat,new net.minecraft.world.phys.EntityHitResult(boat,point),MAIN_HAND);
                advance();
            }
            case 2 -> {
                if(!p.isPassenger())return;
                select(mc,1);
                p.setYRot(0);
                p.setXRot(15);
                server(user->testBoat.hurtServer(user.level(),user.level().damageSources().explosion(null),3));
                advance();
            }
            case 3,6 -> {
                if(ticks<6)return;
                mc.gameMode.useItem(p,MAIN_HAND);
                advance();
            }
            case 4 -> {
                if(ticks<10 || p.getMainHandItem().getCount()!=1)return;
                screenshot(mc,"sealed.png");
                mc.options.keyUp.setDown(true);
                advance();
            }
            case 5 -> {
                if(p.getZ()<site.getZ()+4)return;
                mc.options.keyUp.setDown(false);
                server(user->{
                    var world=user.level();
                    check(testBoat.getControllingPassenger()==user,"pilot in channel");
                    testBoat.hurtServer(world,world.damageSources().explosion(null),8);
                    check(testBoat.isAlive(),"survived while rowing");
                    testBoat.hurtServer(world,world.damageSources().explosion(null),2);
                });
                screenshot(mc,"saved.png");
                advance();
            }
            case 7 -> {
                if(!p.getMainHandItem().isEmpty())return;
                mc.options.keyUp.setDown(true);
                advance();
            }
            case 8 -> {
                if(p.getZ()<site.getZ()+12.25)return;
                mc.options.keyUp.setDown(false);
                advance();
            }
            case 9 -> {
                if(ticks<12)return;
                if(!net.minecraft.network.chat.Component.translatable("cofire.patch.ended").getString().equals(notice))return;
                screenshot(mc,"quay.png");
                server(user->{
                    var world=user.level();
                    check(testBoat.getZ()>site.getZ()+12.25 && testBoat.getControllingPassenger()==user,"docked under control");
                    check(world.getBlockState(testBoat.blockPosition()).is(Blocks.WATER),"centre still in water");
                    testBoat.hurtServer(world,world.damageSources().explosion(null),8);
                    check(testBoat.isRemoved(),"quay ended patch");
                });
                advance();
            }
            case 10 -> {
                if(ticks<15 || p.isPassenger())return;
                screenshot(mc,"wreck.png");
                advance();
            }
            default -> {if(ticks>10)complete();}
        }
    }

    private static void sail(Minecraft mc){
        var p=mc.player;
        if(ticks>220)throw new AssertionError("sail stage "+stage+" pos "+p.position()+" held "+p.getMainHandItem()+" wear "+p.getMainHandItem().getDamageValue());
        if(stage==0){
            if(ticks<35)return;
            site=p.blockPosition().below().north(2);
            server(user->{
                user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                var world=user.level();
                user.getData(MxtAttachments.CULTIVATION).setRealmStage(world.registryAccess()
                    .lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(id("dongxu")).orElseThrow());
                for(int i=-3;i<=11;i++)for(int j=-1;j<=1;j++){
                    var at=site.south(i).east(j);
                    world.setBlockAndUpdate(at,(i==0?Blocks.GOLD_BLOCK:Blocks.STONE_BRICKS).defaultBlockState());
                    world.setBlockAndUpdate(at.above(),(j!=0 || i==11?Blocks.CUT_COPPER:Blocks.AIR).defaultBlockState());
                    world.setBlockAndUpdate(at.above(2),Blocks.AIR.defaultBlockState());
                }
                user.teleportTo(site.getX()+.5,site.getY()+1,site.getZ()+2.5);
                user.setItemInHand(MAIN_HAND,item("rough_8"));
                user.getInventory().setItem(1,item("g_sail"));
                user.inventoryMenu.broadcastChanges();
            });
            advance();
        }else if(stage==1){
            if(ticks<15 || !p.onGround() || !p.getMainHandItem().is(item("rough_8").getItem()))return;
            center(mc,site);
            advance();
        }else if(stage==2){
            if(ticks<5 || !p.getMainHandItem().isEmpty())return;
            screenshot(mc,"survey.png");
            advance();
        }else if(stage==3){
            if(ticks<10)return;
            select(mc,1);
            p.setYRot(0);
            p.setXRot(15);
            mc.options.keyUp.setDown(true);
            advance();
        }else if(stage==4){
            if(p.getZ()-site.getZ()<8.5)return;
            mc.options.keyUp.setDown(false);
            p.setYRot(180);
            advance();
        }else if(stage==5){
            if(ticks<18)return;
            check(p.getMainHandItem().is(item("g_sail").getItem()),"sail slot");
            server(user->check(user.blockPosition().getZ()-site.getZ()>=8,"walked downwind"));
            screenshot(mc,"downwind.png");
            advance();
        }else if(stage==6){
            if(ticks<8)return;
            mc.gameMode.useItem(p,MAIN_HAND);
            advance();
        }else if(stage==7){
            if(ticks<20 || !p.blockPosition().equals(site.above()) || p.getMainHandItem().getDamageValue()!=1)return;
            server(user->{
                check(user.blockPosition().equals(site.above()) && user.getMainHandItem().getDamageValue()==1,"server return");
                user.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,item("rough_12"));
                user.inventoryMenu.broadcastChanges();
            });
            screenshot(mc,"returned.png");
            advance();
        }else if(stage==8){
            if(ticks<10 || p.getOffhandItem().isEmpty())return;
            mc.options.keyShift.setDown(true);
            advance();
        }else if(stage==9){
            if(ticks<8)return;
            mc.gameMode.useItem(p,MAIN_HAND);
            advance();
        }else if(stage==10){
            mc.options.keyShift.setDown(false);
            if(ticks<15 || !p.getOffhandItem().isEmpty() || p.getMainHandItem().isDamaged())return;
            server(user->check(user.getOffhandItem().isEmpty() && user.getMainHandItem().is(item("g_sail").getItem())
                    && !user.getMainHandItem().isDamaged(),"server mend"));
            screenshot(mc,"mended.png");
            advance();
        }else if(ticks>12)complete();
    }

    private static void mudtrail(Minecraft mc){
        var p=mc.player;
        if(ticks>160)throw new AssertionError("mudtrail stage "+stage+" at "+p.position()+" held "+p.getMainHandItem());
        if(stage==0){
            if(ticks<35)return;
            site=p.blockPosition().below();
            server(user->{
                user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                var world=user.level();
                world.getServer().getCommands().performPrefixedCommand(world.getServer().createCommandSourceStack(),"time set noon");
                for(int i=-2;i<=9;i++)for(int j=-3;j<=3;j++){
                    var at=site.north(i).east(j);
                    world.setBlockAndUpdate(at,Blocks.MUD.defaultBlockState());
                    world.setBlockAndUpdate(at.above(),Blocks.AIR.defaultBlockState());
                    world.setBlockAndUpdate(at.above(2),Blocks.AIR.defaultBlockState());
                }
                user.teleportTo(site.getX()+.5,site.getY()+1,site.getZ()+.5);
                var key=ResourceKey.create(MxtResourceKeys.TALISMAN,id("sg_trace"));
                var symbol=MxtItems.TALISMAN.get().getDefaultInstance();
                symbol.set(MxtDataComponents.TALISMAN,new TalismanComponent(java.util.Optional.of(user.registryAccess().lookupOrThrow(MxtResourceKeys.TALISMAN).getOrThrow(key)),TalismanComponent.TriggerMode.FIRE));
                user.setItemInHand(MAIN_HAND,symbol);
                user.inventoryMenu.broadcastChanges();
            });
            advance();
        }else if(stage==1){
            if(ticks<10 || !p.getMainHandItem().has(MxtDataComponents.TALISMAN) || !p.onGround())return;
            p.setYRot(180);
            mc.options.keyUp.setDown(true);
            advance();
        }else if(stage==2){
            if(site.getZ()+.5-p.getZ()<4)return;
            mc.options.keyUp.setDown(false);
            advance();
        }else if(stage==3){
            p.setYRot(0);
            p.setXRot(36);
            if(ticks<15)return;
            screenshot(mc,"bare.png");
            advance();
        }else if(stage==4){
            if(ticks<6)return;
            mc.gameMode.useItem(p,MAIN_HAND);
            advance();
        }else if(stage==5){
            if(!p.getMainHandItem().isEmpty() || ticks<24)return;
            server(user->check(user.getMainHandItem().isEmpty(),"server consumed mudtrail"));
            screenshot(mc,"tracks.png");
            advance();
        }else if(ticks>=70){
            screenshot(mc,"clear.png");
            complete();
        }
    }

    private static void desk(Minecraft mc){
        boolean repair=SCENARIO.equals("wetdesk");
        boolean silk=SCENARIO.equals("silkdesk");
        String stock=silk?"ink_silk":"ink_paper";
        boolean bridge=silk || repair || SCENARIO.equals("bridgedesk");
        boolean hand=bridge || SCENARIO.equals("handdesk");
        if(ticks>400)throw new AssertionError("desk timeout "+stage);
        var p=mc.player;
        if(stage==0){
            if(ticks<35)return;
            site=hand?p.blockPosition().north(2):p.blockPosition().north(1).below();
            server(user->{
                user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                var world=user.level();
                world.getServer().getCommands().performPrefixedCommand(world.getServer().createCommandSourceStack(),"time set noon");
                world.setBlockAndUpdate(site,com.iafenvoy.cofire.registry.CofireBlocks.SCRIPT_DESK.get().defaultBlockState());
                world.setBlockAndUpdate(site.east(),BuiltInRegistries.BLOCK.getOptional(id("drying_rack")).orElseThrow().defaultBlockState());
                world.setBlockAndUpdate(site.west(),BuiltInRegistries.BLOCK.getOptional(id("inkstone")).orElseThrow().defaultBlockState());
                if(hand){
                    var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("heti")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    user.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),40);
                    user.getInventory().setItem(2,new ItemStack(item("glass_sedge").getItem(),2));
                }
                var sheet=item(stock);
                if(SCENARIO.equals("darkdesk"))sheet.set(com.iafenvoy.cofire.registry.CofireDataComponents.SMOKE_INK.get(),true);
                user.setItemInHand(MAIN_HAND,sheet);
                user.getInventory().setItem(1,item("brush"));
                user.inventoryMenu.broadcastChanges();
            });
            advance();
            return;
        }
        if(!(mc.level.getBlockEntity(site) instanceof com.iafenvoy.cofire.crafting.ScriptDesk.Desk desk))return;
        if(stage==1){
            if(!p.getMainHandItem().is(item(stock).getItem()))return;
            center(mc,site);
            advance();
        }else if(stage==2){
            if(desk.sheet().isEmpty())return;
            select(mc,1);
            advance();
        }else if(stage==3){
            if(!p.getMainHandItem().is(item("brush").getItem()))return;
            center(mc,site);
            advance();
        }else if(stage==4){
            if(!p.getMainHandItem().isEmpty() || ticks<20)return;
            screenshot(mc,"sheet.png");
            advance();
        }else{
            if(hand){
                String route=bridge?"541236|78B6!":"541236|7896!";
                int n=stage-5;
                if(repair && n>=10 && n<15){
                    var sheet=desk.sheet();
                    String path=Workshop.inspect(sheet).strokes();
                    switch(n){
                        case 10 -> {
                            if(!path.equals("541236|78J"))return;
                            mc.options.keyShift.setDown(true);advance();
                        }
                        case 11 -> {if(ticks<4 || !p.isShiftKeyDown())return;center(mc,site);advance();}
                        case 12 -> {
                            var trial=Workshop.trial(sheet).orElse(null);
                            if(trial==null || ticks<5)return;
                            check(trial.attempts()==1 && trial.design().isEmpty(),"wet proof rejected");
                            screenshot(mc,"backflow.png");
                            hit(mc,site,.5,1,.83);advance();
                        }
                        case 13 -> {
                            if(!path.equals("541236|78"))return;
                            var ink=Workshop.ink(sheet).orElseThrow();
                            check(ink.spent()==9 && ink.blots()==1 && ink.scrapes()==0,"blotted without refund");
                            mc.options.keyShift.setDown(false);
                            advance();
                        }
                        case 14 -> {
                            if(ticks<7 || p.isShiftKeyDown() || mc.level.getGameTime()<Workshop.ink(sheet).orElseThrow().firstDry()+5)return;
                            screenshot(mc,"repair.png");center(mc,site);advance();
                        }
                    }
                    return;
                }
                if(repair && n>=15)n-=5;
                if(silk && n<10){
                    if(!Workshop.inspect(desk.sheet()).strokes().equals(route.substring(0,n)))return;
                    for(int i=n;i<n+2;i++){
                        int cell="5412364785".charAt(i)-'1';
                        hit(mc,site,(cell%3+.5)/3,1,(cell/3+.5)/3);
                        advance();
                    }
                    return;
                }
                if(silk && n==10 && Workshop.inspect(desk.sheet()).strokes().equals(route.substring(0,10))){
                    var ink=Workshop.ink(desk.sheet()).orElseThrow();
                    check(ink.dries()-20<ink.firstDry() && ink.moisture().getLast()==1,"silk crossed before drying");
                }
                if(ticks<(repair && n<10?2:7))return;
                if(n<route.length()){
                    if(!Workshop.inspect(desk.sheet()).strokes().equals(route.substring(0,n)))return;
                    int cell=(bridge?"541236478566":"541236478966").charAt(n)-'1';
                    hit(mc,site,n==11?.96:(cell%3+.5)/3,1,(cell/3+.5)/3);
                    advance();return;
                }
                switch(n){
                    case 12 -> {
                        if(!Workshop.inspect(desk.sheet()).strokes().equals(route))return;
                        mc.options.keyShift.setDown(true);advance();
                    }
                    case 13 -> {if(!p.isShiftKeyDown())return;center(mc,site);advance();}
                    case 14 -> {
                        if(Workshop.trial(desk.sheet()).flatMap(t->t.design()).filter(id("survey")::equals).isEmpty())return;
                        if(repair)check(Workshop.trial(desk.sheet()).orElseThrow().attempts()==2
                                && Workshop.ink(desk.sheet()).orElseThrow().spent()==12,"second proof at ink limit");
                        screenshot(mc,"proof.png");mc.options.keyShift.setDown(false);advance();
                    }
                    case 15 -> {if(p.isShiftKeyDown())return;hit(mc,site,.5,.65,1);advance();}
                    case 16 -> {
                        if(!desk.sheet().isEmpty() || !Workshop.inspect(p.getMainHandItem()).strokes().equals(route))return;
                        select(mc,2);advance();
                    }
                    case 17 -> {p.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,BlockPos.ZERO,net.minecraft.core.Direction.DOWN));advance();}
                    case 18 -> {if(p.getOffhandItem().getCount()!=2)return;select(mc,1);advance();}
                    case 19 -> {
                        if(!p.getMainHandItem().is(item(stock).getItem()))return;
                        server(user->{observed=user;balance=qi(user);});
                        advance();
                    }
                    case 20 -> {center(mc,site.east());advance();}
                    case 21 -> {
                        if(!p.getMainHandItem().isEmpty() || p.getOffhandItem().getCount()!=1)return;
                        server(user->{
                            check(payments==1 && Math.abs(spent-5)<.01,"survey debit "+spent);
                            observed=null;
                            check(user.level().getBlockEntity(site.east()) instanceof com.iafenvoy.cofire.crafting.DryingRack.Rack r && r.remaining().size()==1,"survey hanging");
                        });
                        screenshot(mc,"wet.png");advance();
                    }
                    case 22 -> {if(!p.level().getBlockState(site.east()).toString().contains("ready=true"))return;center(mc,site.east());advance();}
                    case 23 -> {
                        if(!p.getMainHandItem().has(MxtDataComponents.TALISMAN))return;
                        check(p.getMainHandItem().get(MxtDataComponents.TALISMAN).talisman().orElseThrow().is(id("survey")),"survey collected");
                        screenshot(mc,"result.png");complete();
                    }
                }
                return;
            }
            if(SCENARIO.equals("splitdesk")){
                String[] paths={"541236|78B6!","541236|78J6!","541236|7896^","541236|7896!","541236|7896!"};
                String[] shots={"bridge","wet","narrow","outlet","fork"};
                int[] frames={16,19,22,23,9};
                int k=stage-5;
                p.setYRot(180);
                p.setXRot(58);
                if(ticks==2)server(user->{
                    var world=user.level();
                    var table=(com.iafenvoy.cofire.crafting.ScriptDesk.Desk)world.getBlockEntity(site);
                    table.sheet().set(com.iafenvoy.cofire.registry.CofireDataComponents.INK.get(),paths[k]);
                    table.setChanged();
                    world.sendBlockUpdated(site,table.getBlockState(),table.getBlockState(),3);
                });
                if(ticks<15 || !Workshop.inspect(desk.sheet()).strokes().equals(paths[k])
                        || p.tickCount%84!=frames[k]*3+2)return;
                check(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult target && target.getBlockPos().equals(site),"desk aim");
                screenshot(mc,shots[k]+".png");
                if(k==4)complete();else advance();
                return;
            }
            boolean dark=SCENARIO.equals("darkdesk");
            if(desk.sheet().getOrDefault(com.iafenvoy.cofire.registry.CofireDataComponents.SMOKE_INK.get(),false)!=dark)
                throw new AssertionError("wrong pigment on synced desk");
            String route=dark?"741596":"147852369";
            int n=stage-5;
            if(ticks<6 || !Workshop.inspect(desk.sheet()).strokes().equals(route.substring(0,n)))return;
            if(n==route.length()){
                p.setYRot(180);
                p.setXRot(58);
                if(ticks<20)return;
                screenshot(mc,"trace.png");
                complete();
            }else{
                int cell=route.charAt(n)-'1';
                hit(mc,site,(cell%3+.5)/3,1,(cell/3+.5)/3);
                advance();
            }
        }
    }

    private static net.minecraft.world.entity.monster.Monster hookTarget;
    private static net.minecraft.world.entity.LivingEntity chimeAlly,behindWall;
    private static void chimeRecord(ServerPlayer user){
        var blank=user.getMainHandItem();
        var data=blank.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
        var trials=data.getIntArray("cofire:chime_trial").orElseThrow();
        long ready=data.getLongOr("cofire:polished",-1);
        check(blank.is(item("chime_blank").getItem()) && trials[3]==1 && trials[0]==0
                && ready>user.level().getGameTime(),"repair pending");
        LOGGER.info("CHIME_RECORD {} {} {}",user.getUUID(),ready,user.level().getGameTime());
    }
    private static void chimeSave(Minecraft mc){
        var p=mc.player;
        var hand=p.getMainHandItem();
        var data=hand.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        var trial=data.getIntArray("cofire:chime_trial").orElse(new int[6]);
        long now=p.level().getGameTime();
        if(ticks>(stage==3?2900:400))throw new AssertionError("chime save stage "+stage+" "+hand+" "+data);
        if(ticks<6)return;
        switch(stage){
            case 0 -> {
                if(ticks<35)return;
                site=p.blockPosition().north(2);
                if(SCENARIO.equals("chimeresume")){
                    server(ClientSmokeProbe::chimeRecord);
                    stage=8;ticks=0;return;
                }
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("dujie")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    user.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),30);
                    user.level().setBlockAndUpdate(site,BuiltInRegistries.BLOCK.getOptional(id("forge_bench")).orElseThrow().defaultBlockState());
                    user.level().setBlockAndUpdate(site.above(3),Blocks.SEA_LANTERN.defaultBlockState());
                    user.setItemInHand(MAIN_HAND,item("thunder_sand"));
                    user.setItemInHand(OFF_HAND,item("ore_root"));
                    user.getInventory().setItem(2,item("ore_axis"));
                    user.inventoryMenu.broadcastChanges();
                });
                advance();
            }
            case 1 -> {
                if(!hand.is(item("thunder_sand").getItem()))return;
                hit(mc,site,.5,1,.85);advance();
            }
            case 2 -> {
                if(!hand.is(item("chime_blank").getItem()))return;
                check(p.getOffhandItem().isEmpty() && p.getInventory().countItem(item("ore_axis").getItem())==0,
                        "materials spent");
                screenshot(mc,"polish.png");
                LOGGER.info("CHIME_POLISH {} {}",now,data.getLongOr("cofire:polished",-1));
                advance();
            }
            case 3 -> {
                if(now<data.getLongOr("cofire:polished",Long.MAX_VALUE)+5)return;
                hit(mc,site,.5,1,.5);advance();
            }
            case 4 -> {
                if(ticks<20 || data.getLongOr("cofire:ring",-1)<0)return;
                hit(mc,site,.5,1,.5);advance();
            }
            case 5 -> {
                if(trial[5]!=1)return;
                screenshot(mc,"mistune.png");advance();
            }
            case 6 -> {hit(mc,site,.5,1,.15);advance();}
            case 7 -> {
                if(trial[3]!=1)return;
                server(ClientSmokeProbe::chimeRecord);
                screenshot(mc,"repair.png");advance();
            }
            case 8 -> {
                if(SCENARIO.equals("chimesave")){complete();return;}
                hit(mc,site,.5,1,.5);advance();
            }
            case 9 -> {
                if(ticks==10)screenshot(mc,"restored.png");
                check(data.getLongOr("cofire:ring",-1)<0,"cannot start during repair");
                if(now<data.getLongOr("cofire:polished",Long.MAX_VALUE)+4)return;
                advance();
            }
            case 10,12,14 -> {
                check(trial[0]==(stage-10)/2 && trial[3]==1 && trial[5]==0,"echo count "+trial[0]);
                hit(mc,site,.5,1,.5);advance();
            }
            case 11,13,15 -> {
                long start=data.getLongOr("cofire:ring",-1);
                if(start<0 || now-start<80)return;
                hit(mc,site,.5,1,.5);advance();
            }
            case 16 -> {
                if(!hand.is(item("arms_peak_chime").getItem()))return;
                server(user->{
                    var out=user.getMainHandItem();
                    check(out.get(MxtDataComponents.QUALITY).is(id("high"))
                            && out.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().getIntOr("cofire:forge_score",-1)==92
                            && user.getInventory().countItem(item("chime_blank").getItem())==0,"saved chime 92 points");
                });
                screenshot(mc,"finished.png");advance();
            }
            case 17 -> complete();
        }
        if(stage==12)screenshot(mc,"echo.png");
    }

    private static void chime(Minecraft mc){
        var p=mc.player;
        var silence=com.iafenvoy.cofire.registry.CofireControlEffects.SILENCE;
        var pin=com.iafenvoy.cofire.registry.CofireControlEffects.PIN;
        if(ticks>440)throw new AssertionError("chime stage "+stage+" using="+p.isUsingItem()+" hand="+p.getMainHandItem());
        if(ticks<5)return;
        switch(stage){
            case 0 -> {
                if(ticks<35)return;
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("dujie")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    user.setItemInHand(MAIN_HAND,item("arms_peak_chime"));
                    user.getInventory().setItem(6,item("g_silence"));
                    user.getInventory().setItem(7,item("arms_mind_pagoda"));
                    user.getFoodData().setFoodLevel(12);
                    user.setHealth(8);
                    var world=user.level();
                    var cow=net.minecraft.world.entity.EntityType.COW.create(world,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    cow.setPos(user.position().add(1.2,0,3));
                    cow.setNoAi(true);
                    check(world.addFreshEntity(cow),"spawn ally");
                    cow.setHealth(1);
                    cow.addEffect(new net.minecraft.world.effect.MobEffectInstance(pin,600));
                    chimeAlly=cow;
                    var board=world.getScoreboard();
                    var team=board.addPlayerTeam("chime");
                    board.addPlayerToTeam(user.getScoreboardName(),team);
                    board.addPlayerToTeam(cow.getScoreboardName(),team);
                    var other=net.minecraft.world.entity.EntityType.COW.create(world,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    other.setPos(user.position().add(-4,0,0));
                    other.setNoAi(true);
                    check(world.addFreshEntity(other),"spawn behind wall");
                    other.setHealth(1);
                    behindWall=other;
                    board.addPlayerToTeam(other.getScoreboardName(),team);
                    for(int y=0;y<3;y++)world.setBlockAndUpdate(user.blockPosition().west(2).above(y),Blocks.STONE.defaultBlockState());
                    world.setBlockAndUpdate(user.blockPosition().south(3).east(2).below(),Blocks.SEA_LANTERN.defaultBlockState());
                    user.inventoryMenu.broadcastChanges();
                });
                advance();
            }
            case 1 -> {
                if(!p.getMainHandItem().is(item("arms_peak_chime").getItem()))return;
                p.setYRot(0);p.setXRot(12);
                mc.options.keyUse.setDown(true);advance();
            }
            case 2 -> {
                if(!p.isUsingItem() || ticks<9)return;
                screenshot(mc,"channel.png");
                mc.options.keyUse.setDown(false);advance();
            }
            case 3 -> {
                if(p.isUsingItem() || ticks<16)return;
                server(u->check(!u.isUsingItem() && !u.getMainHandItem().isDamaged() && chimeAlly.getHealth()==1,
                        "early release using="+u.isUsingItem()+" damage="+u.getMainHandItem().getDamageValue()+" health="+chimeAlly.getHealth()));
                advance();
            }
            case 4 -> {mc.options.keyUse.setDown(true);advance();}
            case 5 -> {
                if(!p.isUsingItem() || ticks<12)return;
                server(u->{
                    check(u.isUsingItem(),"server channeling");
                    u.addEffect(new net.minecraft.world.effect.MobEffectInstance(silence,40));
                });
                advance();
            }
            case 6 -> {
                if(!p.hasEffect(silence))return;
                mc.options.keyUse.setDown(false);
                screenshot(mc,"interrupted.png");
                server(u->check(!u.isUsingItem() && !u.getMainHandItem().isDamaged()
                        && !u.getCooldowns().isOnCooldown(u.getMainHandItem()) && chimeAlly.hasEffect(pin),"silence interrupted"));
                advance();
            }
            case 7 -> {
                if(p.hasEffect(silence))return;
                mc.options.keyUse.setDown(true);advance();
            }
            case 8 -> {
                if(ticks<24 || !p.isUsingItem())return;
                screenshot(mc,"rescue.png");
                server(u->check(u.isUsingItem() && chimeAlly.getHealth()==1,"no early heal"));
                advance();
            }
            case 9 -> {
                if(!p.getCooldowns().isOnCooldown(p.getMainHandItem()))return;
                mc.options.keyUse.setDown(false);
                screenshot(mc,"healed.png");
                server(u->check(u.getHealth()==16 && behindWall.getHealth()==1 && chimeAlly.getHealth()==9 && !chimeAlly.hasEffect(pin) && u.getMainHandItem().getDamageValue()==1
                        && u.getCooldowns().isOnCooldown(u.getMainHandItem()),"channel complete, ally healed and freed"));
                advance();
            }
            case 10 -> {
                select(mc,6);
                mc.options.keyShift.setDown(true);
                advance();
            }
            case 11 -> {
                if(!p.isShiftKeyDown() || !p.getMainHandItem().is(item("g_silence").getItem()))return;
                mc.gameMode.useItem(p,MAIN_HAND);
                advance();
            }
            case 12 -> {
                mc.options.keyShift.setDown(false);
                if(!p.hasEffect(silence) || p.getMainHandItem().getDamageValue()!=1)return;
                screenshot(mc,"banner.png");
                server(u->check(u.hasEffect(silence) && !chimeAlly.hasEffect(silence),"banner radius"));
                mc.options.keyUp.setDown(true);
                advance();
            }
            case 13 -> {
                if(ticks<12)return;
                mc.options.keyUp.setDown(false);
                if(ticks<21)return;
                server(u->check(chimeAlly.hasEffect(silence),"moving banner reached ally distance="+u.distanceTo(chimeAlly)
                        +" active="+u.hasEffect(silence)+" hand="+u.getMainHandItem()));
                advance();
            }
            case 14 -> {
                if(ticks<115 || p.hasEffect(silence))return;
                server(u->check(!u.hasEffect(silence) && !chimeAlly.hasEffect(silence),"banner expired"));
                advance();
            }
            case 15 -> {
                if(p.getCooldowns().isOnCooldown(p.getInventory().getItem(6)))return;
                select(mc,7);
                advance();
            }
            case 16 -> {
                if(!p.getMainHandItem().is(item("arms_mind_pagoda").getItem()))return;
                mc.gameMode.useItem(p,MAIN_HAND);
                advance();
            }
            case 17 -> {
                if(!p.getCooldowns().isOnCooldown(p.getMainHandItem()))return;
                check(p.getMainHandItem().getDamageValue()==1,"ward wear");
                screenshot(mc,"pagoda.png");
                select(mc,6);
                mc.options.keyShift.setDown(true);
                advance();
            }
            case 18 -> {
                if(!p.isShiftKeyDown() || !p.getMainHandItem().is(item("g_silence").getItem()))return;
                mc.gameMode.useItem(p,MAIN_HAND);
                advance();
            }
            case 19 -> {
                mc.options.keyShift.setDown(false);
                if(!p.hasEffect(silence) || ticks<16)return;
                server(u->check(u.distanceTo(chimeAlly)<3 && u.hasEffect(silence) && !chimeAlly.hasEffect(silence),
                        "pagoda protects ally but not caster"));
                screenshot(mc,"ward.png");
                advance();
            }
            case 20 -> {
                if(ticks<36)return;
                server(u->check(chimeAlly.hasEffect(silence),"same banner resumes after ward"));
                advance();
            }
            case 21 -> {
                if(p.getCooldowns().isOnCooldown(p.getInventory().getItem(7)))return;
                select(mc,7);
                advance();
            }
            case 22 -> {
                mc.gameMode.useItem(p,MAIN_HAND);
                advance();
            }
            case 23 -> {
                if(p.getMainHandItem().getDamageValue()!=2)return;
                server(u->{
                    check(chimeAlly.distanceTo(u)<4,"second ward in range");
                    chimeAlly.setPos(u.position().add(0,0,4.5));
                });
                advance();
            }
            case 24 -> {
                server(u->{
                    chimeAlly.setPos(u.position().add(0,0,2));
                    chimeAlly.addEffect(new net.minecraft.world.effect.MobEffectInstance(silence,30));
                    check(chimeAlly.hasEffect(silence),"ward broken after leaving and returning");
                });
                advance();
            }
            case 25 -> complete();
        }
    }

    private static void stepDesk(Minecraft mc){
        var p=mc.player;
        var inv=p.getInventory();
        var feet=net.minecraft.world.entity.EquipmentSlot.FEET;
        var custom=net.minecraft.core.component.DataComponents.CUSTOM_DATA;
        var tag=p.getItemBySlot(feet).getOrDefault(custom,net.minecraft.world.item.component.CustomData.EMPTY);
        if(ticks>(stage==8?2300:170))throw new AssertionError("step stage "+stage+" hand="+p.getMainHandItem()+" off="+p.getOffhandItem()+" feet="+p.getItemBySlot(feet));
        if(ticks<6)return;
        switch(stage){
            case 0 -> {
                if(ticks<35)return;
                site=p.blockPosition().north(2);
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("heti")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    user.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),40);
                    user.level().setBlockAndUpdate(site,Blocks.SMITHING_TABLE.defaultBlockState());
                    user.level().setBlockAndUpdate(site.east(),BuiltInRegistries.BLOCK.getOptional(id("forge_bench")).orElseThrow().defaultBlockState());
                    user.setItemInHand(MAIN_HAND,item("herb_echo"));
                    user.setItemInHand(OFF_HAND,item("coil"));
                    user.getInventory().setItem(1,item("ore_ring"));
                    user.getInventory().setItem(2,item("lining_hide"));
                    user.getInventory().setItem(3,item("signal_tab"));
                    user.getInventory().setItem(4,Items.SHEARS.getDefaultInstance());
                    user.inventoryMenu.broadcastChanges();
                });
                advance();
            }
            case 1 -> {
                if(!p.getMainHandItem().is(item("herb_echo").getItem()) || !p.onGround())return;
                hit(mc,site,.5,1,.5);advance();
            }
            case 2 -> {
                if(ticks<8)return;
                screenshot(mc,"beat.png");mc.options.keyJump.setDown(true);advance();
            }
            case 3 -> {
                mc.options.keyJump.setDown(false);
                check(!p.onGround(),"jumped");
                screenshot(mc,"jump.png");advance();
            }
            case 4 -> {
                if(!p.onGround() || inv.countItem(item("stride_core").getItem())!=1)return;
                check(inv.getItem(4).getDamageValue()==1 && inv.countItem(item("signal_tab").getItem())==0 && p.getOffhandItem().isEmpty(),"trimmed on landing");
                screenshot(mc,"spring.png");select(mc,1);advance();
            }
            case 5 -> {
                p.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,BlockPos.ZERO,net.minecraft.core.Direction.DOWN));
                advance();
            }
            case 6 -> {
                if(!p.getOffhandItem().is(item("ore_ring").getItem()))return;
                for(int n=0;n<9;n++)if(inv.getItem(n).is(item("stride_core").getItem()))select(mc,n);
                advance();
            }
            case 7 -> {hit(mc,site.east(),.5,1,.85);advance();}
            case 8 -> {
                if(ticks<2070 || !p.getMainHandItem().is(item("boot_blank").getItem()))return;
                hit(mc,site.east(),.5,1,.5);advance();
            }
            case 9 -> {
                if(ticks==14)screenshot(mc,"heel.png");
                if(ticks<47)return;
                hit(mc,site.east(),.5,1,.15);advance();
            }
            case 10 -> {
                if(inv.countItem(item("arms_anchor_boots").getItem())!=1)return;
                check(p.getOffhandItem().isEmpty() && inv.countItem(item("lining_hide").getItem())==0,"boot settlement");
                for(int n=0;n<9;n++)if(inv.getItem(n).is(item("arms_anchor_boots").getItem()))select(mc,n);
                advance();
            }
            case 11 -> {screenshot(mc,"boots.png");mc.gameMode.useItem(p,MAIN_HAND);advance();}
            case 12 -> {
                if(!p.getItemBySlot(feet).is(item("arms_anchor_boots").getItem()))return;
                mc.options.keyShift.setDown(true);advance();
            }
            case 13 -> {
                if(!p.isShiftKeyDown())return;
                hit(mc,p.blockPosition().below(),.5,1,.5);advance();
            }
            case 14 -> {
                var stack=p.getItemBySlot(feet);
                if(!p.getCooldowns().isOnCooldown(stack) || stack.getDamageValue()!=1)return;
                screenshot(mc,"brace.png");
                server(user->{
                    user.knockback(.6,1,0);
                    var v=user.getDeltaMovement();
                    LOGGER.info("STEP_BRACE {}",v);
                    check(Math.abs(v.x+.24)<.01 && v.y>.34,"brace preserves vertical");
                });
                advance();
            }
            case 15 -> {
                mc.options.keyShift.setDown(false);
                if(!p.onGround() || ticks<20)return;
                server(user->{
                    user.getInventory().setItem(6,item("stride_core"));
                    user.getInventory().setItem(7,Items.CLOCK.getDefaultInstance());
                    user.level().setBlockAndUpdate(site.above(3),Blocks.SEA_LANTERN.defaultBlockState());
                    user.inventoryMenu.broadcastChanges();
                });
                advance();
            }
            case 16 -> {
                if(!inv.getItem(6).is(item("stride_core").getItem()))return;
                select(mc,6);advance();
            }
            case 17 -> {hit(mc,site,.5,1,.5);advance();}
            case 18 -> {
                if(!tag.contains("cofire:spring_start"))return;
                check(inv.getItem(6).isEmpty(),"spring consumed");
                select(mc,7);mc.options.keyShift.setDown(true);advance();
            }
            case 19 -> {
                if(!p.isShiftKeyDown())return;
                hit(mc,site,.5,1,.5);advance();
            }
            case 20 -> {
                mc.options.keyShift.setDown(false);
                check(!tag.contains("cofire:first_step"),"no premature footfall");
                p.setYRot(0);p.setXRot(20);
                mc.options.keyUp.setDown(true);advance();
            }
            case 21 -> {
                if(ticks>15)mc.options.keyUp.setDown(false);
                if(!tag.contains("cofire:first_step"))return;
                mc.options.keyUp.setDown(false);
                LOGGER.info("STEP_OFFSET {}",tag.copyTag().getIntOr("cofire:first_step",99));
                screenshot(mc,"timing.png");advance();
            }
            case 22 -> {
                if(ticks<20)return;
                server(user->user.level().setBlockAndUpdate(user.blockPosition(),Blocks.WATER.defaultBlockState()));
                advance();
            }
            case 23 -> {
                if(tag.contains("cofire:spring_start") || !p.isInWater())return;
                check(!tag.contains("cofire:first_step") && p.getItemBySlot(feet).getDamageValue()==1,"wet boots");
                screenshot(mc,"wetfeet.png");
                server(user->{
                    var shoes=user.getItemBySlot(feet);
                    var data=shoes.getOrDefault(custom,net.minecraft.world.item.component.CustomData.EMPTY);
                    check(user.isInWater() && shoes.is(item("arms_anchor_boots").getItem()) && shoes.getDamageValue()==1
                            && !data.contains("cofire:spring_start") && !data.contains("cofire:first_step"),"wet settlement");
                    LOGGER.info("STEP_WET verified");
                });
                advance();
            }
            case 24 -> complete();
        }
    }

    private static void bowDesk(Minecraft mc){
        if(ticks>520)throw new AssertionError("spider bow stage "+stage);
        var p=mc.player;
        if(ticks<12)return;
        switch(stage){
            case 0 -> {
                if(ticks<35)return;
                site=p.blockPosition().north(2);
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("yuanying")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    user.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),40);
                    user.level().setBlockAndUpdate(site.below(),Blocks.CAMPFIRE.defaultBlockState());
                    user.level().setBlockAndUpdate(site,BuiltInRegistries.BLOCK.getOptional(id("forge_bench")).orElseThrow().defaultBlockState());
                    var level=user.level();
                    level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
                    var den=user.blockPosition().south(2);
                    level.setBlockAndUpdate(den.above(2),Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(site.west(),BuiltInRegistries.BLOCK.getOptional(id("rbc_vein/spring")).orElseThrow().defaultBlockState());
                    hookTarget=EntityType.SPIDER.create(level,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    hookTarget.setNoAi(true);
                    hookTarget.setPos(user.position().add(0,0,2));
                    check(level.addFreshEntity(hookTarget),"spawn spider");
                    user.setItemInHand(MAIN_HAND,Items.SHEARS.getDefaultInstance());
                    user.setItemInHand(OFF_HAND,item("timber"));
                    user.getInventory().setItem(1,item("split_tongs"));
                    user.getInventory().setItem(2,Items.IRON_AXE.getDefaultInstance());
                    user.getInventory().setItem(3,item("ringing_iron"));
                    user.getInventory().setItem(4,Items.CHARCOAL.getDefaultInstance());
                    user.inventoryMenu.broadcastChanges();
                });
                mc.options.keyShift.setDown(true);
                stage=20;ticks=0;
            }
            case 20 -> {
                if(!p.isShiftKeyDown() || !p.getMainHandItem().is(Items.SHEARS))return;
                p.setYRot(0);p.setXRot(26);advance();
            }
            case 21 -> {
                if(!(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult ray) || ray.getEntity().getType()!=EntityType.SPIDER)return;
                screenshot(mc,"silk.png");
                mc.gameMode.interact(p,ray.getEntity(),ray,MAIN_HAND);advance();
            }
            case 22 -> {
                if(p.getInventory().countItem(item("beast_spider_b").getItem())!=1)return;
                check(p.getMainHandItem().getDamageValue()==1,"sheared cord");
                mc.options.keyShift.setDown(false);
                server(user->{
                    check(hookTarget.isAlive(),"living spider");
                    user.level().setBlockAndUpdate(hookTarget.blockPosition().above(2),Blocks.AIR.defaultBlockState());
                    hookTarget.discard();
                });
                select(mc,2);advance();
            }
            case 23 -> {
                if(p.isShiftKeyDown() || !p.getMainHandItem().is(Items.IRON_AXE))return;
                hit(mc,site.west(),.5,1,.5);advance();
            }
            case 24 -> {
                var bag=p.getInventory();
                if(bag.countItem(item("ore_spring").getItem())!=1)return;
                check(p.getMainHandItem().getDamageValue()==1 && mc.level.isEmptyBlock(site.west()),"silver harvested");
                server(user->{
                    var manager=user.level().getServer().getAdvancements();
                    check(user.getAdvancements().getOrStartProgress(java.util.Objects.requireNonNull(
                            manager.get(id("guide/bow_stock")))).isDone(),"bow materials advancement");
                    check(!user.getAdvancements().getOrStartProgress(java.util.Objects.requireNonNull(
                            manager.get(id("guide/bow_sealed")))).isDone(),"no premature bow advancement");
                });
                screenshot(mc,"silver.png");
                for(int n=0;n<9;n++)if(bag.getItem(n).is(item("ore_spring").getItem()))select(mc,n);
                stage=1;ticks=0;
            }
            case 1 -> {
                if(!p.getMainHandItem().is(item("ore_spring").getItem()))return;
                hit(mc,site,.5,1,.5);advance();
            }
            case 2 -> {
                if(ticks==105)hit(mc,site,.5,1,.15);
                if(ticks==130)screenshot(mc,"ear.png");
                if(ticks<345)return;
                check(p.getInventory().countItem(Items.CHARCOAL)==0,"ear fuel");
                hit(mc,site,.5,1,.15);advance();
            }
            case 3 -> {screenshot(mc,"string.png");hit(mc,site,.5,1,.5);advance();}
            case 4,5,6 -> {hit(mc,site,.15,1,.15);advance();}
            case 7 -> {hit(mc,site,.85,1,.15);advance();}
            case 8 -> {screenshot(mc,"tension.png");hit(mc,site,.5,1,.5);advance();}
            case 9 -> {screenshot(mc,"seal.png");hit(mc,site,.5,1,.85);advance();}
            case 10 -> {
                var inv=p.getInventory();
                if(inv.countItem(item("arms_spider_bow").getItem())!=1)return;
                for(int n=0;n<9;n++)if(inv.getItem(n).is(item("arms_spider_bow").getItem()))select(mc,n);
                var tag=p.getMainHandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
                check(java.util.Arrays.equals(tag.getIntArray("cofire:stringing").orElseThrow(),new int[]{5,5,30})
                        && inv.countItem(item("split_tongs").getItem())==1 && p.getOffhandItem().isEmpty()
                        && inv.countItem(item("beast_spider_b").getItem())==0,"bow sync");
                p.setYRot(0);p.setXRot(0);
                server(user->{
                    var world=user.level();
                    world.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
                    hookTarget=EntityType.ZOMBIE.create(world,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    hookTarget.setNoAi(true);
                    hookTarget.setNoGravity(true);
                    hookTarget.setPos(user.position().add(0,0,6));
                    world.addFreshEntity(hookTarget);
                    var wall=hookTarget.blockPosition().south();
                    for(int x=-1;x<=1;x++)for(int y=0;y<3;y++)
                        world.setBlockAndUpdate(wall.offset(x,y,0),Blocks.STONE_BRICKS.defaultBlockState());
                });
                advance();
            }
            case 11 -> {
                if(ticks<25)return;
                screenshot(mc,"aim.png");mc.gameMode.useItem(p,MAIN_HAND);advance();
            }
            case 12 -> {
                check(p.getMainHandItem().getDamageValue()==1 && p.getCooldowns().isOnCooldown(p.getMainHandItem()),"bow wear and cooldown");
                server(user->{
                    var effect=hookTarget.getEffect(com.iafenvoy.cofire.registry.CofireControlEffects.PIN);
                    check(hookTarget.getHealth()<hookTarget.getMaxHealth() && effect!=null && effect.getAmplifier()==0,"bow pin");
                    LOGGER.info("BOW_PIN health={} remaining={}",hookTarget.getHealth(),effect.getDuration());
                });
                screenshot(mc,"pin.png");advance();
            }
            case 13 -> {
                if(p.getCooldowns().isOnCooldown(p.getMainHandItem()))return;
                server(user->{
                    check(!hookTarget.hasEffect(com.iafenvoy.cofire.registry.CofireControlEffects.PIN),"pin expired");
                    check(user.getAdvancements().getOrStartProgress(java.util.Objects.requireNonNull(
                            user.level().getServer().getAdvancements().get(id("guide/bow_sealed")))).isDone(),"sealed bow advancement");
                });
                advance();
            }
            case 14 -> complete();
        }
    }

    private static void hookDesk(Minecraft mc){
        if(ticks>520)throw new AssertionError("shore hook stage "+stage);
        var p=mc.player;
        if(ticks<12)return;
        switch(stage){
            case 0 -> {
                if(ticks<35)return;
                site=p.blockPosition().north(2);
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("heti")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    user.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),40);
                    user.level().setBlockAndUpdate(site.below(),Blocks.CAMPFIRE.defaultBlockState());
                    user.level().setBlockAndUpdate(site,BuiltInRegistries.BLOCK.getOptional(id("forge_bench")).orElseThrow().defaultBlockState());
                    user.setItemInHand(MAIN_HAND,item("ringing_iron"));
                    user.setItemInHand(OFF_HAND,item("timber"));
                    user.getInventory().setItem(1,item("split_tongs"));
                    user.getInventory().setItem(2,item("lining_hide"));
                    user.getInventory().setItem(3,Items.STRING.getDefaultInstance());
                    user.getInventory().setItem(4,Items.CHARCOAL.getDefaultInstance());
                    user.inventoryMenu.broadcastChanges();
                });
                advance();
            }
            case 1 -> {
                if(!p.getMainHandItem().is(item("ringing_iron").getItem()))return;
                hit(mc,site,.15,1,.15);advance();
            }
            case 2 -> {
                if(ticks==80)hit(mc,site,.85,1,.5);
                if(ticks==105)screenshot(mc,"heat.png");
                if(ticks<245)return;
                check(p.getInventory().countItem(Items.CHARCOAL)==0,"charge");
                hit(mc,site,.85,1,.5);advance();
            }
            case 3 -> {if(ticks>=36){hit(mc,site,.5,1,.15);advance();}}
            case 4 -> {if(ticks>=36){screenshot(mc,"press.png");hit(mc,site,.5,1,.5);advance();}}
            case 5 -> {if(ticks>=80){hit(mc,site,.85,1,.5);advance();}}
            case 6 -> {
                if(ticks==180)hit(mc,site,.15,1,.5);
                if(ticks==205)screenshot(mc,"cool.png");
                if(ticks<405)return;
                hit(mc,site,.15,1,.5);advance();
            }
            case 7 -> {screenshot(mc,"edge.png");hit(mc,site,.15,1,.15);advance();}
            case 8 -> {hit(mc,site,.85,1,.5);advance();}
            case 9 -> {
                var inv=p.getInventory();
                if(inv.countItem(item("arms_bank_hook").getItem())!=1)return;
                var blade=java.util.stream.IntStream.range(0,inv.getContainerSize()).mapToObj(inv::getItem)
                        .filter(it->it.is(item("arms_bank_hook").getItem())).findFirst().orElseThrow();
                var tag=blade.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
                check(tag.getIntOr("cofire:corrections",-1)==0 && java.util.Arrays.equals(tag.getIntArray("cofire:profile").orElseThrow(),new int[]{5,4,3,0,40})
                        && inv.countItem(item("split_tongs").getItem())==1 && p.getOffhandItem().isEmpty()
                        && inv.countItem(Items.STRING)==0 && inv.countItem(item("lining_hide").getItem())==0,"hook sync");
                LOGGER.info("SHORE_HOOK {}",tag);
                screenshot(mc,"blade.png");
                for(int n=0;n<9;n++)if(inv.getItem(n)==blade)select(mc,n);
                p.setYRot(0);
                p.setXRot(0);
                server(user->{
                    var world=user.level();
                    world.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
                    hookTarget=EntityType.ZOMBIE.create(world,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    hookTarget.setNoAi(true);
                    hookTarget.setNoGravity(true);
                    hookTarget.setPos(user.position().add(0,0,1.9));
                    hookTarget.setItemInHand(OFF_HAND,Items.SHIELD.getDefaultInstance());
                    hookTarget.setYRot(180);
                    hookTarget.setYHeadRot(180);
                    world.addFreshEntity(hookTarget);
                    hookTarget.startUsingItem(OFF_HAND);
                });
                advance();
            }
            case 10 -> {
                check(p.getMainHandItem().is(item("arms_bank_hook").getItem()),"blade selected");
                server(user->{
                    check(hookTarget.isAlive() && hookTarget.isBlocking(),"shield raised");
                    balance=qi(user);
                });
                advance();
            }
            case 11 -> {mc.gameMode.useItem(p,MAIN_HAND);advance();}
            case 12 -> {
                server(user->{
                    LOGGER.info("HOOK_GUARD distance={} health={} qi={} -> {}",user.distanceTo(hookTarget),hookTarget.getHealth(),balance,qi(user));
                    check(user.distanceTo(hookTarget)>1.8 && user.getMainHandItem().getDamageValue()==0
                            && !user.getCooldowns().isOnCooldown(user.getMainHandItem()),"shield stopped slash");
                    hookTarget.stopUsingItem();
                    hookTarget.setItemInHand(OFF_HAND,ItemStack.EMPTY);
                    hookTarget.setDeltaMovement(Vec3.ZERO);
                    hookTarget.setPos(user.position().add(0,0,1.9));
                    balance=qi(user);
                });
                advance();
            }
            case 13 -> {mc.gameMode.useItem(p,MAIN_HAND);advance();}
            case 14 -> {
                if(!p.getCooldowns().isOnCooldown(p.getMainHandItem()) || p.getMainHandItem().getDamageValue()!=1)return;
                server(user->{
                    LOGGER.info("HOOK_PULL distance={} health={} qi={} -> {}",user.distanceTo(hookTarget),hookTarget.getHealth(),balance,qi(user));
                    check(hookTarget.getHealth()<hookTarget.getMaxHealth() && user.distanceTo(hookTarget)<1.2,"unshielded hook");
                });
                screenshot(mc,"pull.png");advance();
            }
            case 15 -> {if(!p.getCooldowns().isOnCooldown(p.getMainHandItem()))complete();}
        }
    }

    private static void tongsDesk(Minecraft mc){
        if(ticks>200)throw new AssertionError("tongs desk "+stage);
        var p=mc.player;
        boolean make=SCENARIO.equals("jawdesk");
        if(ticks<8)return;
        switch(stage){
            case 0 -> {
                if(ticks<35)return;
                site=p.blockPosition().north(2).west();
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var world=user.level();
                    var bench=BuiltInRegistries.BLOCK.getOptional(id("forge_bench")).orElseThrow().defaultBlockState();
                    world.setBlockAndUpdate(site,bench);
                    world.setBlockAndUpdate(site.east(2),bench);
                    var piece=item("billet");
                    piece.set(com.iafenvoy.cofire.registry.CofireDataComponents.STATE.get(),new com.iafenvoy.cofire.forge.Forge(620,6,6,0,0,20,0,0,false,false));
                    if(make){
                        world.setBlockAndUpdate(site.below(),Blocks.CAMPFIRE.defaultBlockState());
                        world.setBlockAndUpdate(site.east(),Blocks.WATER_CAULDRON.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL,3));
                        user.setItemInHand(MAIN_HAND,item("nature_ice"));
                        user.setItemInHand(OFF_HAND,item("salt"));
                        user.getInventory().setItem(1,item("ringing_iron"));
                        user.getInventory().setItem(2,item("coil"));
                        user.getInventory().setItem(3,Items.BOWL.getDefaultInstance());
                        user.getInventory().setItem(4,piece);
                    }else{
                    user.setItemInHand(MAIN_HAND,piece);
                    user.setItemInHand(OFF_HAND,ItemStack.EMPTY);
                    user.getInventory().setItem(1,item("split_tongs"));
                    }
                    user.inventoryMenu.broadcastChanges();
                });
                advance();
                if(make)stage=10;
            }
            case 10 -> {
                if(!p.getMainHandItem().is(item("nature_ice").getItem()))return;
                mc.options.keyShift.setDown(true);advance();
            }
            case 11 -> {
                if(!p.isShiftKeyDown())return;
                hit(mc,site.east(),.5,1,.94);advance();
            }
            case 12 -> {
                if(ticks==30)screenshot(mc,"settle.png");
                if(ticks<145)return;
                screenshot(mc,"frost.png");advance();
            }
            case 13 -> {hit(mc,site.east(),.5,1,.94);advance();}
            case 14 -> {
                if(!p.getMainHandItem().is(item("salt_glaze").getItem()))return;
                check(p.getOffhandItem().isEmpty() && p.getInventory().countItem(Items.BOWL)==1
                        && mc.level.getBlockState(site.east()).getValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL)==2,"scraped once");
                mc.options.keyShift.setDown(false);
                p.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,BlockPos.ZERO,net.minecraft.core.Direction.DOWN));
                advance();
            }
            case 15 -> {
                if(!p.getOffhandItem().is(item("salt_glaze").getItem()))return;
                select(mc,1);advance();
            }
            case 16,17,18,19,20,21,22,23 -> {
                if(stage==20)screenshot(mc,"reverse.png");
                hit(mc,site,new double[]{.15,.15,.85,.5,.15,.85,.85,.5}[stage-16],1,.5);advance();
            }
            case 24 -> {
                if(!p.getInventory().getItem(0).is(item("split_tongs").getItem()))return;
                check(p.getOffhandItem().isEmpty() && p.getMainHandItem().isEmpty()
                        && p.getInventory().countItem(item("coil").getItem())==0,"two jaw passes");
                select(mc,0);advance();
            }
            case 25 -> {screenshot(mc,"tool.png");select(mc,4);stage=1;ticks=0;}
            case 1 -> {
                if(!p.getMainHandItem().is(item("billet").getItem()))return;
                center(mc,site);advance();
            }
            case 2 -> {
                if(!p.getMainHandItem().isEmpty())return;
                screenshot(mc,"loaded.png");select(mc,make?0:1);advance();
            }
            case 3 -> {center(mc,site);advance();}
            case 4 -> {
                if(!p.getOffhandItem().is(item("billet").getItem()))return;
                screenshot(mc,"held.png");p.setYRot(0);p.setXRot(0);advance();
            }
            case 5 -> {
                if(ticks<45)return;
                var state=Workshop.inspect(p.getOffhandItem()).forge().orElseThrow();
                check(state.peak()<620 && state.peak()>20 && state.secondsLeft()==100,"carried cooling "+state.peak());
                screenshot(mc,"moved.png");advance();
            }
            case 6 -> {center(mc,site.east(2));advance();}
            case 7 -> {
                if(!p.getOffhandItem().isEmpty())return;
                server(user->{
                    var from=(com.iafenvoy.cofire.forge.ForgeBench.Job)user.level().getBlockEntity(site);
                    var to=(com.iafenvoy.cofire.forge.ForgeBench.Job)user.level().getBlockEntity(site.east(2));
                    check(from.inspect().forge().isEmpty() && to.inspect().forge().orElseThrow().peak()<620,"transferred once");
                });
                advance();
            }
            case 8 -> {screenshot(mc,"set_down.png");complete();}
        }
    }

    private static void fixtureLamp(ServerPlayer user,String flame,int expected){
        var level=user.level();
        var lamp=((net.minecraft.world.item.BlockItem)item("rain_lamp").getItem()).getBlock();
        var phase=(net.minecraft.world.level.block.state.properties.IntegerProperty)lamp.getStateDefinition().getProperty("phase");
        var state=lamp.defaultBlockState().setValue(phase,10);
        level.setBlockAndUpdate(site,state);
        var data=level.getBlockEntity(site).saveWithFullMetadata(level.registryAccess());
        data.putString("seed","cofire:"+flame);
        level.removeBlockEntity(site);
        level.setBlockEntity(java.util.Objects.requireNonNull(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(site,state,data,level.registryAccess())));
        check(com.iafenvoy.cofire.item.PotItem.sourceHeat(level,site,true)==expected,"lamp heat "+expected);
    }

    private static void glaze(Minecraft mc){
        int size=SCENARIO.equals("glazebig")?2:1;
        String furnace=size==2?"great_furnace":"lotus_furnace";
        if(ticks>220)throw new AssertionError("glaze stage "+stage);
        if(stage==0){
            if(ticks<40)return;
            site=mc.player.blockPosition().north(4);
            server(user->{
                var world=user.level();
                world.setBlockAndUpdate(site,Blocks.CAMPFIRE.defaultBlockState());
                user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("heti")));
                user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                user.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),40);
                user.setItemInHand(MAIN_HAND,item(furnace));
            });
            advance();
            return;
        }
        var wall=site.above().south(size-1);
        var stream=wall.south().above();
        switch(stage){
            case 1 -> {
                if(!mc.player.getMainHandItem().is(item(furnace).getItem()))return;
                hit(mc,site,.5,.4375,.5);
                advance();
            }
            case 2 -> {
                if(ticks<15 || !(mc.level.getBlockState(wall).getBlock() instanceof com.iafenvoy.cofire.block.LotusFurnace))return;
                server(user->{
                    var herb=item("ginger").copyWithCount(size);
                    herb.set(MxtDataComponents.HERB_AGE,1);
                    user.setItemInHand(MAIN_HAND,herb);
                });
                advance();
            }
            case 3,5 -> {
                if(!mc.player.getMainHandItem().is(item(stage==3?"ginger":"salt_glaze").getItem()))return;
                hit(mc,wall,.5,.72,.6);
                advance();
            }
            case 4 -> {
                if(ticks<30 || !mc.player.getMainHandItem().isEmpty())return;
                screenshot(mc,"bare.png");
                server(user->user.setItemInHand(MAIN_HAND,item("salt_glaze")));
                advance();
            }
            case 6 -> {
                if(ticks<41)return;
                screenshot(mc,"line.png");
                server(user->fixtureLamp(user,"frost_marrow",240));
                advance();
            }
            case 7 -> {
                if(ticks<35)return;
                screenshot(mc,"cold.png");
                server(user->fixtureLamp(user,"abyss_10",705));
                advance();
            }
            case 8 -> {
                if(ticks<35)return;
                screenshot(mc,"hot.png");
                server(user->{
                    var batch=(com.iafenvoy.cofire.block.LotusFurnace.Batch)user.level().getBlockEntity(site.above());
                    check(batch.glazed() && batch.stage()==1,"glazed loaded furnace");
                    user.level().setBlockAndUpdate(stream,Blocks.WATER.defaultBlockState());
                });
                advance();
            }
            case 9 -> {
                if(ticks<24 || mc.level.getFluidState(stream.below()).isEmpty())return;
                screenshot(mc,"flow.png");
                server(user->{
                    var batch=(com.iafenvoy.cofire.block.LotusFurnace.Batch)user.level().getBlockEntity(site.above());
                    check(!batch.glazed() && batch.stage()==1,"flow cleared only glaze");
                    user.level().setBlockAndUpdate(stream,Blocks.AIR.defaultBlockState());
                });
                advance();
            }
            case 10 -> {
                if(ticks<55 || !mc.level.getFluidState(stream.below()).isEmpty())return;
                screenshot(mc,"washed.png");
                complete();
            }
        }
    }

    private static void stations(Minecraft mc){
        if(ticks>240)throw new AssertionError("stations stage "+stage);
        switch(stage){
            case 0 -> {
                if(ticks<40)return;
                site=mc.player.blockPosition().north(4);
                server(user->{
                    var world=user.level();
                    var srv=world.getServer();
                    srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(),"time set noon");
                    world.setBlockAndUpdate(site,Blocks.CAMPFIRE.defaultBlockState());
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    user.setItemInHand(MAIN_HAND,item("great_furnace"));
                });
                advance();
            }
            case 1 -> {
                if(!mc.player.getMainHandItem().is(item("great_furnace").getItem()) || !mc.level.getBlockState(site).is(Blocks.CAMPFIRE))return;
                mc.player.setYRot(180);
                mc.player.setXRot(3);
                hit(mc,site,.5,.4375,.5);
                mc.player.setYRot(180);
                mc.player.setXRot(3);
                advance();
            }
            case 2 -> {
                if(ticks<35 || !(mc.level.getBlockState(site.above(2)).getBlock() instanceof com.iafenvoy.cofire.block.LotusFurnace))return;
                screenshot(mc,"raised.png");
                advance();
            }
            case 3 -> {
                if(ticks<10)return;
                // Find the visible front edge of the raised lid from below.
                var lid=site.above(2);
                var player=mc.player;
                player.setYRot(180);
                boolean reached=false;
                for(int pitch=-24;pitch<=8;pitch++){
                    player.setXRot(pitch);
                    var ray=(BlockHitResult)player.pick(4.5,1,false);
                    if(ray.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK && ray.getBlockPos().getY()==lid.getY() && mc.level.getBlockState(ray.getBlockPos()).getBlock() instanceof com.iafenvoy.cofire.block.LotusFurnace){
                        mc.gameMode.useItemOn(player,MAIN_HAND,ray);
                        reached=true;
                        break;
                    }
                }
                check(reached,"lid reachable from the ground");
                mc.player.setYRot(180);
                mc.player.setXRot(3);
                advance();
            }
            case 4 -> {
                if(ticks<25 || mc.level.getBlockState(site.above()).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN))return;
                screenshot(mc,"closed.png");
                complete();
            }
        }
    }

    private static net.minecraft.world.entity.Mob animal;
    private static boolean biting(net.minecraft.world.entity.projectile.FishingHook hook){
        try{
            var field=hook.getClass().getDeclaredField("biting");
            field.setAccessible(true);
            return field.getBoolean(hook);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }

    private static net.minecraft.world.entity.Mob bladeEnemy,bladeFriend;
    private static final java.util.List<Float> healthSteps=new java.util.ArrayList<>();
    @SubscribeEvent
    public static void watchBlade(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event){
        if(!SCENARIO.equals("blade") || bladeEnemy==null || event.getLevel()!=bladeEnemy.level())return;
        float health=bladeEnemy.getHealth();
        if(healthSteps.isEmpty() || healthSteps.getLast()!=health){
            healthSteps.add(health);
            LOGGER.info("BLADE_HEALTH tick={} hp={}",event.getLevel().getGameTime(),health);
        }
    }

    private static void blade(Minecraft mc){
        var p=mc.player;
        if(ticks>240)throw new AssertionError("blade "+stage+" "+p.getMainHandItem()+" "+mc.hitResult);
        if(ticks<8)return;
        if(stage==0){
            if(ticks<40)return;
            site=new BlockPos((p.blockPosition().getX()&~15)+8,110,(p.blockPosition().getZ()&~15)+8);
            server(user->{
                user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                var level=user.level();
                var srv=level.getServer();
                srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(),"difficulty normal");
                srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(),"time set 6000");
                for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)
                    level.setBlockAndUpdate(site.offset(x,0,z),Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(site,Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                for(var at:java.util.List.of(site.west(2),site.east(2),site.south(2),site.north(2)))
                    level.setBlockAndUpdate(at.above(),Blocks.WHITE_BANNER.defaultBlockState());
                user.teleportTo(site.getX()+.5,site.getY()+1,site.getZ()+1.5);
                user.getData(MxtAttachments.CULTIVATION).setRealmStage(level.registryAccess()
                        .lookupOrThrow(MxtResourceKeys.REALM_STAGE).get(id("jindan")).orElseThrow());
                int slot=0;
                for(String key:java.util.List.of("arr_base","arr_plate","arr_flag","arr_eye","cell"))
                    user.getInventory().setItem(slot++,new ItemStack(item(key).getItem(),key.equals("arr_flag")?8:2));
                bladeEnemy=EntityType.HUSK.create(level,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                bladeFriend=EntityType.HUSK.create(level,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                for(var mob:java.util.List.of(bladeEnemy,bladeFriend)){
                    mob.setNoAi(true);
                    mob.setPersistenceRequired();
                    mob.setPos(site.offset(mob==bladeEnemy?-1:1,1,-1).getBottomCenter());
                    level.addFreshEntity(mob);
                }
                user.getData(MxtAttachments.FRIEND).add(new net.minecraft.server.players.NameAndId(
                        new com.mojang.authlib.GameProfile(bladeFriend.getUUID(),"Guard")));
            });
            mc.options.keyShift.setDown(true);
        }else if(stage<=16 || stage>=20 && stage<=35){
            int n=(stage<=16?stage-1:stage-20)/2;
            if(!p.isShiftKeyDown() || p.blockPosition().getY()!=111)return;
            if((stage<=16?stage-1:stage-20)%2==0){
                select(mc,new int[]{0,1,2,2,2,2,3,4}[n]);
                if(n==3 && stage<20)screenshot(mc,"flags.png");
                if(n==7 && stage<20)screenshot(mc,"preview.png");
            }else if(n>=2 && n<=5){
                var at=java.util.List.of(site.west(2),site.east(2),site.south(2),site.north(2)).get(n-2);
                hit(mc,at.above(),.5,.7,.5);
            }else center(mc,site);
        }else if(stage==17){
            server(user->{
                var level=user.level();
                check(level.getData(MxtAttachments.FORMATION_WORLD).get(site).isPresent(),"raised");
                level.setBlockAndUpdate(site.west(2).above(),Blocks.AIR.defaultBlockState());
            });
        }else if(stage==18){
            if(p.getInventory().countItem(item("arr_plate").getItem())!=2)return;
            server(user->{
                var level=user.level();
                check(level.getData(MxtAttachments.FORMATION_WORLD).get(site).isEmpty(),"west break");
                check(user.getInventory().countItem(item("arr_eye").getItem())==1,"spent eye");
                level.setBlockAndUpdate(site.west(2).above(),Blocks.WHITE_BANNER.defaultBlockState());
            });
        }else if(stage==19){
            server(user->check(user.level().getData(MxtAttachments.FORMATION_WORLD).get(site).isEmpty(),"no restart"));
        }else if(stage==36){
            if(ticks<18)return;
            p.setYRot(180);p.setXRot(12);
            server(user->check(user.level().getData(MxtAttachments.FORMATION_WORLD).get(site).isPresent()
                    && bladeEnemy.getHealth()==20,"warning"));
        }else if(stage==37){
            if(ticks<25)return;
            screenshot(mc,"storm.png");
        }else if(stage==38){
            if(ticks<95)return;
            server(user->{
                check(user.level().getData(MxtAttachments.FORMATION_WORLD).get(site).isEmpty(),"array ended");
                check(healthSteps.equals(java.util.List.of(20f,17f,14f,11f)) && bladeFriend.getHealth()==20,"blade pulses "+healthSteps+" friend "+bladeFriend.getHealth());
                check(user.getInventory().countItem(item("arr_plate").getItem())==1
                        && user.getInventory().countItem(item("arr_eye").getItem())==0,"no success refund");
            });
            screenshot(mc,"result.png");complete();return;
        }
        advance();
    }

    private static void lens(Minecraft mc){
        var p=mc.player;
        if(ticks>200)throw new AssertionError("lens "+stage+" "+p.getMainHandItem()+" "+p.getOffhandItem()+" "+notice);
        if(ticks<14)return;
        var flake=item("clear_lens").getItem();
        var eye=item("arr_eye").getItem();
        switch(stage){
            case 0 -> {
                if(ticks<40)return;
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    site=user.blockPosition().north(2);
                    var level=user.level();
                    level.setBlockAndUpdate(site.below(),Blocks.POLISHED_ANDESITE.defaultBlockState());
                    level.setBlockAndUpdate(site,Blocks.CAULDRON.defaultBlockState());
                    level.setBlockAndUpdate(site.west(),BuiltInRegistries.BLOCK.getOptional(id("forge_bench")).orElseThrow().defaultBlockState());
                    level.setBlockAndUpdate(site.east(),Blocks.WATER_CAULDRON.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL,3));
                    user.setItemInHand(MAIN_HAND,new ItemStack(item("rough_9").getItem(),3));
                    user.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(item("rough_5").getItem(),2));
                    user.getInventory().setItem(1,item("alloy"));
                });
                mc.options.keyShift.setDown(true);
            }
            case 1,3 -> {
                if(!p.isShiftKeyDown() || !p.getMainHandItem().is(item("rough_9").getItem()))return;
                hit(mc,site,.06,1,.5);
            }
            case 2,4 -> {
                if(stage==2)screenshot(mc,"grind.png");
                hit(mc,site,.94,1,.5);
            }
            case 5 -> {
                if(p.getInventory().countItem(flake)!=2)return;
                check(p.getMainHandItem().getCount()==1 && p.getOffhandItem().isEmpty(),"grind costs");
                screenshot(mc,"polish.png");
                mc.options.keyShift.setDown(false);
                select(mc,p.getInventory().findSlotMatchingItem(item("clear_lens")));
            }
            case 6 -> swapHands(mc);
            case 7 -> {if(!p.getOffhandItem().is(flake))return;select(mc,1);}
            case 8 -> hit(mc,site.west(),.16,1,.5);
            case 9 -> {screenshot(mc,"align.png");hit(mc,site.west(),.84,1,.5);}
            case 10 -> {
                if(!p.getMainHandItem().is(eye))return;
                check(p.getOffhandItem().isEmpty(),"mount costs");
                screenshot(mc,"eye.png");
                mc.options.keyShift.setDown(true);
            }
            case 11 -> {if(!p.isShiftKeyDown())return;hit(mc,site,.06,1,.5);}
            case 12 -> {screenshot(mc,"mark.png");hit(mc,site.east(),.94,1,.5);}
            case 13 -> {
                LOGGER.info("LENS_RESULT {}",notice);
                check(notice.equals(net.minecraft.network.chat.Component.translatable("cofire.lens.different",
                        net.minecraft.network.chat.Component.translatable("cofire.lens.water"),0,3).getString()),"live water reading");
                check(p.getInventory().countItem(eye)==1,"client eye");
                server(user->check(user.getInventory().countItem(eye)==1 && user.getInventory().countItem(flake)==0
                        && user.getInventory().countItem(item("alloy").getItem())==0 && user.getInventory().countItem(item("rough_9").getItem())==1
                        && user.getInventory().countItem(item("rough_5").getItem())==0,"server lens costs"));
                screenshot(mc,"compare.png");complete();return;
            }
        }
        advance();
    }

    private static void swapHands(Minecraft mc){
        mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
                net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                BlockPos.ZERO,net.minecraft.core.Direction.DOWN));
    }

    private static void alloy(Minecraft mc){
        var p=mc.player;
        if(ticks>220)throw new AssertionError("alloy "+stage+" "+p.getMainHandItem()+" "+p.getOffhandItem());
        if(ticks<10)return;
        var solder=item("rough_1").getItem();
        var ingot=item("alloy").getItem();
        switch(stage){
            case 0 -> {
                if(ticks<40)return;
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    site=user.blockPosition().north(2);
                    var level=user.level();
                    level.setBlockAndUpdate(site.below(),Blocks.CAMPFIRE.defaultBlockState());
                    level.setBlockAndUpdate(site,BuiltInRegistries.BLOCK.getOptional(id("forge_bench")).orElseThrow().defaultBlockState());
                    user.setItemInHand(MAIN_HAND,new ItemStack(item("ore_night").getItem(),2));
                    user.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.COPPER_INGOT,2));
                    var sword=Items.IRON_SWORD.getDefaultInstance();
                    sword.setDamageValue(40);
                    user.getInventory().setItem(1,sword);
                    user.getInventory().setItem(2,item("ringing_iron"));
                    user.getInventory().setItem(3,item("rough_2"));
                    user.getInventory().setItem(4,new ItemStack(item("char").getItem(),2));
                });
            }
            case 1 -> {if(!p.getMainHandItem().is(item("ore_night").getItem()))return;center(mc,site);}
            case 2 -> {if(p.getInventory().countItem(solder)!=1)return;center(mc,site);}
            case 3 -> {
                if(p.getInventory().countItem(solder)!=2 || !p.getOffhandItem().isEmpty())return;
                check(p.getInventory().countItem(item("char").getItem())==0,"spent two charcoal");
                screenshot(mc,"solder.png");select(mc,1);
            }
            case 4 -> swapHands(mc);
            case 5 -> {if(!p.getOffhandItem().is(Items.IRON_SWORD))return;select(mc,0);}
            case 6 -> center(mc,site);
            case 7 -> {
                if(p.getOffhandItem().isDamaged() || p.getInventory().countItem(solder)!=1)return;
                screenshot(mc,"repair.png");
                select(mc,p.getInventory().findSlotMatchingItem(item("rough_1")));
            }
            case 8 -> swapHands(mc);
            case 9 -> {if(!p.getOffhandItem().is(solder))return;select(mc,2);}
            case 10 -> center(mc,site);
            case 11 -> {screenshot(mc,"heat.png");hit(mc,site,.16,1,.5);}
            case 12 -> {screenshot(mc,"fold.png");hit(mc,site,.84,1,.5);}
            case 13 -> {
                if(!p.getMainHandItem().is(ingot))return;
                check(p.getInventory().countItem(solder)==0 && p.getInventory().countItem(item("rough_2").getItem())==0,"alloy costs");
                screenshot(mc,"alloy.png");select(mc,p.getInventory().findSlotMatchingItem(Items.IRON_SWORD.getDefaultInstance()));
            }
            case 14 -> swapHands(mc);
            case 15 -> {if(!p.getOffhandItem().is(Items.IRON_SWORD))return;select(mc,2);}
            case 16 -> center(mc,site);
            case 17 -> {
                if(p.getOffhandItem().getOrDefault(CofireDataComponents.TEMPER.get(),0)!=1)return;
                check(p.getMainHandItem().isEmpty() && !p.getOffhandItem().isDamaged(),"client blade");
                server(user->check(user.getInventory().countItem(ingot)==0 && user.getInventory().countItem(solder)==0
                        && user.getOffhandItem().is(Items.IRON_SWORD) && !user.getOffhandItem().isDamaged()
                        && user.getOffhandItem().getOrDefault(CofireDataComponents.TEMPER.get(),0)==1,"server blade"));
                screenshot(mc,"temper.png");complete();return;
            }
        }
        advance();
    }

    private static volatile boolean trialEnded;
    private static void trial(Minecraft mc){
        var p=mc.player;
        var echo=item("nature_thunder").getItem();
        if(ticks>420)throw new AssertionError("trial stage "+stage+" "+mc.hitResult+" "+p.getMainHandItem());
        switch(stage){
            case 0 -> {
                if(ticks<40)return;
                site=new BlockPos((p.blockPosition().getX()&~15)+8,115,(p.blockPosition().getZ()&~15)+8);
                server(user->{
                    var level=user.level();
                    var srv=level.getServer();
                    srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(),"time set 16000");
                    for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)
                        level.setBlockAndUpdate(site.offset(x,-1,z),Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(site,Blocks.NOTE_BLOCK.defaultBlockState());
                    user.teleportTo(site.getX()+.5,site.getY(),site.getZ()+2.5);
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var rank=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("jindan")));
                    var aura=rank.value().aura();
                    var spirit=user.getData(MxtAttachments.CULTIVATION);
                    spirit.setRealmStage(rank);
                    spirit.setCultivationProgress(aura,480);
                    user.getData(SaturnAttachments.RESOURCE_HOLDER).set(aura.value().resource(),100);
                    user.setItemInHand(MAIN_HAND,item("manual"));
                    user.getInventory().setItem(1,Items.ENDER_PEARL.getDefaultInstance());
                    user.getInventory().setItem(2,Items.STICK.getDefaultInstance());
                });
                mc.options.keyShift.setDown(true);
                advance();
            }
            case 1 -> {
                if(ticks<20 || !p.isShiftKeyDown() || !p.getMainHandItem().is(item("manual").getItem()))return;
                mc.gameMode.useItem(p,MAIN_HAND);
                advance();
            }
            case 2 -> {
                if(ticks<10)return;
                server(user->{
                    var aura=user.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                    check(user.getData(MxtAttachments.CULTIVATION).realmStage(aura).is(id("yuanying")),"entered yuanying");
                    check(user.getData(MxtAttachments.TRIBULATION).tribulation().filter(h->h.is(id("ember_thunder"))).isPresent(),"trial started");
                    check(user.getInventory().countItem(Items.ENDER_PEARL)==0,"paid pearl");
                });
                select(mc,2);
                p.setYRot(180);p.setXRot(-25);
                advance();
            }
            case 3 -> {
                if(ticks==32)screenshot(mc,"storm.png");
                if(!trialEnded){
                    if(ticks%5==0)server(user->trialEnded=user.getData(MxtAttachments.TRIBULATION).tribulation().isEmpty());
                    return;
                }
                check(p.getHealth()<p.getMaxHealth(),"lightning damage");
                p.setXRot(23);
                advance();
            }
            case 4,6,8 -> {
                if(ticks<(stage==6?105:8) || !(mc.hitResult instanceof BlockHitResult ray) || !ray.getBlockPos().equals(site))return;
                mc.options.keyUse.setDown(true);
                advance();
            }
            case 5,7,9 -> {
                mc.options.keyUse.setDown(false);
                if(ticks<15)return;
                int count=stage==5?0:1;
                check(p.getInventory().countItem(echo)==count,"client echo "+stage);
                server(user->check(user.getInventory().countItem(echo)==count && user.getMainHandItem().is(Items.STICK),"server echo"));
                screenshot(mc,stage==5?"early.png":stage==7?"echo.png":"repeat.png");
                if(stage==9)complete();else advance();
            }
        }
    }

    private static void fishing(Minecraft mc){
        var p=mc.player;
        var wax=item("beast_bee_a").getItem();
        var bladder=item("beast_carp_b").getItem();
        var honey=net.minecraft.world.level.block.BeehiveBlock.HONEY_LEVEL;
        if(ticks>1100 || ticks>280 && stage!=11 && stage!=16)
            throw new AssertionError("fishing "+stage+" hand="+p.getMainHandItem()+" hook="+p.fishing+" salmon="+p.getInventory().countItem(Items.SALMON)+" bladder="+p.getInventory().countItem(bladder));
        switch(stage){
            case 0 -> {
                if(ticks<40)return;
                site=new BlockPos((p.blockPosition().getX()&~15)+8,115,(p.blockPosition().getZ()&~15)+12);
                server(user->{
                    var level=user.level();
                    var srv=level.getServer();
                    var source=srv.createCommandSourceStack().withPosition(site.getCenter());
                    srv.getCommands().performPrefixedCommand(source,"fillbiome ~-10 ~-6 ~-14 ~10 ~6 ~6 minecraft:river");
                    srv.getCommands().performPrefixedCommand(source,"time set 6000");
                    srv.getWorldData().overworldData().setGameTime(1000);
                    for(int x=-8;x<=7;x++)for(int z=-12;z<=3;z++)for(int y=-4;y<0;y++){
                        var block=y==-4 || x==-8 || x==7 || z==-12 || z>=2?Blocks.STONE:Blocks.WATER;
                        level.setBlock(site.offset(x,y,z),block.defaultBlockState(),2);
                    }
                    level.setBlockAndUpdate(site,Blocks.BEE_NEST.defaultBlockState().setValue(honey,5));
                    user.teleportTo(site.getX()+.5,site.getY(),site.getZ()+2.5);
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    user.setItemInHand(MAIN_HAND,Items.SHEARS.getDefaultInstance());
                });
                mc.options.keyShift.setDown(true);
                advance();
            }
            case 1 -> {
                if(!p.isShiftKeyDown() || !p.getMainHandItem().is(Items.SHEARS) || !p.blockPosition().equals(site.south(2)))return;
                p.setYRot(180);
                p.setXRot(23);
                advance();
            }
            case 2,5 -> {
                if(ticks<12 || !(mc.hitResult instanceof BlockHitResult ray) || !ray.getBlockPos().equals(site)
                        || mc.level.getBlockState(site).getValue(honey)!=5)return;
                mc.options.keyUse.setDown(true);
                advance();
            }
            case 3,6,10,12,15,17 -> {
                mc.options.keyUse.setDown(false);
                advance();
            }
            case 4,7 -> {
                if(ticks<15 || p.getInventory().countItem(wax)!=1)return;
                boolean repeat=stage==7;
                check(p.getMainHandItem().getDamageValue()==1 && mc.level.getBlockState(site).getValue(honey)==(repeat?5:0),"client honey");
                screenshot(mc,repeat?"rest.png":"wax.png");
                server(user->{
                    var level=user.level();
                    check(user.getInventory().countItem(wax)==1 && user.getMainHandItem().getDamageValue()==1
                            && level.getBlockState(site).getValue(honey)==(repeat?5:0),"server honey");
                    if(!repeat)level.setBlockAndUpdate(site,Blocks.BEE_NEST.defaultBlockState().setValue(honey,5));
                    else{
                        level.setBlockAndUpdate(site,Blocks.AIR.defaultBlockState());
                        user.setItemInHand(MAIN_HAND,Items.FISHING_ROD.getDefaultInstance());
                        user.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,Items.BOWL.getDefaultInstance());
                    }
                });
                if(repeat)mc.options.keyShift.setDown(false);
                advance();
            }
            case 8 -> {
                if(!p.getOffhandItem().is(Items.BOWL) || !p.getMainHandItem().is(Items.FISHING_ROD) || p.isShiftKeyDown())return;
                p.setXRot(45);
                p.setYRot(180);
                advance();
            }
            case 9,14 -> {
                if(ticks<15 || p.fishing!=null)return;
                mc.options.keyUse.setDown(true);
                advance();
            }
            case 11,16 -> {
                if(p.fishing==null || !biting(p.fishing))return;
                LOGGER.info("FISHING_BITE stage={} hook={}",stage,p.fishing.blockPosition());
                check(net.minecraft.world.level.ChunkPos.containing(site).equals(net.minecraft.world.level.ChunkPos.containing(p.fishing.blockPosition())),"same pool");
                mc.options.keyUse.setDown(true);
                advance();
            }
            case 13,18 -> {
                int count=stage==13?0:1;
                if(ticks<35 || p.fishing!=null || p.getInventory().countItem(bladder)!=1 || p.getInventory().countItem(Items.SALMON)!=count)return;
                check(p.getOffhandItem().is(Items.BOWL) && p.getMainHandItem().getDamageValue()==count+1,"client rod");
                server(user->check(user.fishing==null && user.getInventory().countItem(bladder)==1
                        && user.getInventory().countItem(Items.SALMON)==count && user.getOffhandItem().is(Items.BOWL)
                        && user.getMainHandItem().getDamageValue()==count+1,"server catch"));
                screenshot(mc,count==0?"bladder.png":"salmon.png");
                if(count==1)complete();else advance();
            }
        }
    }

    private static void fauna(Minecraft mc){
        var p=mc.player;
        if(ticks>240)throw new AssertionError("fauna stage "+stage+" hand="+p.getMainHandItem()+" hit="+mc.hitResult+" shift="+p.isShiftKeyDown());
        var bristles=item("beast_boar_a").getItem();
        var blood=item("beast_deer_b").getItem();
        switch(stage){
            case 0 -> {
                if(ticks<40)return;
                site=p.blockPosition().north(2).atY(115);
                server(user->{
                    var level=user.level();
                    var srv=level.getServer();
                    var source=srv.createCommandSourceStack().withPosition(site.getCenter());
                    srv.getCommands().performPrefixedCommand(source,"fillbiome ~-6 ~-6 ~-6 ~6 ~6 ~6 minecraft:forest");
                    srv.getCommands().performPrefixedCommand(source,"time set 6000");
                    srv.getWorldData().overworldData().setGameTime(1000);
                    for(var at:BlockPos.betweenClosed(site.offset(-5,-1,-5),site.offset(5,-1,5)))
                        level.setBlockAndUpdate(at,Blocks.GRASS_BLOCK.defaultBlockState());
                    user.teleportTo(site.getX()+.5,site.getY(),site.getZ()+2.5);
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    user.setItemInHand(MAIN_HAND,Items.BRUSH.getDefaultInstance());
                    animal=EntityType.PIG.create(level,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    animal.setNoAi(true);
                    animal.setPos(site.getBottomCenter());
                    check(level.addFreshEntity(animal),"pig spawn");
                });
                mc.options.keyShift.setDown(true);
                advance();
            }
            case 1 -> {
                if(!p.isShiftKeyDown() || !p.getMainHandItem().is(Items.BRUSH) || p.blockPosition().getY()!=115)return;
                check(mc.level.registryAccess().lookupOrThrow(com.iafenvoy.cofire.registry.CofireResourceKeys.FAUNA).stream().count()==30,"fauna registry sync");
                var delta=site.getCenter().subtract(p.getEyePosition());
                p.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
                p.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
                advance();
            }
            case 2,5,8,11 -> {
                if(ticks<12 || !(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit)
                        || hit.getEntity().getType()!=(stage<8?EntityType.PIG:EntityType.MOOSHROOM))return;
                if(stage>=8 && !p.getMainHandItem().is(item("poultice_0").getItem()))return;
                mc.options.keyUse.setDown(true);
                advance();
            }
            case 3,6,9,12 -> {
                mc.options.keyUse.setDown(false);
                advance();
            }
            case 4,7 -> {
                if(ticks<14 || p.getInventory().countItem(bristles)!=1)return;
                check(p.getMainHandItem().getDamageValue()==1,"client brush");
                boolean repeat=stage==7;
                screenshot(mc,repeat?"spent.png":"brush.png");
                server(user->{
                    check(user.getInventory().countItem(bristles)==1 && user.getMainHandItem().getDamageValue()==1,"server brush");
                    if(!repeat)return;
                    animal.discard();
                    animal=EntityType.MOOSHROOM.create(user.level(),net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    animal.setNoAi(true);
                    animal.setPos(site.getBottomCenter());
                    animal.setHealth(2);
                    check(user.level().addFreshEntity(animal),"mooshroom spawn");
                    var salve=item("poultice_0");
                    salve.setCount(2);
                    user.setItemInHand(MAIN_HAND,salve);
                });
                advance();
            }
            case 10,13 -> {
                if(ticks<14 || p.getInventory().countItem(blood)!=1 || !(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit)
                        || !(hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity cow) || cow.getHealth()!=6)return;
                check(p.getMainHandItem().getCount()==1 && p.getInventory().countItem(bristles)==1,"client rescue");
                boolean repeat=stage==13;
                screenshot(mc,repeat?"locked.png":"rescue.png");
                server(user->{
                    check(user.getInventory().countItem(blood)==1 && user.getMainHandItem().getCount()==1 && animal.getHealth()==6,"server rescue");
                    if(!repeat)user.level().getServer().getWorldData().overworldData().setGameTime(73000);
                });
                if(repeat){
                    mc.options.keyShift.setDown(false);
                    complete();
                }else advance();
            }
        }
    }

    private static void divert(Minecraft mc){
        var p=mc.player;
        if(ticks>240)throw new AssertionError("divert stage "+stage+" "+p.getMainHandItem()+" "+mc.hitResult);
        switch(stage){
            case 0 -> {
                if(ticks<40)return;
                site=p.blockPosition().north(2).below();
                server(user->{
                    var level=user.level();
                    var srv=level.getServer();
                    var source=srv.createCommandSourceStack().withPosition(site.getCenter());
                    srv.getCommands().performPrefixedCommand(source,"fillbiome ~-6 ~-2 ~-6 ~6 ~6 ~6 minecraft:river");
                    srv.getCommands().performPrefixedCommand(source,"time set 6000");
                    srv.getWorldData().overworldData().setGameTime(1000);
                    check(level.getBiome(site).is(net.minecraft.world.level.biome.Biomes.RIVER),"river fixture");
                    for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                        var at=site.offset(x,0,z);
                        level.setBlockAndUpdate(at.below(),Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(at,Blocks.GRAVEL.defaultBlockState());
                    }
                    level.setBlockAndUpdate(site,Blocks.BROWN_TERRACOTTA.defaultBlockState());
                    for(int x=-2;x<=2;x++)for(int z=-2;z<=1;z++)
                        if(Math.abs(x)==2 || z==-2 || (z==1 && x!=0))
                            level.setBlockAndUpdate(site.offset(x,1,z),Blocks.STONE_SLAB.defaultBlockState());
                    level.setBlockAndUpdate(site.south(),Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(site.west(),Blocks.WATER.defaultBlockState());
                    level.setBlockAndUpdate(site.above(),Blocks.WATER.defaultBlockState());
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    user.setItemInHand(MAIN_HAND,Items.BUCKET.getDefaultInstance());
                });
                mc.options.keyShift.setDown(true);
                advance();
            }
            case 1 -> {
                if(!p.isShiftKeyDown() || !p.getMainHandItem().is(Items.BUCKET)
                        || !mc.level.getBlockState(site.above()).is(Blocks.WATER))return;
                var delta=site.getCenter().add(0,.45,0).subtract(p.getEyePosition());
                p.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
                p.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
                advance();
            }
            case 2,5,8,11 -> {
                if(ticks==30 && stage==2){
                    screenshot(mc,"aim.png");
                    LOGGER.info("DIVERT_AIM site={} eye={} ray={}",site,p.getEyePosition(),mc.hitResult.getLocation());
                }
                if(ticks<(stage==8?115:10) || !(mc.hitResult instanceof BlockHitResult ray) || !ray.getBlockPos().equals(site))return;
                mc.options.keyUse.setDown(true);
                advance();
            }
            case 3,6,9,12 -> {
                mc.options.keyUse.setDown(false);
                advance();
            }
            case 4 -> {
                if(ticks<10)return;
                check(p.getMainHandItem().is(Items.BUCKET) && mc.level.getBlockState(site.above()).is(Blocks.WATER),"client retained water");
                screenshot(mc,"line.png");
                server(user->{
                    var level=user.level();
                    var line=level.getChunkAt(site).getData(com.iafenvoy.cofire.registry.CofireAttachments.WATER_LINE.get()).orElseThrow();
                    check(line.origin().equals(site) && user.getMainHandItem().is(Items.BUCKET)
                            && level.getBlockState(site.above()).is(Blocks.WATER),"server recorded line without scooping");
                    level.getServer().getWorldData().overworldData().setGameTime(line.tick()+12000);
                    for(int x=-2;x<=2;x++)for(int z=-2;z<=1;z++)
                        level.setBlock(site.offset(x,1,z),Blocks.AIR.defaultBlockState(),2);
                    level.setBlockAndUpdate(site.south(),Blocks.GRAVEL.defaultBlockState());
                    level.setBlockAndUpdate(site.west(),Blocks.GRAVEL.defaultBlockState());
                });
                advance();
            }
            case 7 -> {
                if(ticks<10)return;
                screenshot(mc,"confirmed.png");
                server(user->{
                    var level=user.level();
                    var event=level.getChunkAt(site).getData(com.iafenvoy.cofire.registry.CofireAttachments.DIVERTED.get()).orElseThrow();
                    check(event.origin().equals(site),"server confirmed diversion");
                    level.setBlockAndUpdate(site,Blocks.CALCITE.defaultBlockState());
                    user.setItemInHand(MAIN_HAND,Items.BRUSH.getDefaultInstance());
                });
                advance();
            }
            case 10 -> {
                if(ticks<10 || p.getInventory().countItem(item("nature_vein").getItem())!=1)return;
                check(p.getMainHandItem().getDamageValue()==1,"brush wear synced");
                screenshot(mc,"salt.png");
                advance();
            }
            case 13 -> {
                if(ticks<10)return;
                check(p.getInventory().countItem(item("nature_vein").getItem())==1 && p.getMainHandItem().getDamageValue()==1,"client no duplicate");
                server(user->check(user.getInventory().countItem(item("nature_vein").getItem())==1
                        && user.getMainHandItem().getDamageValue()==1,"server no duplicate"));
                screenshot(mc,"spent.png");
                mc.options.keyShift.setDown(false);
                complete();
            }
        }
    }

    private static void brine(Minecraft mc){
        if(ticks>200)throw new AssertionError("brine stage "+stage+" "+mc.player.getMainHandItem());
        switch(stage){
            case 0 -> {
                if(ticks<35)return;
                site=mc.player.blockPosition().north(2).below();
                server(user->{
                    var world=user.level();
                    var srv=world.getServer();
                    var source=srv.createCommandSourceStack().withPosition(site.getCenter());
                    srv.getCommands().performPrefixedCommand(source,"fillbiome ~-2 ~-2 ~-2 ~2 ~2 ~2 minecraft:beach");
                    srv.getCommands().performPrefixedCommand(source,"time set 12000");
                    world.setBlockAndUpdate(site.below(),Blocks.STONE.defaultBlockState());
                    world.setBlockAndUpdate(site,Blocks.SAND.defaultBlockState());
                    world.setBlockAndUpdate(site.east(),Blocks.WATER.defaultBlockState());
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    user.setItemInHand(MAIN_HAND,Items.GLASS_BOTTLE.getDefaultInstance());
                    check(world.getBiome(site).is(net.minecraft.world.level.biome.Biomes.BEACH),"beach fixture");
                });
                advance();
            }
            case 1 -> {
                if(!mc.player.getMainHandItem().is(Items.GLASS_BOTTLE) || !mc.level.getBlockState(site).is(Blocks.SAND)
                        || !mc.level.getBiome(site).is(net.minecraft.world.level.biome.Biomes.BEACH))return;
                mc.player.setYRot(180);
                mc.player.setXRot(50);
                advance();
            }
            case 2 -> {
                if(ticks<10)return;
                screenshot(mc,"shore.png");
                center(mc,site);
                advance();
            }
            case 3 -> {
                if(!mc.player.getMainHandItem().is(item("nature_brine").getItem()))return;
                server(user->check(user.getMainHandItem().is(item("nature_brine").getItem())
                        && user.getMainHandItem().getCount()==1 && user.level().getBlockState(site).is(Blocks.SAND),"one brine without breaking sand"));
                advance();
            }
            case 4 -> {
                if(ticks<8)return;
                screenshot(mc,"filled.png");
                complete();
            }
        }
    }

    private static void winterDose(ServerPlayer user,String key){
        var pill=com.iafenvoy.mxt.registry.MxtItems.PILL.get().getDefaultInstance();
        var dose=user.registryAccess().lookupOrThrow(MxtResourceKeys.PILL).getOrThrow(ResourceKey.create(MxtResourceKeys.PILL,id(key)));
        pill.set(MxtDataComponents.PILL,com.iafenvoy.mxt.data.item.PillComponent.ofPill(dose));
        user.setItemInHand(MAIN_HAND,pill);
    }

    private static void winter(Minecraft mc){
        var player=mc.player;
        int frost=player.getTicksFrozen();
        if(ticks>800)throw new AssertionError("winter stage "+stage+" frozen "+frost);
        switch(stage){
            case 0 -> {
                if(ticks<30)return;
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var pos=user.blockPosition();
                    user.level().setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
                    user.level().setBlockAndUpdate(pos,Blocks.POWDER_SNOW.defaultBlockState());
                    var rank=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("lianqi")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
                    winterDose(user,"stomach");
                });
                advance();
            }
            case 1,3 -> {
                if(frost<75 || !player.getMainHandItem().has(MxtDataComponents.PILL))return;
                if(stage==1)screenshot(mc,"chill.png");
                player.setXRot(-35);
                mc.options.keyUse.setDown(true);
                mc.gameMode.useItem(player,MAIN_HAND);
                advance();
            }
            case 2,4 -> {
                if(!player.getMainHandItem().isEmpty() || frost>8)return;
                mc.options.keyUse.setDown(false);
                if(stage==2){
                    screenshot(mc,"thaw.png");
                    server(user->{
                        check(user.getTicksFrozen()<15,"thawed in powder snow");
                        winterDose(user,"travel");
                    });
                }
                advance();
            }
            case 5 -> {
                if(frost>3 && ticks<575)throw new AssertionError("ward failed at "+ticks);
                if(ticks==300){
                    screenshot(mc,"ward.png");
                    server(user->check(user.isInPowderSnow && user.getTicksFrozen()<3,"protected in powder snow"));
                }
                if(ticks<575 || frost<80)return;
                server(user->check(user.getTicksFrozen()>=75 && user.isInPowderSnow,"freeze resumed after ward"));
                screenshot(mc,"expired.png");
                advance();
            }
            case 6 -> complete();
        }
    }

    private static void course(Minecraft mc){
        if(ticks>350)throw new AssertionError("course timeout "+stage);
        switch(stage){
            case 0 -> {
                if(ticks<35)return;
                inspectKey=java.util.Arrays.stream(mc.options.keyMappings).filter(k->k.getName().equals("key.cofire.introspect")).findFirst().orElseThrow();
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    user.level().setBlockAndUpdate(user.blockPosition().below(),Blocks.STONE.defaultBlockState());
                    var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("zhuji")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    user.getFoodData().setFoodLevel(12);
                    user.setHealth(12);
                    var pill=com.iafenvoy.mxt.registry.MxtItems.PILL.get().getDefaultInstance();
                    var dose=user.registryAccess().lookupOrThrow(MxtResourceKeys.PILL).getOrThrow(ResourceKey.create(MxtResourceKeys.PILL,id("formula_2_rest")));
                    pill.set(MxtDataComponents.PILL,com.iafenvoy.mxt.data.item.PillComponent.ofPill(dose));
                    user.setItemInHand(MAIN_HAND,pill);
                });
                advance();
            }
            case 1 -> {
                if(!mc.player.getMainHandItem().has(MxtDataComponents.PILL) || !mc.player.onGround())return;
                mc.player.setXRot(-60);
                mc.options.keyUse.setDown(true);
                mc.gameMode.useItem(mc.player,MAIN_HAND);
                advance();
            }
            case 2 -> {
                if(!mc.player.getMainHandItem().isEmpty())return;
                mc.options.keyUse.setDown(false);
                server(user->check(com.iafenvoy.cofire.alchemy.AlchemyMedicines.remainingPulses(user)==3,"course started"));
                inspectKey.setDown(true);
                advance();
            }
            case 3 -> {
                if(ticks<4)return;
                inspectKey.setDown(false);
                if(reports==0)return;
                advance();
            }
            case 4 -> {
                if(ticks<6)return;
                check(reports==1,"English course report");
                screenshot(mc,"report.png");
                advance();
            }
            case 5 -> {
                if(mc.player.getHealth()!=15)return;
                server(user->check(!com.iafenvoy.cofire.alchemy.AlchemyMedicines.treating(user),"course finished"));
                advance();
            }
            case 6 -> {
                if(ticks<6)return;
                screenshot(mc,"done.png");
                complete();
            }
        }
    }
    private static boolean whisperDenied;
    @SubscribeEvent
    public static void message(net.neoforged.neoforge.client.event.ClientChatReceivedEvent e){
        if(UPDATE){
            var line=e.getMessage().getString();
            if(line.contains("1 water level") || line.startsWith("Balance test passed"))notice=line;
        }
        if(SCENARIO.equals("lens") || SCENARIO.equals("patch"))notice=e.getMessage().getString();
        if(SCENARIO.equals("index"))notice+=e.getMessage().getString()+" ";
        if(SCENARIO.startsWith("flame")){
            if(BREWING && stage>=24)notice+=e.getMessage().getString()+" ";
            else notice=e.getMessage().getString();
        }
        if(BREWING && notice.contains(" [") && notice.contains("–") && notice.contains("]")){
            String prefix=notice.substring(0,notice.indexOf(" ["));
            temperature=Integer.parseInt(prefix.substring(prefix.lastIndexOf(' ')+1));
            if(notice.contains("In range in"))forecastShown=true;
            if(notice.contains("Burns in") || notice.contains("Burns next tick"))warningShown=true;
            simmerShown |= notice.contains("异火+2") || notice.contains("Flame +2");
            LOGGER.info("BREW_WINDOW {}",notice);
        }
        if((BUOY || PLUMB || SCENARIO.equals("pole")) && (e.getMessage().getString().startsWith("衡舟") || e.getMessage().getString().startsWith("探滩篙") || e.getMessage().getString().startsWith("直井坠")))
            notice=e.getMessage().getString();
        if(e.getMessage().getString().contains("辟谷占用"))reading=e.getMessage().getString();
        if(SCENARIO.startsWith("watch") && e.getMessage().getString().startsWith("值守 · "))notice=e.getMessage().getString();
        if(e.getMessage().getString().equals("传音 · 未送达") || e.getMessage().getString().equals("Whisper · Not delivered"))whisperDenied=true;
        if(VEIL && e.getMessage().getString().contains("晨铃护蜂"))reports++;
        if(SCENARIO.equals("course")){
            String report=e.getMessage().getString();
            if(report.startsWith("Introspection · Qi") && report.contains("Pill toxicity 5.0") && report.contains("Pulses left: 3"))reports++;
        }
        if(!SCENARIO.equals("inner"))return;
        String text=e.getMessage().getString();
        if(text.contains("/ 56.0") && ((text.contains("内视 · 灵力") && text.contains("丹毒")) || (text.contains("Introspection · Qi") && text.contains("Pill toxicity"))))reports++;
    }
    private static String notice="",reading="";
    private static final boolean BUOY=SCENARIO.equals("buoy");
    private static final boolean PLUMB=SCENARIO.equals("plumb");
    private static volatile AbstractBoat testBoat;
    static void verifyFire(ServerPlayer p, int expected) {
        LOGGER.info("FLAME_PLAYER {}",p.getUUID());
        check(com.iafenvoy.cofire.world.FlameGift.known(p).equals(java.util.List.of(id("brook_3")))
                && p.getOffhandItem().isEmpty() && p.getMainHandItem().is(Items.EMERALD)
                && com.iafenvoy.cofire.world.FlameGift.atLamp(p,site,
                    com.iafenvoy.cofire.world.FlameGift.Kind.TEMPER)==expected,"temper "+expected);
    }

    static void resumeFire(Minecraft mc){
        switch(stage){
            case 0 -> {
                if(ticks<30 || !mc.player.getMainHandItem().is(Items.EMERALD))return;
                site=mc.player.blockPosition().north(2);
                server(p->verifyFire(p,2));
            }
            case 1 -> hit(mc,site,.5,.3,.5);
            case 2 -> {
                if(!notice.contains("收焰"))return;
                server(p->verifyFire(p,0));
                screenshot(mc,"rest.png");
            }
            case 3 -> hit(mc,site,.5,.3,.5);
            case 4 -> {
                if(!notice.contains("已应召") && !notice.contains("· Called ·"))return;
                server(p->verifyFire(p,2));
                screenshot(mc,"recalled.png");
            }
            case 5,8 -> {
                int west=stage==5?682:683;
                server(p->{
                    var billet=item("billet");
                    billet.set(CofireDataComponents.STATE.get(),new Forge(670,6,6,new Forge.Strain(0,0,0,false),
                            0,12,0,0,false,false,west,665,0,0,0,0));
                    p.setItemInHand(MAIN_HAND,billet);
                });
            }
            case 6,9 -> {
                var state=mc.player.getMainHandItem().get(CofireDataComponents.STATE.get());
                if(state==null || state.peak()!=(stage==6?682:683))return;
                hit(mc,site,.5,.3,.5);
            }
            case 7,10 -> {
                var state=mc.player.getMainHandItem().get(CofireDataComponents.STATE.get());
                if(state==null || state.heat()==670)return;
                boolean within=stage==7;
                check(state.peak()==(within?780:783) && state.heat()==(within?768:770),"peak "+state.peak());
                server(p->check(state.equals(p.getMainHandItem().get(CofireDataComponents.STATE.get())),"billet sync"));
                screenshot(mc,within?"limit.png":"over.png");
            }
            case 11 -> complete();
        }
        advance();
    }

    private static final boolean SHORE=SCENARIO.equals("flameshore"), POND=SCENARIO.equals("flamepond");
    private static final boolean BREWING=SCENARIO.equals("flamebrew") || SHORE || POND;
    private static final String PILL_ID=SHORE?"brook_qi":POND?"formula_2_rest":"air_reed";
    private static final String ROUTE_ID=PILL_ID+(SHORE?"_shore":POND?"_pond":"");
    private static int temperature;
    private static boolean simmerShown,forecastShown,warningShown;
    static void brew(Minecraft mc){
        var user=mc.player;
        var main=SHORE?Items.DRIED_KELP:POND?Items.LILY_PAD:Items.SUGAR_CANE;
        var pot=user.getMainHandItem();
        int step=pot.getOrDefault(CofireDataComponents.BREW.get(),0);
        if(step==5 || ticks>140)throw new AssertionError("brew "+stage+" "+step+" "+temperature+" "+notice);
        switch(stage){
            case 15 -> {
                server(p->{
                    check(com.iafenvoy.cofire.world.FlameGift.atLamp(p,site,
                            com.iafenvoy.cofire.world.FlameGift.Kind.SIMMER)==2,"simmer unlocked");
                    p.getInventory().setItem(6,item("double_pot"));
                    p.getInventory().setItem(7,SHORE?item("echo_reed"):POND?item("tidal_sprout"):Items.DRIED_KELP.getDefaultInstance());
                    p.getInventory().setItem(8,SHORE?item("clear_dew"):POND?item("binding_gum"):Items.SLIME_BALL.getDefaultInstance());
                    p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,main.getDefaultInstance());
                });
                select(mc,6);
                mc.options.keyShift.setDown(true);
            }
            case 16 -> {
                if(!user.isShiftKeyDown() || !pot.is(item("double_pot").getItem()) || !user.getOffhandItem().is(main))return;
                hit(mc,site,.5,.3,.5);
            }
            case 17,18,19,20 -> {
                int expected=switch(stage){case 17->1;case 18->2;case 19->6;default->3;};
                int threshold=switch(stage){case 17->POND?100:SHORE?90:80;case 18->POND?195:180;case 19->300;default->POND?385:400;};
                if(step!=expected || temperature<threshold)return;
                check(user.getOffhandItem().isEmpty() && id(ROUTE_ID).equals(pot.get(CofireDataComponents.FORMULA.get())),
                        ROUTE_ID+" step "+step+" at "+temperature);
                if(stage==20){
                    if(mc.getLanguageManager().getSelected().equals("en_us"))
                        check(forecastShown && warningShown,"English countdown and scorch warning");
                    check(simmerShown && user.getInventory().getItem(7).isEmpty() && user.getInventory().getItem(8).isEmpty(),"simmer and ingredients");
                    screenshot(mc,"heat.png");
                }
                hit(mc,site,.5,.3,.5);
            }
            case 21 -> {
                if(step!=4)return;
                mc.options.keyShift.setDown(false);
                center(mc,site.west());
            }
            case 22 -> {
                if(step!=0 || !user.getOffhandItem().has(MxtDataComponents.PILL))return;
                var out=user.getOffhandItem();
                check(out.get(MxtDataComponents.PILL).pill().orElseThrow().is(id(PILL_ID)),PILL_ID);
                server(p->check(ItemStack.matches(out,p.getOffhandItem()) &&
                        com.iafenvoy.cofire.crafting.CraftJournal.of(p).trials(id(ROUTE_ID)).successes()==1 &&
                        (PILL_ID.equals(ROUTE_ID) || com.iafenvoy.cofire.crafting.CraftJournal.of(p).trials(id(PILL_ID)).successes()==0),"server pill and journal"));
            }
            case 23 -> {
                if(ticks<3)return;
                screenshot(mc,"pill.png");
                if(!SHORE && !POND)complete();
            }
            case 24,26 -> {
                if(ticks<12)return;
                notice="";
                center(mc,site.west());
            }
            case 25 -> {
                if(ticks<12 || !notice.contains("1/2"))return;
                check(!notice.contains("上炉实测") && !notice.contains("Last batch"),"original recipe has no trace");
            }
            case 27 -> {
                if(ticks<15 || !notice.contains("2/2"))return;
                check(notice.contains("上炉实测") || notice.contains("Last batch"),"heat lookup "+notice);
                server(p->{
                    var readings=com.iafenvoy.cofire.crafting.CraftJournal.of(p).trials(id(ROUTE_ID)).lastHeat();
                    check(readings.size()==4 && readings.stream().allMatch(r->!r.burnt() && notice.contains(" "+r.temperature())),
                            "four recorded readings "+readings);
                });
                screenshot(mc,"trace.png");
            }
            case 28 -> {
                if(ticks<5)return;
                complete();
            }
        }
        advance();
    }

    static void flame(Minecraft mc){
        if(BREWING && stage>=15){brew(mc);return;}
        if(ticks>480)throw new AssertionError("flame timeout "+stage+" "+notice);
        if(ticks<8)return;
        if(SCENARIO.equals("flameresume")){resumeFire(mc);return;}
        var user=mc.player;
        switch(stage){
            case 0 -> server(p->{
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                site=p.blockPosition().north(2);
                p.level().setBlockAndUpdate(site.below(),Blocks.STONE.defaultBlockState());
                if(BREWING)for(var wall:java.util.List.of(site.east().north(),site.east().south(),site.east(2),site.east().below()))p.level().setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
                p.level().setBlockAndUpdate(site.east(),(BREWING?Blocks.WATER:Blocks.GLASS).defaultBlockState());
                if(BREWING)p.level().setBlockAndUpdate(site.west(),Blocks.WATER_CAULDRON.defaultBlockState());
                p.level().setBlockAndUpdate(site,item("rain_lamp").getItem() instanceof net.minecraft.world.item.BlockItem b
                        ? b.getBlock().defaultBlockState():Blocks.AIR.defaultBlockState());
                var input=net.minecraft.world.item.crafting.CraftingInput.of(3,1,java.util.List.of(
                        Items.BOOK.getDefaultInstance(),Items.AMETHYST_SHARD.getDefaultInstance(),Items.MUD.getDefaultInstance()));
                var book=p.level().getServer().getRecipeManager().getRecipeFor(
                        net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,p.level()).orElseThrow().value().assemble(input);
                p.setItemInHand(MAIN_HAND,item("manual"));
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.AMETHYST_SHARD,2));
                p.getInventory().setItem(1,book);
                p.getInventory().setItem(2,new ItemStack(Items.CHARCOAL,2));
                p.getInventory().setItem(4,new ItemStack(Items.AMETHYST_SHARD,3));
                p.getInventory().setItem(5,Items.EMERALD.getDefaultInstance());
                var aura=p.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                p.getData(MxtAttachments.CULTIVATION).setCultivationProgress(aura,10);
                p.getData(SaturnAttachments.RESOURCE_HOLDER).set(aura.value().resource(),20);
            });
            case 1 -> mc.options.keyShift.setDown(true);
            case 2 -> mc.gameMode.useItem(user,MAIN_HAND);
            case 3 -> {
                mc.options.keyShift.setDown(false);
                if(user.getData(MxtAttachments.CULTIVATION).realmStages().isEmpty())return;
                select(mc,1);
                mc.options.keyUse.setDown(true);
                mc.gameMode.useItem(user,MAIN_HAND);
            }
            case 4 -> {
                if(user.getData(MxtAttachments.TECHNIQUE).learnedTechniques().stream().noneMatch(t->t.is(id("mud"))))return;
                mc.options.keyUse.setDown(false);
                select(mc,2);
                server(p->p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,Items.CHARCOAL.getDefaultInstance()));
            }
            case 5 -> hit(mc,site,.5,.3,.5);
            case 6 -> {
                if(!notice.contains("六秒内") && !notice.contains("within six seconds"))return;
                select(mc,3);
                hit(mc,site,.65,.3,.5);
            }
            case 7 -> hit(mc,site,.35,.3,.5);
            case 8 -> hit(mc,site,BREWING?.35:.65,.3,.5);
            case 9 -> {
                if(!notice.contains("入盏") && !notice.contains("entered the lamp") || ticks<125)return;
                select(mc,2);
                hit(mc,site,.5,.3,.5);
            }
            case 10 -> {
                if(!notice.contains("续燃六十秒") && !notice.contains("relit for sixty seconds"))return; check(user.getInventory().getItem(4).is(Items.AMETHYST_SHARD),"shard after breakthrough");
                select(mc,4);
                hit(mc,site,.5,.3,.5);
            }
            case 11 -> {
                if(!notice.contains("认主 ·") && !notice.contains("claimed ·"))return;
                select(mc,3);
                hit(mc,site,.5,.3,.5);
            }
            case 12 -> {
                if(!notice.contains("应召") && !notice.contains("summon or dismiss"))return;
                screenshot(mc,"study.png");
            }
            case 13 -> {
                select(mc,5);
                hit(mc,site,.5,.3,.5);
            }
            case 14 -> {
                if(!notice.contains("已应召") && !notice.contains("· Called ·") || !user.getOffhandItem().isEmpty())return;
                if(!BREWING)server(p->verifyFire(p,2));
                screenshot(mc,"gift.png");
            }
            case 15 -> complete();
        }
        advance();
    }

    static void index(Minecraft mc){
        if(ticks>250)throw new AssertionError("formula index "+stage+" "+notice);
        if(ticks<15)return;
        switch(stage){
            case 0 -> server(p->{
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                site=p.blockPosition().north(2);
                p.level().setBlockAndUpdate(site,Blocks.WATER_CAULDRON.defaultBlockState());
                p.setItemInHand(MAIN_HAND,item("double_pot"));
                p.setItemInHand(OFF_HAND,ItemStack.EMPTY);
            });
            case 1,3,5,7,9,11,13 -> {
                notice="";
                hit(mc,site,.5,.25,.5);
            }
            case 2,4,6,8,10,12,14 -> {
                if(!notice.contains("Click for next"))return;
                var sample=mc.player.getOffhandItem();
                check(!notice.contains("cofire.") && !notice.matches("(?s).*[一-龥].*"),"localized "+notice);
                if(stage==2)check(notice.contains("Formula 1/28") && notice.contains("Reed Breath Pill"),"first formula");
                if(stage==4)check(sample.is(Items.CARROT) && sample.getCount()==3 && notice.contains("Remedy")
                        && notice.contains("Main ingredient") && notice.contains("Sight Powder"),"carrot uses");
                if(stage==6)check(sample.is(Items.APPLE) && sample.getCount()==3 && notice.contains("Adjunct")
                        && notice.contains("Cornflower"),"spring");
                if(stage==8)check(notice.contains("Formula 2/28"),"full cursor");
                screenshot(mc,switch(stage){case 2->"all.png";case 4->"vision.png";case 6->"spring.png";case 8->"resume.png";case 10->"brook.png";case 12->"shore.png";default->"pond.png";});
                if(stage>=10){
                    String ingredient=stage==10?"Dawn Bell":stage==12?"Dried Kelp":"Shellbed Lotus";
                    check(sample.getCount()==1 && notice.contains("Finished pill") && notice.contains(ingredient)
                            && notice.contains(stage==12?"Formula 2/2":"Formula 1/2"),"pill lookup "+ingredient);
                }
                if(stage==14){complete();return;}
                if(stage==8 || stage==12){
                    String key=stage==8?"brook_qi":"formula_2_rest";
                    server(p->{
                        var formula=p.registryAccess().lookupOrThrow(com.iafenvoy.cofire.registry.CofireResourceKeys.FORMULA).getValue(id(key));
                        var pill=com.iafenvoy.mxt.registry.MxtItems.PILL.get().getDefaultInstance();
                        pill.set(MxtDataComponents.PILL,com.iafenvoy.mxt.data.item.PillComponent.ofPill(formula.result()));
                        p.setItemInHand(OFF_HAND,pill);
                    });
                    advance();
                    return;
                }
                if(stage==10){advance();return;}
                var next=stage==2?new ItemStack(Items.CARROT,3):stage==4?new ItemStack(Items.APPLE,3):ItemStack.EMPTY;
                server(p->p.setItemInHand(OFF_HAND,next));
            }
        }
        advance();
    }

    static void treasures(Minecraft mc) {
        if(ticks<10)return;
        if(stage==0){
            server(p->{p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);});
            advance();return;
        }
        if(stage==1){
            if(!mc.player.isCreative() || mc.screen!=null)return;
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player,mc.level.enabledFeatures(),false){
                @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics,int x,int y,float delta){
                    if(stage>=3){
                        var target=net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.parse("cofire:find_sky_iron")).orElseThrow();
                        for(var slot:getMenu().slots)if(slot.getItem().is(target)){
                            x=getGuiLeft()+slot.x+8;
                            y=getGuiTop()+slot.y+8;
                            break;
                        }
                    }
                    super.extractRenderState(graphics,x,y,delta);
                }
            });
            advance();return;
        }
        if(!(mc.screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen view))return;
        if(stage==2){
            var page=view.getCurrentPage();
            var tab=page.getVisibleTabs().stream().filter(t->t.getDisplayName().getString().equals("Cultivation of Fire · Treasures")).findFirst();
            if(tab.isEmpty()){
                var next=view.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(">")).findFirst().orElseThrow();
                var button=(net.minecraft.client.gui.components.Button)next;
                view.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX()+8,button.getY()+8,new net.minecraft.client.input.MouseButtonInfo(0,0)),false);
                ticks=0;return;
            }
            var click=new net.minecraft.client.input.MouseButtonEvent(view.getGuiLeft()+14+27*page.getColumn(tab.get()),
                    view.getGuiTop()+(page.isTop(tab.get())?-12:148),new net.minecraft.client.input.MouseButtonInfo(0,0));
            view.mouseClicked(click,false);
            view.mouseReleased(click);
            advance();return;
        }
        var ironSlot=view.getMenu().slots.stream().limit(45)
                .filter(slot->slot.getItem().is(net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.parse("cofire:find_sky_iron")).orElseThrow())).findFirst().orElseThrow();
        check(ironSlot.getItem().getHoverName().getString().equals("Tribulation Eye Darksteel"),"sky iron name");
        if(stage==3){

            screenshot(mc,"first.png");advance();
        }
        else if(stage==4 && ticks>=17){screenshot(mc,"second.png");advance();}
        else if(stage==5)complete();
    }

    static void library(Minecraft mc){
        if(ticks>320)throw new AssertionError("book timeout "+stage);
        if(ticks<10)return;
        if(stage==0){
            server(user->{
                var input=net.minecraft.world.item.crafting.CraftingInput.of(2,1,java.util.List.of(
                        Items.PAPER.getDefaultInstance(),Items.CHARCOAL.getDefaultInstance()));
                var book=user.level().getServer().getRecipeManager().getRecipeFor(
                        net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,user.level()).orElseThrow().value().assemble(input);
                check(book.is(com.iafenvoy.cofire.registry.CofireItems.FIELD_NOTES.get()),"notes recipe");
                user.setItemInHand(MAIN_HAND,book);
            });
            advance();return;
        }
        if(stage==1){
            if(!mc.player.getMainHandItem().is(com.iafenvoy.cofire.registry.CofireItems.FIELD_NOTES.get()))return;
            mc.gameMode.useItem(mc.player,MAIN_HAND);
            advance();return;
        }
        if(mc.screen instanceof com.iafenvoy.handbook.ReaderScreen reader){
            var doc=reader.getLinkedDocument();
            if(doc==null || ticks<25)return;
            var left=doc.getElementById("leftBody");
            if(stage==2)screenshot(mc,"cover.png");
            if(stage==3)check(doc.getElementById("rightTitle").getTextContent().equals("炉边手记"),"real title");
            if(stage==4){
                check(left.getChildElementCount()==9,"nine chapters");
                screenshot(mc,"contents.png");
            }
            if(stage==5){
                check(left.getTextContent().contains("炉心诀"),"real first chapter");
                screenshot(mc,"chapter.png");
                advance();return;
            }
            if(stage==6){reader.onClose();advance();return;}
            reader.keyPressed(new net.minecraft.client.input.KeyEvent(262,0,0));
            advance();return;
        }
        if(stage==7 && mc.screen==null){complete();return;}
    }
    static void keel(Minecraft mc){
        if(ticks>300)throw new AssertionError("keel timeout "+stage+" "+notice);
        if(mc.screen!=null)return;
        var p=mc.player;
        switch(stage){
            case 0 -> {
                if(ticks<25)return;
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var rank=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("zhuji")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(rank);
                    user.getData(SaturnAttachments.RESOURCE_HOLDER).set(rank.value().aura().value().resource(),24);
                    var world=user.level();
                    site=user.blockPosition();
                    var lake=site.north(2).below();
                    for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                        var at=lake.offset(x,0,z);
                        world.setBlockAndUpdate(at.below(),Blocks.STONE.defaultBlockState());
                        world.setBlockAndUpdate(at,Math.max(Math.abs(x),Math.abs(z))==2?Blocks.OAK_PLANKS.defaultBlockState():Blocks.WATER.defaultBlockState());
                    }
                    testBoat=EntityType.OAK_BOAT.create(world,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    testBoat.setPos(lake.getCenter().add(0,.1,0));
                    check(world.addFreshEntity(testBoat),"spawn");
                    user.getInventory().setItem(1,item("g_keel"));
                    user.setItemInHand(MAIN_HAND,ItemStack.EMPTY);
                });
                advance();
            }
            case 1,5 -> {
                if(ticks<20)return;
                var boats=mc.level.getEntitiesOfClass(AbstractBoat.class,p.getBoundingBox().inflate(4));
                if(boats.size()!=1)return;
                var boat=boats.getFirst();
                var delta=boat.getBoundingBox().getCenter().subtract(p.getEyePosition());
                p.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
                p.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
                var point=boat.getBoundingBox().clip(p.getEyePosition(),p.getEyePosition().add(p.getLookAngle().scale(p.entityInteractionRange()))).orElseThrow();
                mc.gameMode.interact(p,boat,new net.minecraft.world.phys.EntityHitResult(boat,point),MAIN_HAND);
                advance();
            }
            case 2 -> {
                if(!p.isPassenger())return;
                select(mc,1);p.setXRot(-10);advance();
            }
            case 3 -> {
                if(ticks<8)return;
                mc.gameMode.useItem(p,MAIN_HAND);advance();
            }
            case 4 -> {
                if(ticks<14)return;
                screenshot(mc,"register.png");
                server(user->{
                    check(testBoat.getControllingPassenger()==user,"solo pilot");
                    user.stopRiding();
                    user.teleportTo(site.getX()+.5,site.getY(),site.getZ()+.5);
                });
                advance();
            }
            case 6 -> {
                if(ticks<16)return;
                server(user->check(com.iafenvoy.cofire.item.KeelStone.isMoored(testBoat),"moor by ray"));
                screenshot(mc,"moored.png"); advance();
            }
            case 7 -> {
                if(ticks<14)return;
                select(mc,0);advance();
            }
            case 8 -> {
                if(ticks<14)return;
                server(user->check(!com.iafenvoy.cofire.item.KeelStone.isMoored(testBoat),"release"));
                advance();
            }
            case 9 -> complete();
        }
    }
    static void pole(Minecraft mc){
        if(ticks>800)throw new AssertionError("pole timeout "+stage+" "+notice);
        if(mc.screen!=null)return;
        var p=mc.player;
        switch(stage){
            case 0 -> {
                if(ticks<25)return;
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    if(BUOY){
                        var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("lianqi")));
                        user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                        user.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),30);
                        var board=user.level().getScoreboard();
                        board.addPlayerToTeam(user.getScoreboardName(),board.addPlayerTeam("Harbor"));
                    }
                    site=user.blockPosition().north(2);
                    user.level().setBlockAndUpdate(site,Blocks.FLETCHING_TABLE.defaultBlockState());
                    user.level().setBlockAndUpdate(site.east(),Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL,3));
                    user.setItemInHand(MAIN_HAND,item(BUOY?"buoy_blank":PLUMB?"plumb_blank":"pole_blank"));
                    user.getInventory().setItem(1,item("peg"));
                    user.getInventory().setItem(2,item("cord"));
                });
                advance();
            }
            case 1 -> {
                if(ticks<10 || !p.getMainHandItem().is(item(BUOY?"buoy_blank":PLUMB?"plumb_blank":"pole_blank").getItem()))return;
                center(mc,site);advance();
            }
            case 2 -> {
                if(!notice.contains("定脚") || ticks<(BUOY?368:PLUMB?188:218))return;
                hit(mc,site,.2,1,.5);advance();
            }
            case 3,4,5,6 -> {
                if(ticks<7)return;
                if(stage==6 && BUOY){advance();return;}
                if(stage==6)hit(mc,site,.5,1,PLUMB?.8:.2);
                else if(PLUMB && (stage==3 || stage==5)){advance();return;}
                else hit(mc,site,stage==3?.2:.8,1,.5);
                advance();
            }
            case 7 -> {
                if(ticks<12 || !notice.contains(PLUMB?"1/1":"2/2") || !notice.contains(BUOY?"梁 0":PLUMB?"梁 1":"梁 -1"))return;
                screenshot(mc,"lash.png");
                server(user->check(com.iafenvoy.cofire.item.SoundingPole.inspect(user.getMainHandItem()).beam()==(BUOY?0:PLUMB?1:-1),"beam"));
                advance();
            }
            case 8 -> {
                if(ticks<(BUOY?605:PLUMB?305:355))return;
                hit(mc,site.east(),.5,1,.94);advance();
            }
            case 9 -> {
                if(ticks<10 || !notice.contains("空载稳"))return;
                screenshot(mc,"empty.png");
                mc.options.keyShift.setDown(true);
                advance();
            }
            case 10 -> {
                if(ticks<(BUOY?245:PLUMB?125:145))return;
                hit(mc,site.east(),.5,1,.94);advance();
            }
            case 11 -> {
                if(ticks<12 || !p.getMainHandItem().is(item(BUOY?"g_buoy":PLUMB?"g_plumb":"g_pole").getItem()))return;
                if(BUOY){
                    server(user->check(user.getMainHandItem().getMaxDamage()==13,"perfect marker"));
                    center(mc,site);
                    stage=14;ticks=0;return;
                }
                screenshot(mc,"pole.png");
                mc.options.keyShift.setDown(false);
                server(user->{
                    check(user.getMainHandItem().is(item(BUOY?"g_buoy":PLUMB?"g_plumb":"g_pole").getItem()),"pole delivered");
                    var at=user.blockPosition();
                    if(PLUMB){
                        site=at.below();
                        user.level().setBlockAndUpdate(site,Blocks.STONE.defaultBlockState());
                        user.level().setBlockAndUpdate(site.north(),Blocks.AIR.defaultBlockState());
                        user.level().setBlockAndUpdate(site.north().below(),Blocks.AIR.defaultBlockState());
                        user.level().setBlockAndUpdate(site.north().below(2),Blocks.WATER.defaultBlockState());
                    }else user.level().setBlockAndUpdate(at,Blocks.WATER.defaultBlockState());
                });
                advance();
            }
            case 14 -> {
                if(ticks<18 || p.getMainHandItem().getDamageValue()!=1)return;
                server(user->check(com.iafenvoy.cofire.item.RouteBuoy.visibleTo(user,user),"marker active"));
                screenshot(mc,"marker.png");
                mc.options.keyShift.setDown(false);
                select(mc,1);advance();
            }
            case 15 -> {
                if(ticks<35)return;
                server(user->check(!com.iafenvoy.cofire.item.RouteBuoy.visibleTo(user,user) && user.getInventory().getItem(0).getDamageValue()==1,"switch off"));
                screenshot(mc,"off.png");complete();
            }
            case 12 -> {
                if(ticks<10)return;
                if(PLUMB){
                    p.setYRot(180);advance();return;
                }
                p.setXRot(-50);mc.gameMode.useItem(p,MAIN_HAND);advance();
            }
            case 13 -> {
                if(PLUMB && ticks==6)hit(mc,site,.5,1,.12);
                if(ticks<18 || !notice.contains(PLUMB?"落差 2 格，止于水面":"水深 1 格"))return;
                screenshot(mc,"depth.png");
                complete();
            }
        }
    }

    static void watch(Minecraft mc){
        if(ticks>3000)throw new AssertionError("watch timeout "+stage+" "+notice);
        if(mc.screen!=null)return;
        switch(stage){
            case 0 -> {
                if(ticks<30)return;
                if(SCENARIO.equals("watchresume")){
                    site=mc.player.blockPosition().north(2);
                    check(mc.player.getMainHandItem().is(Items.CLOCK) && mc.level.getBlockState(site).is(Blocks.CAMPFIRE),"restored site");
                    server(p->{
                        var state=com.iafenvoy.cofire.cultivation.WatchMeals.ledger(p);
                        LOGGER.info("WATCH_RESUME {} {}",p.getUUID(),state);
                        check(state.ticks()>1200 && state.ticks()<2400 && state.locked()==82 && state.pending()==41
                                && state.skipped()==1 && state.streak()==1 && state.missed()==0,"saved meal");
                        check(p.getInventory().getItem(1).is(Items.BREAD) && p.getInventory().getItem(1).getCount()==2,"restored bread");
                        var aura=p.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA,id("hearth")));
                        var resource=aura.value().resource();
                        var bounds=com.iafenvoy.saturn.runtime.resource.ResourceService.resolveBounds(resource.value(),
                                com.iafenvoy.saturn.util.formula.FormulaContext.of(p).withResource(resource)).orElseThrow();
                        check(bounds.min()==82 && bounds.max()==164,"restored floor");
                    });
                    inspectKey=java.util.Arrays.stream(mc.options.keyMappings).filter(k->k.getName().equals("key.cofire.introspect")).findFirst().orElseThrow();
                    inspectKey.setDown(true);
                    stage=10;ticks=0;return;
                }
                server(p->{
                    p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    var realm=p.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id("yuanying")));
                    p.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    p.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),100);
                    p.setItemInHand(MAIN_HAND,Items.CLOCK.getDefaultInstance());
                    p.getInventory().setItem(1,new ItemStack(Items.BREAD,2));
                    site=p.blockPosition().north(2);
                    p.level().setBlockAndUpdate(site,Blocks.CAMPFIRE.defaultBlockState());
                });
                mc.options.keyShift.setDown(true);
                advance();
            }
            case 1 -> {
                if(!mc.player.getMainHandItem().is(Items.CLOCK) || ticks<12 || !mc.level.getBlockState(site).is(Blocks.CAMPFIRE))return;
                hit(mc,site,.5,.4,.5);
                advance();
            }
            case 2 -> {
                if(!notice.contains("开班，第一"))return;
                mc.options.keyShift.setDown(false);advance();
            }
            case 3 -> {
                if(ticks<8)return;
                hit(mc,site,.5,.4,.5);advance();
            }
            case 4 -> {
                if(!notice.contains("合计锁灵 41") || ticks<12)return;
                screenshot(mc,"reserved.png");
                server(p->{
                    check(com.iafenvoy.cofire.cultivation.WatchMeals.ledger(p).pending()==41,"first pending");
                    p.level().getServer().tickRateManager().setTickRate(100);
                });
                advance();
            }
            case 5 -> {
                if(!notice.contains("本餐辟谷"))return;
                advance();
            }
            case 6 -> {
                if(ticks<20)return;
                screenshot(mc,"skipped.png");
                hit(mc,site,.5,.4,.5);
                advance();
            }
            case 7 -> {
                if(!notice.contains("合计锁灵 82") || ticks<25)return;
                screenshot(mc,"second.png");
                server(p->{
                    var state=com.iafenvoy.cofire.cultivation.WatchMeals.ledger(p);
                    check(state.locked()==82,"both locked");
                    if(SCENARIO.equals("watchsave")){
                        p.level().getServer().tickRateManager().setTickRate(20);
                        LOGGER.info("WATCH_SAVE {} {}",p.getUUID(),state);
                    }
                });
                if(SCENARIO.equals("watchsave")){complete();return;}
                advance();
            }
            case 10 -> {
                if(ticks>4)inspectKey.setDown(false);
                if(!reading.contains("辟谷占用 82"))return;
                advance();
            }
            case 11 -> {
                if(ticks<8)return;
                screenshot(mc,"restored.png");
                hit(mc,site,.5,.15,1);
                advance();
            }
            case 12 -> {
                if(!notice.contains("恢复领粮") || ticks<10)return;
                screenshot(mc,"withdrawn.png");
                server(p->{
                    var state=com.iafenvoy.cofire.cultivation.WatchMeals.ledger(p);
                    check(state.locked()==41 && state.pending()==0 && state.skipped()==1,"first still locked");
                    p.level().getServer().tickRateManager().setTickRate(100);
                });
                advance();
            }
            case 13 -> {
                if(!notice.contains("领餐吃下") || mc.player.getInventory().getItem(1).getCount()!=1)return;
                advance();
            }
            case 14 -> {
                if(ticks<20)return;
                screenshot(mc,"eaten.png");
                stage=8;ticks=0;
            }
            case 8 -> {
                if(!notice.contains("交班，解除"))return;
                server(p->{
                    p.level().getServer().tickRateManager().setTickRate(20);
                    var state=com.iafenvoy.cofire.cultivation.WatchMeals.ledger(p);
                    boolean resumed=SCENARIO.equals("watchresume");
                    check(state.locked()==0 && state.streak()==(resumed?0:2) && !state.running() && state.missed()==0,"watch complete");
                    check(p.getInventory().getItem(1).getCount()==(resumed?1:2),"bread accounted");
                });
                advance();
            }
            case 9 -> {
                if(ticks<8)return;
                screenshot(mc,"closed.png");complete();
            }
        }
    }

    static void inner(Minecraft mc){
        if(ticks>180)throw new AssertionError("focus timeout stage "+stage+" reports "+reports);
        if(mc.screen!=null)return;
        switch(stage){
            case 0 -> {
                if(ticks<30)return;
                inspectKey=java.util.Arrays.stream(mc.options.keyMappings).filter(k->k.getName().equals(VEIL?"key.cofire.conceal":"key.cofire.introspect")).findFirst().orElseThrow();
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    user.level().setBlockAndUpdate(user.blockPosition().below(),Blocks.STONE.defaultBlockState());
                    var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id(VEIL?"yuanying":"lianqi")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    if(VEIL){
                        user.level().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
                        user.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),100);
                    }
                });
                mc.options.keyShift.setDown(!VEIL);
                advance();
            }
            case 1 -> {
                if(ticks<15 || !mc.player.onGround())return;
                check(net.neoforged.neoforge.client.ClientCommandHandler.runCommand("chuanyin send Nobody probe"),"private client command");
                inspectKey.setDown(true);
                advance();
            }
            case 2 -> {
                if(ticks<8 || !whisperDenied)return;
                inspectKey.setDown(false);
                if(VEIL){
                    if(ticks<75)return;
                    server(user->{
                        check(com.iafenvoy.cofire.cultivation.Concealment.active(user),"active");
                        var world=user.level();
                        var at=user.position().add(0,.5,5.5);
                        var flower=BlockPos.containing(at);
                        world.setBlockAndUpdate(flower.below(),Blocks.GRASS_BLOCK.defaultBlockState());
                        world.setBlockAndUpdate(flower,BuiltInRegistries.BLOCK.getOptional(id("bell")).orElseThrow().defaultBlockState());
                        guardBee=net.minecraft.world.entity.EntityType.BEE.create(world,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                        guardBee.setPos(at);
                        guardBee.setNoGravity(true);
                        guardBee.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FLYING_SPEED).setBaseValue(0);
                        guardBee.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
                        world.addFreshEntity(guardBee);
                    });
                    mc.player.setYRot(0);
                    mc.player.setXRot(10);
                    stage=5;ticks=0;return;
                }
                server(user->check(com.iafenvoy.cofire.cultivation.Introspection.remaining(user)>0,"focus started"));
                screenshot(mc,"focus.png");
                advance();
            }
            case 5 -> {
                if(ticks<35)return;
                server(user->check(guardBee.getTarget()==null && guardBee.canAttack(user)
                        && guardBee.distanceToSqr(user)>16 && guardBee.distanceToSqr(user)<64,"undetected"));
                screenshot(mc,"hidden.png");
                advance();
            }
            case 6 -> {inspectKey.setDown(true);advance();}
            case 7 -> {
                if(ticks<4)return;
                inspectKey.setDown(false);
                if(reports==0)return;
                server(user->check(guardBee.getTarget()==user && !com.iafenvoy.cofire.cultivation.Concealment.active(user),"noticed"));
                advance();
            }
            case 8 -> {
                if(ticks<5)return;
                screenshot(mc,"alert.png");
                complete();
            }
            case 3 -> {
                if(reports==0)return;
                advance();
            }
            case 4 -> {
                if(ticks<8)return;
                check(reports==1,"one private report");
                server(user->check(com.iafenvoy.cofire.cultivation.Introspection.remaining(user)==0,"finished"));
                screenshot(mc,"report.png");
                mc.options.keyShift.setDown(false);
                complete();
            }
        }
    }

    private static void runScenario(Minecraft mc){
        var p=mc.player;
        var held=p.getMainHandItem();
        if(ticks%80==0) LOGGER.info("PROBE_WAIT {} {} {} path={} rack={}",stage,mc.screen,held,Workshop.inspect(held).strokes(),site==null?"":p.level().getBlockState(site.east()));
        if(ticks>240)throw new AssertionError("timeout "+stage);
        if(mc.screen!=null)return;
        switch(stage){
            case 0 -> {
                if(ticks<20)return;
                server(user->{
                    user.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    site=user.blockPosition().north(2);
                    var world=user.level();
                    world.setBlockAndUpdate(site,Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
                    world.setBlockAndUpdate(site.east(),BuiltInRegistries.BLOCK.getOptional(id("drying_rack")).orElseThrow().defaultBlockState());
                    world.setBlockAndUpdate(site.west(),BuiltInRegistries.BLOCK.getOptional(id("inkstone")).orElseThrow().defaultBlockState());
                    world.setBlockAndUpdate(site.east(2),Blocks.GRINDSTONE.defaultBlockState());
                    var realm=user.registryAccess().lookupOrThrow(MxtResourceKeys.REALM_STAGE).getOrThrow(ResourceKey.create(MxtResourceKeys.REALM_STAGE,id(WARD?(GROUND?"jindan":"lianqi"):BANK?"heti":"dujie")));
                    user.getData(MxtAttachments.CULTIVATION).setRealmStage(realm);
                    user.getData(SaturnAttachments.RESOURCE_HOLDER).set(realm.value().aura().value().resource(),40);
                    var inv=user.getInventory();
                    inv.setItem(0,Items.WATER_BUCKET.getDefaultInstance());
                    inv.setItem(1,item("cinnabar"));
                    inv.setItem(2,item(GROUND?"sig_silk":BANK?"trace_foil":"reed_paper"));
                    inv.setItem(3,BANK?Items.OAK_PRESSURE_PLATE.getDefaultInstance():item("brush"));
                    if(!BANK && !WARD)user.setItemInHand(OFF_HAND,item("ore_bolt"));
                    if(GROUND){
                        world.setBlockAndUpdate(site.east().above(4),Blocks.GLASS.defaultBlockState());
                        world.getServer().setWeatherParameters(0,2000,true,false);
                    }
                    if(BANK){
                        shore=user.blockPosition().below();
                        world.setBlockAndUpdate(shore,Blocks.GRASS_BLOCK.defaultBlockState());
                        world.setBlockAndUpdate(shore.above(),BuiltInRegistries.BLOCK.getOptional(id("herb_rift")).orElseThrow().defaultBlockState());
                        for(int x=-4;x<=4;x++) for(int z=1;z<=15;z++){
                            var water=shore.offset(x,0,z);
                            world.setBlockAndUpdate(water.below(),Blocks.STONE.defaultBlockState());
                            world.setBlockAndUpdate(water,Blocks.WATER.defaultBlockState());
                        }
                        var boat=EntityType.OAK_BOAT.create(world,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                        boat.setPos(shore.south(2).getCenter().add(0,.5,0));
                        boat.setYRot(0);
                        check(world.addFreshEntity(boat),"moored boat");
                    }
                    user.inventoryMenu.broadcastChanges();
                });advance();if(BANK)stage=40;}
            case 40 -> {
                if(ticks<10 || !p.level().getBlockState(shore.above()).is(BuiltInRegistries.BLOCK.getOptional(id("herb_rift")).orElseThrow()))return;
                p.setXRot(90);
                var ray=(BlockHitResult)p.pick(4.5,1,false);
                check(ray.getBlockPos().equals(shore.above()),"found ears");
                screenshot(mc,"wheat.png");
                mc.gameMode.startDestroyBlock(ray.getBlockPos(),ray.getDirection());
                advance();
            }
            case 41 -> {
                if(!p.level().getBlockState(shore.above()).isAir())return;
                for(int slot=0;slot<9;slot++){
                    var crop=p.getInventory().getItem(slot);
                    if(!crop.is(item("herb_rift").getItem()))continue;
                    check(crop.getOrDefault(MxtDataComponents.HERB_AGE,0)>=1 && crop.has(MxtDataComponents.QUALITY),"harvested mature ears");
                    select(mc,slot);advance();break;
                }
            }
            case 42 -> {
                if(ticks<5)return;
                mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
                    net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,BlockPos.ZERO,net.minecraft.core.Direction.DOWN));
                advance();
            }
            case 43 -> {
                if(!p.getOffhandItem().is(item("herb_rift").getItem()))return;
                select(mc,0);stage=1;ticks=0;
            }
            case 1 -> {if(!held.is(Items.WATER_BUCKET)||!p.level().getBlockState(site).is(Blocks.CARTOGRAPHY_TABLE))return;
                center(mc,site.west());advance();}
            case 2 -> {if(!held.is(Items.BUCKET))return;select(mc,1);advance();}
            case 3 -> {if(ticks<3)return;center(mc,site.west());advance();}
            case 4 -> {if(!held.isEmpty())return;select(mc,2);advance();}
            case 5 -> {if(ticks<3)return;center(mc,site.west());advance();}
            case 6 -> {if(!held.is(item(PAPER).getItem()))return;
                server(user->{
                    var state=user.level().getBlockState(site.west());
                    check(state.toString().contains("measures=11") && state.toString().contains("ground=false")
                        && user.getInventory().getItem(0).is(Items.BUCKET) && user.getInventory().getItem(1).isEmpty()
                        && user.getMainHandItem().is(item(PAPER).getItem()),"inkstone single charge");
                });
                if(BANK || WARD){stage=13;ticks=0;return;}
                hit(mc,site.east(2),.38,.87,.5);advance();}
            case 7 -> {if(Workshop.bevel(p.getOffhandItem())!=1)return;hit(mc,site.east(2),.62,.87,.5);advance();}
            case 8 -> {if(Workshop.bevel(p.getOffhandItem())!=3)return;mc.options.keyShift.setDown(true);advance();}
            case 9 -> {if(!p.isShiftKeyDown()||ticks<6)return;hit(mc,site,.16,1,.5);advance();}
            case 10 -> {if(!p.getOffhandItem().isEmpty()||Workshop.pressedEdge(held).isEmpty())return;
                batch=Workshop.inspect(held).batch().orElseThrow();
                mc.options.keyShift.setDown(false);select(mc,3);advance();}
            case 11 -> {if(ticks<5)return;
                mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
                    net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,BlockPos.ZERO,net.minecraft.core.Direction.DOWN));advance();}
            case 12 -> {if(!p.getOffhandItem().is(BANK?Items.OAK_PRESSURE_PLATE:item("brush").getItem()))return;
                select(mc,2);advance();}
            case 13 -> {
                if(ticks<5 || !Workshop.inspect(held).strokes().equals(path.substring(0,stroke)))return;
                if((BANK || WARD) && stroke==1) batch=Workshop.inspect(held).batch().orElseThrow();
                if(BANK && stroke==path.length() && !p.getOffhandItem().is(Items.OAK_PRESSURE_PLATE)){
                    check(p.getOffhandItem().isEmpty(),"wheat consumed");
                    select(mc,3);stage=11;ticks=0;return;
                }
                if(stroke==path.length()){
                    check(Workshop.inspect(held).batch().orElseThrow().equals(batch),"continuous batch "+batch);
                    screenshot(mc,"route.png");mc.options.keyShift.setDown(true);advance();return;
                }
                int n=((BANK || WARD)?path:"854115633").charAt(stroke)-'1';
                hit(mc,site,(n%3+.5)/3,1,path.charAt(stroke)=='v'?.04:(n/3+.5)/3);
                stroke++;ticks=0;}
            case 14 -> {if(ticks<6||!p.isShiftKeyDown())return;center(mc,site);advance();}
            case 15 -> {if(Workshop.trial(held).flatMap(t->t.design()).filter(id(DESIGN)::equals).isEmpty())return;
                if(GROUND)server(user->{
                    check(user.level().isRainingAt(site.above()),"silk written in rain");
                    var ink=Workshop.ink(user.getMainHandItem()).orElseThrow();
                    check(ink.moisture().size()==8 && ink.moisture().getLast()==3,"rain moisture");
                    check(!user.level().isRainingAt(site.east().above()),"sheltered rack");
                });
                if(BANK)server(user->{observed=user;balance=qi(user);LOGGER.info("Before seal {}",balance);});
                mc.options.keyShift.setDown(false);advance();}
            case 16 -> {if(ticks<6||p.isShiftKeyDown())return;center(mc,site.east());advance();}
            case 17 -> {if(!held.isEmpty() || ticks<8)return;
                server(user->{if(BANK){
                    observed=null;
                    check(payments==1 && Math.abs(spent-10)<.0001,"single seal debit "+spent);
                }check(user.level().getBlockEntity(site.east()) instanceof com.iafenvoy.cofire.crafting.DryingRack.Rack r && r.remaining().size()==1 && r.remaining().getFirst()>0,"wet sheet in rack");});
                screenshot(mc,"wet.png");advance();}
            case 18 -> {if(!p.level().getBlockState(site.east()).toString().contains("ready=true"))return;
                screenshot(mc,"ready.png");center(mc,site.east());advance();}
            case 19 -> {if(!held.has(MxtDataComponents.TALISMAN))return;
                server(user->{
                    check(user.getMainHandItem().get(MxtDataComponents.TALISMAN).talisman().orElseThrow().is(id(DESIGN)),"crafted "+DESIGN);
                    if(BANK){
                        check(BankTrace.current(user).isEmpty(),"test never wrote a shore");
                        check(user.getOffhandItem().is(Items.OAK_PRESSURE_PLATE),"sample preserved");
                        LOGGER.info("After drying {}",qi(user));
                    }
                    check(java.util.Collections.frequency(com.iafenvoy.cofire.crafting.CraftJournal.of(user).recent(),batch)==1,"journal batch");
                    check(!((com.iafenvoy.cofire.crafting.DryingRack.Rack)user.level().getBlockEntity(site.east())).hasOutput(),"rack emptied");
                });
                p.setYRot(0);p.setXRot(0);advance();}
            case 20 -> {if(ticks<6)return;mc.gameMode.useItem(p,MAIN_HAND);advance();}
            case 21 -> {
                if(WARD){
                    if(ticks<14)return;
                    server(user->check(user.getMainHandItem().isEmpty() && com.iafenvoy.cofire.talisman.Ward.current(user).orElseThrow().ward().grounding()==GROUND,"ward armed"));
                    screenshot(mc,"armed.png");stage=60;ticks=0;return;
                }
                if(BANK){stage=30;ticks=0;return;}if(!active(p)||!p.getMainHandItem().isEmpty()||ticks<18)return;
                screenshot(mc,"wall.png");server(user->{check(active(user),"server wall");side=shoot(user,2.2);});advance();}
            case 22 -> {if(ticks<10)return;
                server(user->{check(active(user)&&side.isAlive()&&side.getZ()<user.getZ()+1.5,"side passed");side.discard();front=shoot(user,0);});advance();}
            case 23 -> {if(active(p)||ticks<10)return;
                server(user->check(!active(user)&&front.isRemoved()&&!user.isOnFire(),"front intercepted"));
                advance();}
            case 24 -> complete();
            case 30 -> {
                if(ticks<15 || !held.isEmpty())return;
                var boats=mc.level.getEntitiesOfClass(AbstractBoat.class,p.getBoundingBox().inflate(3));
                if(boats.size()!=1)return;
                var boat=boats.getFirst();
                server(user->{
                    var mark=BankTrace.current(user).orElseThrow();
                    check(mark.foot().equals(shore) && mark.water().equals(shore.south()) && !mark.boarded(),"personal waterline");
                });
                var delta=boat.getBoundingBox().getCenter().subtract(p.getEyePosition());
                p.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
                p.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
                var point=boat.getBoundingBox().clip(p.getEyePosition(),p.getEyePosition().add(p.getLookAngle().scale(p.entityInteractionRange()))).orElseThrow();
                mc.gameMode.interact(p,boat,new net.minecraft.world.phys.EntityHitResult(boat,point),MAIN_HAND);
                advance();
            }
            case 31 -> {
                if(!(p.getVehicle() instanceof AbstractBoat) || ticks<8)return;
                server(user->check(user.getVehicle() instanceof AbstractBoat && BankTrace.current(user).orElseThrow().boarded(),"server aboard"));
                mc.options.keyUp.setDown(true);advance();
            }
            case 32 -> {
                if(ticks<25 || p.getZ()<shore.getZ()+5)return;
                mc.options.keyUp.setDown(false);
                server(user->check(user.getZ()>shore.getZ()+4 && BankTrace.current(user).orElseThrow().foot().equals(shore),"origin fixed while sailing"));
                screenshot(mc,"aboard.png");advance();
            }
            case 33 -> {if(ticks<8)return;mc.options.keyShift.setDown(true);advance();}
            case 34 -> {
                if(p.isPassenger() || ticks<10)return;
                mc.options.keyShift.setDown(false);
                server(user->check(!user.isPassenger() && BankTrace.current(user).isEmpty() && user.level().getBlockState(shore.south()).is(Blocks.WATER),"dismount clears mark with water intact"));
                screenshot(mc,"landed.png");advance();
            }
            case 35 -> complete();
            case 60 -> {
                if(ticks<8)return;
                server(user->{
                    var level=user.level();
                    var foe=EntityType.ZOMBIE.create(level,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    var source=GROUND?level.damageSources().lightningBolt():level.damageSources().mobAttack(foe);
                    if(GROUND)check(level.isRainingAt(user.blockPosition()),"rain is not immersion");
                    float before=user.getHealth();
                    user.hurtServer(level,source,8);
                    float spent=before-user.getHealth();
                    check(com.iafenvoy.cofire.talisman.Ward.current(user).isEmpty() && spent==(GROUND?4:5),"ward spent "+spent);
                });
                advance();
            }
            case 61 -> {if(ticks<10)return;complete();}
        }
    }

    private static void advance() {
        stage++;
        ticks = 0;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        LOGGER.info("CLIENT_SMOKE_CHECK scenario={} stage={} {}", SCENARIO, stage, message);
    }

    private static void server(Consumer<ServerPlayer> operation) {
        Minecraft minecraft = Minecraft.getInstance();
        var server = minecraft.getSingleplayerServer();
        if (server == null) throw new IllegalStateException("This helper requires an integrated server");
        if (serverWork != null) throw new IllegalStateException("A server operation is already pending");
        serverWork = server.submit(() -> {
            var players = server.getPlayerList().getPlayers();
            if (players.size() != 1) throw new IllegalStateException("Expected one isolated test player");
            operation.accept(players.getFirst());
        });
    }

    private static void screenshot(Minecraft minecraft, String fileName) {
        SCREENSHOTS.incrementAndGet();
        Screenshot.grab(minecraft.gameDirectory, fileName, minecraft.getMainRenderTarget(), 1, message -> {
            LOGGER.info("CLIENT_SMOKE_SCREENSHOT scenario={} {}", SCENARIO, message.getString());
            SCREENSHOTS.decrementAndGet();
        });
    }

    private static void complete() {
        completing = true;
    }
}








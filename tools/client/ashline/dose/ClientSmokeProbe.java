package dev.codex.clienttest;

import com.mojang.logging.LogUtils;
import com.iafenvoy.mxt.registry.*;
import com.iafenvoy.mxt.runtime.cultivation.CultivationService;
import com.iafenvoy.saturn.registry.SaturnAttachments;
import com.iafenvoy.saturn.util.formula.FormulaContext;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import static net.minecraft.world.InteractionHand.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/** Temporary probe for NeoForge 26.1.2. Adapt runScenario before running. */
@EventBusSubscriber(modid = "cofire_test", value = Dist.CLIENT)
public final class ClientSmokeProbe {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SCENARIO = "dose";
    private static final long TIMEOUT_NANOS = 180_000_000_000L;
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
            if (System.nanoTime() - started > TIMEOUT_NANOS)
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
            runScenario(minecraft);
        } catch (Throwable failure) {
            finished = true;
            LOGGER.error("CLIENT_SMOKE_FAIL scenario=" + SCENARIO + " stage=" + stage
                    + " screen=" + minecraft.screen, failure);
            minecraft.stop();
        }
    }

    static double before,after;
    static int finishes;
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void beforeDose(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish e){
        if(e.getEntity() instanceof ServerPlayer p && e.getItem().is(MxtItems.PILL.get()))
            before=p.getData(SaturnAttachments.RESOURCE_HOLDER).get(aura(p).value().resource());
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void afterDose(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish e){
        if(e.getEntity() instanceof ServerPlayer p && e.getItem().is(MxtItems.PILL.get())){
            after=p.getData(SaturnAttachments.RESOURCE_HOLDER).get(aura(p).value().resource());
            finishes++;
        }
    }
    private static int rank;
    private static final String[] pills={"foundation","golden_core","nascent_soul"};
    private static final String[] targets={"zhuji","jindan","yuanying"};
    private static final int[] costs={20,35,45};
    private static final int[] refunds={10,18,24};
    private static net.minecraft.core.Holder<com.iafenvoy.mxt.data.aura.Aura> aura(net.minecraft.world.entity.player.Player p){
        return p.registryAccess().lookupOrThrow(MxtResourceKeys.AURA).getOrThrow(ResourceKey.create(MxtResourceKeys.AURA,Identifier.parse("cofire:hearth")));
    }
    private static void prepare(ServerPlayer p){
        var a=aura(p);
        var ctx=FormulaContext.of(p);
        var qi=p.getData(SaturnAttachments.RESOURCE_HOLDER);
        var spirit=p.getData(MxtAttachments.CULTIVATION);
        if(rank==0){
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.setItemInHand(OFF_HAND,Items.AMETHYST_SHARD.getDefaultInstance());
            CultivationService.addProgressForChain(p,a,10,ctx);
            CultivationService.attempt(p,spirit,qi,a,ctx,()->true);
            check(spirit.realmStage(a)!=null,"entered qi refinement");
        }
        var item=switch(rank){
            case 0 -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(Identifier.parse("cofire:ringing_iron")).orElseThrow();
            case 1 -> Items.GOLD_BLOCK;
            default -> Items.ENDER_PEARL;
        };
        var pill=MxtItems.PILL.get().getDefaultInstance();
        var definition=p.registryAccess().lookupOrThrow(MxtResourceKeys.PILL).getOrThrow(ResourceKey.create(MxtResourceKeys.PILL,Identifier.parse("cofire:"+pills[rank])));
        pill.set(MxtDataComponents.PILL,com.iafenvoy.mxt.data.item.PillComponent.ofPill(definition));
        pill.setCount(2);
        p.setItemInHand(MAIN_HAND,pill);
        p.setItemInHand(OFF_HAND,item.getDefaultInstance());
        CultivationService.addProgressForChain(p,a,10000,ctx);
        qi.set(a.value().resource(),costs[rank]);
        p.inventoryMenu.broadcastChanges();
        check(com.iafenvoy.mxt.runtime.item.PillService.check(p,pill).isEmpty(),"server ready "+pills[rank]);
    }
    private static void runScenario(Minecraft mc) {
        var p=mc.player;
        if(ticks%100==0) LOGGER.info("DOSE_WAIT stage={} screen={} hand={} using={}",stage,mc.screen,p.getMainHandItem(),p.isUsingItem());
        if(mc.screen!=null) return;
        switch(stage){
            case 0 -> {if(ticks<15)return; server(ClientSmokeProbe::prepare); advance();}
            case 1 -> {
                if(p.getMainHandItem().getCount()!=2 || p.getOffhandItem().isEmpty() || !p.getMainHandItem().has(MxtDataComponents.PILL))return;
                mc.options.keyUse.setDown(true);
                mc.gameMode.useItem(p,MAIN_HAND);
                advance();
            }
            case 2 -> {
                if(!p.isUsingItem() || p.getTicksUsingItem()<13)return;
                screenshot(mc,"hold-"+rank+".png");
                mc.options.keyUse.setDown(false);
                mc.gameMode.releaseUsingItem(p);
                advance();
            }
            case 3 -> {
                if(p.isUsingItem() || ticks<10)return;
                screenshot(mc,"stop-"+rank+".png");
                server(user->check(!user.isUsingItem() && user.getMainHandItem().getCount()==2 && !user.getOffhandItem().isEmpty()
                    && user.getData(SaturnAttachments.RESOURCE_HOLDER).get(aura(user).value().resource())>=costs[rank] && finishes==rank,"cancel intact "+pills[rank]+" hand="+user.getMainHandItem()+" off="+user.getOffhandItem()+" qi="+user.getData(SaturnAttachments.RESOURCE_HOLDER).get(aura(user).value().resource())));
                advance();
            }
            case 4 -> {mc.options.keyUse.setDown(true); mc.gameMode.useItem(p,MAIN_HAND); advance();}
            case 5 -> {
                if(p.getMainHandItem().getCount()!=1 || !p.getOffhandItem().isEmpty())return;
                mc.options.keyUse.setDown(false);
                server(user->{
                    var a=aura(user);
                    check(user.getMainHandItem().getCount()==1 && user.getOffhandItem().isEmpty(),"server consumed one "+pills[rank]);
                    check(user.getData(MxtAttachments.CULTIVATION).realmStage(a).is(Identifier.parse("cofire:"+targets[rank])),"server realm "+targets[rank]);
                    check(finishes==rank+1 && Math.abs(after-before+costs[rank]-refunds[rank])<0.001,"server refund "+refunds[rank]+" before="+before+" after="+after);
                });
                advance();
            }
            case 6 -> {
                var r=p.getData(MxtAttachments.CULTIVATION).realmStage(aura(p));
                if(ticks<10 || r==null || !r.is(Identifier.parse("cofire:"+targets[rank])))return;
                check(p.getMainHandItem().getCount()==1 && p.getOffhandItem().isEmpty(),"client realm and items "+targets[rank]);
                screenshot(mc,"dose-"+rank+".png");
                advance();
            }
            case 7 -> {if(SCREENSHOTS.get()>0)return; if(++rank==3)complete();else{stage=0;ticks=0;}}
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

    private static void click(Screen screen, double guiX, double guiY) {
        MouseButtonEvent event = new MouseButtonEvent(guiX, guiY, new MouseButtonInfo(0, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    private static void key(Screen screen, int keyCode, int modifiers) {
        screen.keyPressed(new KeyEvent(keyCode, 0, modifiers));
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

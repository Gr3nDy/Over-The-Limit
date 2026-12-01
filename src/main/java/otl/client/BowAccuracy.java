package otl.client;

import java.util.Locale;
import io.netty.channel.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.S2BPacketChangeGameState;
import net.minecraft.network.play.server.S45PacketTitle;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.entity.PlaySoundAtEntityEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

/** Session-only player-hit accuracy; the network observer always forwards the original packets. */
public final class BowAccuracy {
    /** Reset accuracy counters; part of the module's factory reset and toggle. */
    public static void resetAccuracy(){INSTANCE.reset();}
    /** Drop pending hit/kill feedback; part of the module's factory reset. */
    public static void clearFeedback(){INSTANCE.feedback.clear();}
    static final BowAccuracy INSTANCE=new BowAccuracy();
    private static final String HANDLER="otl_bow_accuracy";
    final Stats stats=new Stats();
    final Feedback feedback=new Feedback();
    final Display display=new Display();
    private Channel channel;
    private Object world;
    private boolean listening;
    private volatile boolean connectionDirty;
    static boolean observing(){UtilitySettings.load();return UtilitySettings.bowOptimizer&&(UtilitySettings.bowAccuracy||UtilitySettings.bowChargeBar||UtilitySettings.bowHitSound||UtilitySettings.bowKillSound||UtilitySettings.bowHitMarker)&&ServerScope.active();}
    static boolean bowLike(ItemStack held){return held!=null&&held.getItem() instanceof ItemBow;}
    /** PGM's crossbow is a named projectile item, not an ItemBow, but its bow shot still counts. */
    static boolean bowLike(ItemStack held,String name){
        return bowLike(held)||name!=null&&name.toLowerCase(Locale.ROOT).contains("crossbow");
    }

    enum Mode {
        ALWAYS("Always"),ON_HIT("On Hit"),HOLDING_BOW("Holding Bow"),ON_SHOOT("On Shoot");
        final String label;Mode(String label){this.label=label;}
    }

    static final class Feedback {
        private long hitUntil,killUntil,soundUntil;
        void hit(long now){hitUntil=now+250000000L;soundUntil=now+500000000L;}
        void kill(long now){killUntil=now+400000000L;}
        int color(long now){return now<killUntil?0xFFFF5555:now<hitUntil?0xFFFFFFFF:0;}
        boolean sound(long now){boolean pending=now<soundUntil;soundUntil=0;return pending;}
        void clear(){hitUntil=killUntil=soundUntil=0;}
    }

    static final class Display {
        private double from,target;
        private long changedAt,visibleUntil,heldUntil,hitShownAt,heldShownAt,shotUntil,shotShownAt;
        double value(double next,long now,boolean animate){
            double current=from+(target-from)*Math.max(0,Math.min(1,(now-changedAt)/400000000D));
            if(!animate){from=target=next;changedAt=now;return next;}
            if(next!=target){from=current;target=next;changedAt=now;}
            return from+(target-from)*Math.max(0,Math.min(1,(now-changedAt)/400000000D));
        }
        void hit(long now){if(visibleUntil==0||now>=visibleUntil)hitShownAt=now;visibleUntil=now+2000000000L+UtilitySettings.bowAccuracyFadeOut*10000000L;}
        void hold(long now){if(heldUntil==0||now>=heldUntil)heldShownAt=now;heldUntil=now+500000000L+UtilitySettings.bowAccuracyFadeOut*10000000L;}
        void shot(long now){shotShownAt=now;shotUntil=now+1000000000L+UtilitySettings.bowAccuracyFadeOut*10000000L;}
        float alpha(long now,Mode mode){
            if(mode==Mode.ALWAYS)return 1;
            long until=mode==Mode.HOLDING_BOW?heldUntil:mode==Mode.ON_SHOOT?shotUntil:visibleUntil;
            if(until==0||now>=until)return 0;
            long shownAt=mode==Mode.HOLDING_BOW?heldShownAt:mode==Mode.ON_SHOOT?shotShownAt:hitShownAt;
            float in=UtilitySettings.bowAccuracyFadeIn==0?1:Math.max(0,Math.min(1,(now-shownAt)/(UtilitySettings.bowAccuracyFadeIn*10000000F)));
            float out=UtilitySettings.bowAccuracyFadeOut==0?1:Math.max(0,Math.min(1,(until-now)/(UtilitySettings.bowAccuracyFadeOut*10000000F)));
            return Math.min(in,out);
        }
        void clear(){from=target=0;changedAt=visibleUntil=heldUntil=hitShownAt=heldShownAt=shotUntil=shotShownAt=0;}
    }
    static String percentage(double value,int decimals){return String.format(Locale.ROOT,"%."+Math.max(0,Math.min(2,decimals))+"f%%",value);}
    /** Minecraft starts a bow use at 72000 ticks and draws fully after twenty of them. */
    static float charge(int remaining){return Math.min(1,Math.max(0,72000-Math.max(0,Math.min(72000,remaining)))/20F);}
    static final class Stats {
        long shots,hits;
        volatile long generation;
        boolean ended;
        String map;
        void reset(){shots=hits=0;ended=false;generation++;}
        void clear(){map=null;reset();}
        void shot(){if(!ended&&shots<Long.MAX_VALUE)shots++;}
        void hit(){if(!ended&&hits<shots)hits++;}
        double accuracy(){return shots==0?0D:100D*hits/shots;}
        String percentage(int decimals){return BowAccuracy.percentage(accuracy(),decimals);}
        void notice(String formatted){
            if(ChatRules.playerMessage(formatted))return;
            // The welcome block's heading is wrapped in a rule of dashes rather than words, so it
            // names the map on a client in any language; the "Playing" line below only exists in
            // English, which would leave the stats running on across every match.
            String heading=TeamBar.welcomeHeading(formatted);
            if(heading!=null&&(!heading.equals(map)||ended)){map=heading;reset();}
            for(String line:ChatRules.plain(formatted).split("[\\r\\n]+")){
                String text=line.trim();
                if(MatchEnd.is(text)){
                    reset();ended=true;continue;
                }
                if(text.equalsIgnoreCase("The match has started!")||text.equalsIgnoreCase("Go!")){reset();continue;}
                // /map replies say "Playing X by Y" too, but they are not a new match: ignoring
                // them stops one hit after a lookup from showing a fresh 100%.
                if(text.startsWith("Playing ")&&!MapPreview.INSTANCE.commandReplyPending(text)){
                    String name=MapPreview.serverQuery(text);
                    if(name!=null&&(!name.equals(map)||ended)){map=name;reset();}
                }
            }
        }
    }
    void reset(){stats.clear();feedback.clear();display.clear();}
    private void notice(String formatted){
        long generation=stats.generation;stats.notice(formatted);
        if(stats.generation!=generation){feedback.clear();display.clear();}
    }
    private void hit(){
        if(stats.ended)return;
        stats.hit();long now=System.nanoTime();feedback.hit(now);display.hit(now);
    }
    private void sync(){
        Minecraft mc=MinecraftAccess.get();
        NetworkManager manager=mc.getNetHandler()==null?null:mc.getNetHandler().getNetworkManager();
        Channel next=observing()&&manager!=null?manager.channel():null;
        if(connectionDirty||world!=mc.theWorld||channel!=next){
            reset();world=mc.theWorld;connectionDirty=false;
        }
        if(channel==next)return;
        if(channel!=null&&channel.pipeline().get(HANDLER)!=null)channel.pipeline().remove(HANDLER);
        channel=next;listening=false;
        if(next==null)return;
        try{
            ChannelHandlerContext target=next.pipeline().context(manager);
            if(target==null)throw new IllegalStateException("Client packet handler not found");
            next.pipeline().addBefore(target.name(),HANDLER,new ChannelInboundHandlerAdapter(){
                @Override public void channelRead(ChannelHandlerContext ctx,Object packet){
                    try{
                        if(packet instanceof S2BPacketChangeGameState||packet instanceof S45PacketTitle){
                            long generation=stats.generation;
                            mc.addScheduledTask(()->{
                                if(channel!=ctx.channel()||stats.generation!=generation||!observing())return;
                                if(packet instanceof S2BPacketChangeGameState){
                                    if(((S2BPacketChangeGameState)packet).getGameState()==6)hit();
                                }else{
                                    S45PacketTitle title=(S45PacketTitle)packet;
                                    if(title.getMessage()!=null)notice(title.getMessage().getFormattedText());
                                }
                            });
                        }
                    }finally{ctx.fireChannelRead(packet);}
                }
            });
            listening=true;
        }catch(RuntimeException ex){System.err.println("OTL: Bow Accuracy unavailable: "+ex.getMessage());}
    }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;sync();
        Minecraft mc=MinecraftAccess.get();
        if(observing()&&mc.thePlayer!=null&&!mc.thePlayer.isDead&&bowLike(mc.thePlayer.getHeldItem(),mc.thePlayer.getHeldItem()==null?null:mc.thePlayer.getHeldItem().getDisplayName()))display.hold(System.nanoTime());
    }
    @SubscribeEvent public void connect(FMLNetworkEvent.ClientConnectedToServerEvent event){connectionDirty=true;}
    @SubscribeEvent public void disconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event){connectionDirty=true;}
    @SubscribeEvent public void unload(WorldEvent.Unload event){if(event.world.isRemote){reset();world=null;}}
    @SubscribeEvent public void load(WorldEvent.Load event){if(event.world.isRemote){reset();world=event.world;}}
    @SubscribeEvent(priority=EventPriority.LOWEST) public void shot(PlaySoundAtEntityEvent event){
        Minecraft mc=MinecraftAccess.get();
        if(!observing()||event.entity!=mc.thePlayer||mc.thePlayer==null||mc.thePlayer.isDead||!event.entity.worldObj.isRemote
            ||!"random.bow".equals(event.name)||!bowLike(mc.thePlayer.getHeldItem(),mc.thePlayer.getHeldItem()==null?null:mc.thePlayer.getHeldItem().getDisplayName()))return;
        sync();stats.shot();display.shot(System.nanoTime());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true) public void chat(ClientChatReceivedEvent event){
        if(event.type==2||!observing())return;
        sync();String text=event.message.getFormattedText();notice(text);
        if((UtilitySettings.bowHitMarker||UtilitySettings.bowKillSound)&&!stats.ended&&MinecraftAccess.get().thePlayer!=null){
            KillFeedRules.Death death=KillFeedRules.parse(text,KillFeedRules.clientLocale());
            if(death!=null&&death.ownKill(MinecraftAccess.get().thePlayer.getName())&&!death.suicide()&&KillConfirmRules.isBow(death)){
                if(UtilitySettings.bowHitMarker)feedback.kill(System.nanoTime());
                if(UtilitySettings.bowKillSound)MinecraftAccess.get().getSoundHandler().playSound(PositionedSoundRecord.create(new net.minecraft.util.ResourceLocation("note.pling"),1.4F));
            }
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void hitSound(PlaySoundEvent event){
        // The end of a match, by PGM's wither sound: the chat line that says so is translated, so
        // on a non-English client this is what closes the match's tally.
        if(MatchEnd.endedBySound(event)&&observing()){stats.reset();stats.ended=true;return;}
        if(!observing()||!UtilitySettings.bowHitSound||event.result==null||event.sound==null||!"random.successful_hit".equals(event.name))return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.thePlayer==null||mc.thePlayer.getDistanceSq(event.sound.getXPosF(),event.sound.getYPosF()-mc.thePlayer.getEyeHeight(),event.sound.getZPosF())>.25)return;
        if(!feedback.sound(System.nanoTime()))return;
        // Original COD-inspired tick using vanilla sounds, not copied game audio.
        event.result=PositionedSoundRecord.create(new net.minecraft.util.ResourceLocation("random.click"),1.8F);
        mc.getSoundHandler().playSound(new PositionedSoundRecord(new net.minecraft.util.ResourceLocation("note.hat"),.3F,1.6F,
            (float)mc.thePlayer.posX,(float)(mc.thePlayer.posY+mc.thePlayer.getEyeHeight()),(float)mc.thePlayer.posZ));
    }
    static String hudText(String percentage){return (UtilitySettings.bowAccuracyPrefix?"Bow Accuracy: ":"")+percentage;}
    static HudLayout.Rect bounds(){
        float scale=UtilitySettings.bowAccuracySize/100F;
        String widest=hudText(String.format(Locale.ROOT,"%."+UtilitySettings.bowAccuracyDecimals+"f%%",100D));
        return HudLayout.bounds(HudLayout.BOW,(int)Math.ceil((MinecraftAccess.get().fontRendererObj.getStringWidth(widest)+8)*scale),(int)Math.ceil(17*scale));
    }
    static void drawPreview(){INSTANCE.draw(true);}
    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post event){
        Minecraft mc=MinecraftAccess.get();
        if(!HudStage.due(event)||!observing()||mc.thePlayer==null||mc.currentScreen instanceof HudEditor||mc.gameSettings.hideGUI)return;
        if(UtilitySettings.bowAccuracy)draw(false);
        if(UtilitySettings.bowChargeBar)drawChargeBar(event.resolution.getScaledWidth(),event.resolution.getScaledHeight());
        if(UtilitySettings.bowHitMarker&&mc.gameSettings.thirdPersonView==0)drawMarker(event.resolution.getScaledWidth()/2F,event.resolution.getScaledHeight()/2F);
    }
    private void drawChargeBar(int width,int height){
        Minecraft mc=MinecraftAccess.get();ItemStack held=mc.thePlayer.getHeldItem();
        int remaining=mc.thePlayer.getItemInUseCount();
        if(held==null||remaining<=0||!bowLike(held,held.getDisplayName()))return;
        float value=charge(remaining);
        int x=width/2-10,y=height/2+9;
        int fill=value>=1F?19:(int)(value*19);
        // A thin track and one-pixel fill, like the vanilla item durability bar.
        Gui.drawRect(x-1,y-1,x+20,y+2,0x99000000);
        if(fill>0)Gui.drawRect(x,y,x+fill,y+1,value>=1F?0xFF80FF20:0xFFE4E4E4);
    }
    private void drawMarker(float x,float y){
        int color=feedback.color(System.nanoTime());if(color==0)return;
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(x,y,0);float scale=UtilitySettings.bowHitMarkerSize/100F;GlStateManager.scale(scale,scale,1);
            for(int sx:new int[]{-1,1})for(int sy:new int[]{-1,1})for(int step=3;step<8;step++){
                int px=sx>0?step:-step-1,py=sy>0?step:-step-1;
                Gui.drawRect(px,py,px+1,py+1,color);
            }
        }finally{GlStateManager.popMatrix();GlStateManager.color(1,1,1,1);}
    }
    private void draw(boolean preview){
        Minecraft mc=MinecraftAccess.get();HudLayout.Rect box=bounds();float scale=UtilitySettings.bowAccuracySize/100F;
        long now=System.nanoTime();
        double value=preview?66.6666667:display.value(stats.accuracy(),now,UtilitySettings.bowAccuracyAnimate);
        float visibility=preview?1:display.alpha(now,UtilitySettings.bowAccuracyMode);
        int textAlpha=(int)(255*visibility);if(textAlpha<4)return;
        String percent=preview||stats.shots>0?percentage(value,UtilitySettings.bowAccuracyDecimals):"--%";
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(box.x,box.y,0);GlStateManager.scale(scale,scale,1);
            int alpha=(int)(UtilitySettings.bowAccuracyOpacity*255/100*visibility);
            if(alpha>0)Gui.drawRect(0,0,(int)Math.ceil(box.w/scale),17,alpha<<24);
            mc.fontRendererObj.drawStringWithShadow(hudText(percent),4,4,preview&&!(UtilitySettings.bowOptimizer&&UtilitySettings.bowAccuracy)?0x73888888:textAlpha<<24|0xFFFFFF);
        }finally{GlStateManager.popMatrix();GlStateManager.color(1,1,1,1);}
    }
    // shortcut: counts vanilla server-confirmed player hits, not mobs or servers that omit the arrow-hit signal.
}

package otl.client;

import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Event subtitles: PGM broadcasts every objective pickup and capture in chat, where a busy
 * fight buries them. The same lines are redrawn as a small action-bar subtitle instead,
 * colours and all, in any gamemode that has pickups or captures (wools, flags, footballs).
 * Only exact broadcast shapes match, so player chat and replies never turn into subtitles.
 */
final class EventSubtitles {
    static final EventSubtitles INSTANCE=new EventSubtitles();
    /** How long a subtitle stays up, in nanoseconds: about two and a half seconds. */
    private static final long SHOW=2500000000L;
    /** The subtitle box: one text line tall, as wide as the broadcast (never narrower than WIDTH). */
    static final int WIDTH=220,HEIGHT=12;
    private static final String PREVIEW="\u00a79(Blue) \u00a7aLime Wool\u00a7f was picked up by \u00a7eyatty95\u00a7f for \u00a79Blue";
    private static final String PLAYER="[A-Za-z0-9_]{1,16}";
    private static final String TEAM="(?:[A-Za-z]+ ){0,3}";
    private static final String OBJECTIVE="(?:Wool|Flag|Football)";
    private static final String SUFFIX="(?: for [A-Za-z]+(?: team)?)?!?";
    // PGM's two broadcast shapes: "<player> picked up the Blue Wool!" and
    // "(Blue) Lime Wool was picked up by yatty95 for Blue". Anchored so ordinary chat cannot match.
    private static final Pattern PICKUP_ACTIVE=Pattern.compile(
        "^"+PLAYER+" picked up (?:the )?"+TEAM+OBJECTIVE+SUFFIX+"$",Pattern.CASE_INSENSITIVE);
    private static final Pattern PICKUP_PASSIVE=Pattern.compile(
        "^(?:\\([A-Za-z ]{1,16}\\)\\s*)?"+TEAM+OBJECTIVE+" was picked up by "+PLAYER+SUFFIX+"$",Pattern.CASE_INSENSITIVE);
    private static final Pattern CAPTURE_ACTIVE=Pattern.compile(
        "^"+PLAYER+" captured (?:the )?"+TEAM+OBJECTIVE+SUFFIX+"$",Pattern.CASE_INSENSITIVE);
    private static final Pattern CAPTURE_PASSIVE=Pattern.compile(
        "^(?:\\([A-Za-z ]{1,16}\\)\\s*)?"+TEAM+OBJECTIVE+" was captured by "+PLAYER+SUFFIX+"$",Pattern.CASE_INSENSITIVE);
    private static String text;
    private static long shownAt;
    private EventSubtitles(){}

    /** 1 for a pickup broadcast, 2 for a capture, 0 for anything else (including player chat). */
    static int eventKind(String plain){
        if(plain==null)return 0;
        String line=plain.trim();
        if(line.isEmpty()||line.length()>160)return 0;
        if(CAPTURE_ACTIVE.matcher(line).matches()||CAPTURE_PASSIVE.matcher(line).matches())return 2;
        if(PICKUP_ACTIVE.matcher(line).matches()||PICKUP_PASSIVE.matcher(line).matches())return 1;
        return 0;
    }

    static HudLayout.Rect bounds(){
        Minecraft mc=MinecraftAccess.get();
        int w=WIDTH;
        if(mc!=null&&mc.fontRendererObj!=null)w=Math.max(WIDTH,mc.fontRendererObj.getStringWidth(text!=null?text:PREVIEW)+8);
        return HudLayout.bounds(HudLayout.SUBTITLES,w,HEIGHT);
    }

    @SubscribeEvent public void chat(ClientChatReceivedEvent event){
        if(!UtilitySettings.subtitles||event.type==2)return;
        String formatted=event.message.getFormattedText();
        // Player lines are chat, never a broadcast, even when they quote one.
        if(ChatRules.playerMessage(formatted))return;
        String plain=ChatRules.plain(formatted).trim();
        int kind=eventKind(plain);
        if(kind==1&&!UtilitySettings.subtitlePickup)return;
        if(kind==2&&!UtilitySettings.subtitleCapture)return;
        if(kind==0)return;
        text=formatted.trim();shownAt=System.nanoTime();
        // The subtitle carries the line now; cancelling keeps it out of chat and the Reliable Chat tabs.
        if(UtilitySettings.subtitleHideChat)event.setCanceled(true);
    }

    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post event){
        if(!HudStage.due(event)||text==null)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.thePlayer==null||mc.theWorld==null||mc.gameSettings.hideGUI||mc.currentScreen instanceof HudEditor)return;
        if(System.nanoTime()-shownAt>=SHOW){text=null;return;}
        drawLine(text);
    }

    /** The broadcast copied 1:1, colours included, centred in its box at action-bar size. */
    private static void drawLine(String formatted){
        Minecraft mc=MinecraftAccess.get();
        HudLayout.Rect r=bounds();
        String line=mc.fontRendererObj.trimStringToWidth(formatted,r.w-4);
        int x=r.x+(r.w-mc.fontRendererObj.getStringWidth(line))/2;
        boolean blend=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_BLEND);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            mc.fontRendererObj.drawStringWithShadow(line,x,r.y+2,0xFFFFFFFF);
        }finally{
            GlStateManager.popMatrix();
            if(blend)GlStateManager.enableBlend();else GlStateManager.disableBlend();
            GlStateManager.color(1F,1F,1F,1F);
        }
    }

    /** A sample broadcast in PGM's own colours, so the editor box shows what live subtitles look like. */
    static void drawPreview(){
        drawLine(PREVIEW);
    }

    @SubscribeEvent public void unload(WorldEvent.Unload event){
        if(event.world.isRemote)text=null;
    }
}

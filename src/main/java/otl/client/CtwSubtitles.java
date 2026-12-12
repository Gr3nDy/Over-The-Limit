package otl.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Capture the wool: PGM broadcasts every pickup and capture in chat, where a busy fight buries
 * them. The same lines are redrawn as a small action-bar subtitle instead, colours and all,
 * so a steal or a capture is impossible to miss.
 */
final class CtwSubtitles {
    static final CtwSubtitles INSTANCE=new CtwSubtitles();
    /** How long a subtitle stays up, in nanoseconds: about two and a half seconds. */
    private static final long SHOW=2500000000L;
    /** The subtitle box: one text line tall, as wide as the broadcast (never narrower than WIDTH). */
    static final int WIDTH=220,HEIGHT=12;
    private static final String PREVIEW="\u00a79(Blue) \u00a7aLime Wool\u00a7f was picked up by \u00a7eyatty95\u00a7f for \u00a79Blue";
    private static String text;
    private static long shownAt;
    private CtwSubtitles(){}

    /** 1 for a pickup broadcast, 2 for a capture, 0 for anything else. */
    static int eventKind(String plain){
        if(plain==null||!plain.toLowerCase(Locale.ROOT).contains("wool"))return 0;
        String line=plain.toLowerCase(Locale.ROOT);
        if(line.contains("picked up"))return 1;
        if(line.contains("captured")||line.contains("capture"))return 2;
        return 0;
    }

    static HudLayout.Rect bounds(){
        Minecraft mc=MinecraftAccess.get();
        int w=WIDTH;
        if(mc!=null&&mc.fontRendererObj!=null)w=Math.max(WIDTH,mc.fontRendererObj.getStringWidth(text!=null?text:PREVIEW)+8);
        return HudLayout.bounds(HudLayout.CTW,w,HEIGHT);
    }

    @SubscribeEvent public void chat(ClientChatReceivedEvent event){
        if(!UtilitySettings.ctw||event.type==2)return;
        String formatted=event.message.getFormattedText();
        if(ChatRules.playerMessage(formatted))return;
        String plain=ChatRules.plain(formatted).trim();
        int kind=eventKind(plain);
        if(kind==1&&!UtilitySettings.ctwPickupSubtitle)return;
        if(kind==2&&!UtilitySettings.ctwCaptureSubtitle)return;
        if(kind==0)return;
        text=formatted.trim();shownAt=System.nanoTime();
        // The subtitle carries the line now; cancelling keeps it out of chat and the Reliable Chat tabs.
        if(UtilitySettings.ctwHideChat)event.setCanceled(true);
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

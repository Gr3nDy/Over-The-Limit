package otl.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.EnumDyeColor;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Capture the wool: PGM broadcasts every pickup and capture in chat, where a busy fight buries
 * them. The same lines are redrawn as a centre-screen subtitle instead, tinted with the wool's
 * colour, so a steal or a capture is impossible to miss.
 */
final class CtwSubtitles {
    static final CtwSubtitles INSTANCE=new CtwSubtitles();
    /** How long a subtitle stays up, in nanoseconds: about two and a half seconds. */
    private static final long SHOW=2500000000L;
    private static String text;
    private static int tint=0xFFFFFF;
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

    /** The wool's colour from its name in the line ("light blue wool"), white when unnamed. */
    static int woolTint(String plain){
        if(plain==null)return 0xFFFFFF;
        String line=plain.toLowerCase(Locale.ROOT);
        for(EnumDyeColor dye:EnumDyeColor.values()){
            String name=dyeName(dye);
            if(name!=null&&line.contains(name+" wool"))return dye.getMapColor().colorValue;
        }
        return 0xFFFFFF;
    }

    private static String dyeName(EnumDyeColor dye){
        switch(dye){
            case WHITE:return "white";
            case ORANGE:return "orange";
            case MAGENTA:return "magenta";
            case LIGHT_BLUE:return "light blue";
            case YELLOW:return "yellow";
            case LIME:return "lime";
            case PINK:return "pink";
            case GRAY:return "gray";
            case SILVER:return "light gray";
            case CYAN:return "cyan";
            case PURPLE:return "purple";
            case BLUE:return "blue";
            case BROWN:return "brown";
            case GREEN:return "green";
            case RED:return "red";
            case BLACK:return "black";
            default:return null;
        }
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
        text=plain;tint=woolTint(plain);shownAt=System.nanoTime();
        // The subtitle carries the line now; cancelling keeps it out of chat and the Reliable Chat tabs.
        if(UtilitySettings.ctwHideChat)event.setCanceled(true);
    }

    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post event){
        if(!HudStage.due(event)||text==null)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.thePlayer==null||mc.theWorld==null||mc.gameSettings.hideGUI||mc.currentScreen instanceof HudEditor)return;
        long age=System.nanoTime()-shownAt;
        if(age>=SHOW){text=null;return;}
        float alpha=Math.min(1F,age/250000000F)*Math.min(1F,(SHOW-age)/600000000F);
        if(alpha<=0.02F)return;
        ScaledResolution scale=new ScaledResolution(mc);
        String line=mc.fontRendererObj.trimStringToWidth(text,scale.getScaledWidth()/2);
        int width=mc.fontRendererObj.getStringWidth(line);
        int x=(scale.getScaledWidth()-width*2)/2,y=scale.getScaledHeight()/2-46;
        int colour=((int)(alpha*255)<<24)|(tint&0xFFFFFF);
        boolean blend=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_BLEND);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(x,y,0);GlStateManager.scale(2F,2F,1F);
            GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            mc.fontRendererObj.drawStringWithShadow(line,0,0,colour);
        }finally{
            GlStateManager.popMatrix();
            if(blend)GlStateManager.enableBlend();else GlStateManager.disableBlend();
            GlStateManager.color(1F,1F,1F,1F);
        }
    }

    @SubscribeEvent public void unload(WorldEvent.Unload event){
        if(event.world.isRemote)text=null;
    }
}

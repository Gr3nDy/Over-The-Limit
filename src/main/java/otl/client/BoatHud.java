package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/**
 * Boat HUD: in 1.8.9 a placed boat always leaves facing northwest, so knowing when *you* face
 * northwest is what lining one up takes. The boat icon sits at full strength only inside the
 * northwest sector of the compass and rests at the chosen dim opacity everywhere else. It can
 * also be limited to while a boat is in hand or while riding one.
 */
final class BoatHud {
    static final BoatHud INSTANCE=new BoatHud();
    /** Northwest's centre yaw once normalised to 0..360 (0 south, 90 west, 180 north). */
    static final float NORTHWEST=135F;
    /** Half of the northwest compass sector: 22.5 degrees each side of its centre. */
    static final float SECTOR=22.5F;
    static final int SIZE=32;
    private BoatHud(){}

    static boolean facingNorthWest(float yaw){
        float normalised=((yaw%360F)+360F)%360F;
        float distance=Math.abs(normalised-NORTHWEST);
        distance=Math.min(distance,360F-distance);
        return distance<=SECTOR;
    }

    /** Icon alpha for a yaw: full strength facing northwest, the dim setting everywhere else. */
    static float opacity(float yaw,int dimPercent){
        return facingNorthWest(yaw)?1F:Math.max(0,Math.min(100,dimPercent))/100F;
    }

    /** Where northwest sits relative to a facing: 0 straight ahead, negative to the left. */
    static float arrowAngle(float yaw){
        float normalised=((yaw%360F)+360F)%360F;
        float rel=NORTHWEST-normalised;
        return ((rel+540F)%360F)-180F;
    }

    /**
     * Whether the icon shows at all: with neither gate on it always does; with gates on, holding
     * a boat or riding one (either one, when both are on) is enough.
     */
    static boolean shown(boolean holding,boolean riding,boolean holdingOnly,boolean ridingOnly){
        if(!holdingOnly&&!ridingOnly)return true;
        return holdingOnly&&holding||ridingOnly&&riding;
    }

    static HudLayout.Rect bounds(){
        return HudLayout.bounds(HudLayout.BOAT,iconSize(),iconSize());
    }

    /** Icon edge in pixels at the chosen size percent (100 by default). */
    static int iconSize(){
        return Math.max(8,(int)Math.round(SIZE*UtilitySettings.boatHudSize/100f));
    }

    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post event){
        if(!UtilitySettings.boatHud||!HudStage.due(event))return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.thePlayer==null||mc.theWorld==null||mc.gameSettings.hideGUI||mc.currentScreen instanceof HudEditor)return;
        ItemStack held=mc.thePlayer.getHeldItem();
        boolean holding=held!=null&&held.getItem()==Items.boat;
        boolean riding=mc.thePlayer.ridingEntity instanceof EntityBoat;
        if(!shown(holding,riding,UtilitySettings.boatHudHoldingOnly,UtilitySettings.boatHudRidingOnly))return;
        float yaw=mc.thePlayer.prevRotationYaw+MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw-mc.thePlayer.prevRotationYaw)*event.partialTicks;
        float alpha=opacity(yaw,UtilitySettings.boatHudOpacity);
        if(alpha<=0F)return;
        HudLayout.Rect r=bounds();
        drawAt(r.x,r.y,alpha,yaw);
    }

    private static void drawAt(int x,int y,float alpha,float yaw){
        Minecraft mc=MinecraftAccess.get();
        int size=iconSize();
        float f=size/(float)SIZE;
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),alphaTest=GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        GlStateManager.pushMatrix();
        try{
            mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
            GlStateManager.enableTexture2D();GlStateManager.disableAlpha();
            GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            GlStateManager.color(1F,1F,1F,alpha);
            SPRITES.drawTexturedModalRect(x,y,mc.getRenderItem().getItemModelMesher().getItemModel(new ItemStack(Items.boat)).getParticleTexture(),size,size);
            // The arrow sits on the icon pointing at northwest; already facing that way needs none.
            if(UtilitySettings.boatHudArrow&&!facingNorthWest(yaw)){
                GlStateManager.pushMatrix();
                GlStateManager.translate(x+size/2f,y+size/2f,0);
                GlStateManager.rotate(arrowAngle(yaw),0,0,1);
                GlStateManager.disableTexture2D();
                GlStateManager.color(1F,0.75F,0.41F,alpha);
                GL11.glBegin(GL11.GL_TRIANGLES);
                GL11.glVertex2d(-5*f,-9*f);GL11.glVertex2d(5*f,-9*f);GL11.glVertex2d(0,-15*f);
                GL11.glEnd();
                net.minecraft.client.gui.Gui.drawRect((int)Math.round(-1*f),(int)Math.round(-9*f),Math.max(1,(int)Math.round(1*f)),(int)Math.round(5*f),((int)(alpha*255F)<<24)|0xFFC168);
                GlStateManager.popMatrix();
                GlStateManager.color(1F,1F,1F,alpha);
            }
        }finally{
            GlStateManager.popMatrix();
            if(alphaTest)GlStateManager.enableAlpha();else GlStateManager.disableAlpha();
            if(blend)GlStateManager.enableBlend();else GlStateManager.disableBlend();
            GlStateManager.color(1F,1F,1F,1F);
        }
    }

    /** The editor preview ignores the holding/riding gates so the icon is always there to drag. */
    static void drawPreview(){
        Minecraft mc=MinecraftAccess.get();
        if(mc==null||mc.thePlayer==null)return;
        HudLayout.Rect r=bounds();
        drawAt(r.x,r.y,opacity(mc.thePlayer.rotationYaw,UtilitySettings.boatHudOpacity),mc.thePlayer.rotationYaw);
    }

    private static final net.minecraft.client.gui.Gui SPRITES=new net.minecraft.client.gui.Gui();
}

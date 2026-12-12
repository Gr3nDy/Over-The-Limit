package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/**
 * Boat HUD: in 1.8.9 a placed boat always leaves facing northwest, so knowing when *you* face
 * northwest is what lining one up takes. The boat icon sits at full strength only inside the
 * northwest sector of the compass and rests at the chosen dim opacity everywhere else.
 */
final class BoatHud {
    static final BoatHud INSTANCE=new BoatHud();
    /** Northwest's centre yaw once normalised to 0..360 (0 south, 90 west, 180 north). */
    static final float NORTHWEST=135F;
    /** Half of the northwest compass sector: 22.5 degrees each side of its centre. */
    static final float SECTOR=22.5F;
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

    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post event){
        if(!UtilitySettings.boatHud||!HudStage.due(event))return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.thePlayer==null||mc.theWorld==null||mc.gameSettings.hideGUI||mc.currentScreen instanceof HudEditor)return;
        float yaw=mc.thePlayer.prevRotationYaw+MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw-mc.thePlayer.prevRotationYaw)*event.partialTicks;
        float alpha=opacity(yaw,UtilitySettings.boatHudOpacity);
        if(alpha<=0F)return;
        int x=6,y=6,size=32;
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),alphaTest=GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        GlStateManager.pushMatrix();
        try{
            mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
            GlStateManager.enableTexture2D();GlStateManager.disableAlpha();
            GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            GlStateManager.color(1F,1F,1F,alpha);
            SPRITES.drawTexturedModalRect(x,y,mc.getRenderItem().getItemModelMesher().getItemModel(new ItemStack(Items.boat)).getParticleTexture(),size,size);
        }finally{
            GlStateManager.popMatrix();
            if(alphaTest)GlStateManager.enableAlpha();else GlStateManager.disableAlpha();
            if(blend)GlStateManager.enableBlend();else GlStateManager.disableBlend();
            GlStateManager.color(1F,1F,1F,1F);
        }
    }
    private static final net.minecraft.client.gui.Gui SPRITES=new net.minecraft.client.gui.Gui();
}

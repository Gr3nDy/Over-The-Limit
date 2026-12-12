package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/**
 * Capture the flag: PGM hands the carried flag to the player as a banner in their hand, so the
 * holder is whoever is holding one. A bobbing arrow in the flag's own colour sits over them and
 * draws through walls, which is the whole point of an indicator.
 */
final class CtfFlags {
    static final CtfFlags INSTANCE=new CtfFlags();
    private CtfFlags(){}

    /** The flag banner's dye colour, white when the metadata is not a dye. */
    static int bannerColor(int meta){
        if(meta<0||meta>15)return 0xFFFFFF;
        return EnumDyeColor.byDyeDamage(meta).getMapColor().colorValue;
    }

    static boolean flagItem(ItemStack stack){
        return stack!=null&&stack.getItem()==Items.banner;
    }

    @SubscribeEvent public void render(RenderWorldLastEvent event){
        if(!UtilitySettings.ctf||!UtilitySettings.ctfCarrierMarker||FaceDoll.preview)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.theWorld==null||mc.getRenderViewEntity()==null)return;
        float partial=event.partialTicks;
        Entity camera=mc.getRenderViewEntity();
        double cx=lerp(camera.lastTickPosX,camera.posX,partial);
        double cy=lerp(camera.lastTickPosY,camera.posY,partial);
        double cz=lerp(camera.lastTickPosZ,camera.posZ,partial);
        for(EntityPlayer player:mc.theWorld.playerEntities){
            if(player==mc.thePlayer)continue;
            ItemStack held=player.getHeldItem();
            if(!flagItem(held))continue;
            draw(mc,player,
                lerp(player.lastTickPosX,player.posX,partial)-cx,
                lerp(player.lastTickPosY,player.posY,partial)-cy,
                lerp(player.lastTickPosZ,player.posZ,partial)-cz,
                bannerColor(held.getMetadata()),partial);
        }
    }

    private static double lerp(double last,double now,float partial){
        return last+(now-last)*partial;
    }

    private static void draw(Minecraft mc,EntityPlayer player,double x,double y,double z,int rgb,float partial){
        RenderManager view=mc.getRenderManager();
        // Two hops per second: enough to catch the eye without becoming noise.
        float bob=(float)Math.sin((player.ticksExisted+partial)*0.2F)*0.12F;
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull=GL11.glIsEnabled(GL11.GL_CULL_FACE),texture=GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean lighting=GL11.glIsEnabled(GL11.GL_LIGHTING),alpha=GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean mask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int src=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),dst=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcA=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),dstA=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(x,y+player.height+0.55+bob,z);
            GlStateManager.rotate(-view.playerViewY,0,1,0);
            GlStateManager.rotate(view.playerViewX*(mc.gameSettings.thirdPersonView==2?-1:1),1,0,0);
            GlStateManager.disableTexture2D();GlStateManager.disableLighting();GlStateManager.disableCull();
            GlStateManager.disableAlpha();GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            // Through walls: a carrier is exactly what you cannot see behind cover.
            GlStateManager.disableDepth();GlStateManager.depthMask(false);
            GlStateManager.color((rgb>>16&255)/255F,(rgb>>8&255)/255F,(rgb&255)/255F,0.9F);
            GL11.glBegin(GL11.GL_TRIANGLES);
            GL11.glVertex3d(-0.18,0.08,0);
            GL11.glVertex3d(0.18,0.08,0);
            GL11.glVertex3d(0,-0.16,0);
            GL11.glEnd();
        }finally{
            GlStateManager.popMatrix();GlStateManager.depthMask(mask);
            if(texture)GlStateManager.enableTexture2D();else GlStateManager.disableTexture2D();
            if(lighting)GlStateManager.enableLighting();else GlStateManager.disableLighting();
            if(cull)GlStateManager.enableCull();else GlStateManager.disableCull();
            if(alpha)GlStateManager.enableAlpha();else GlStateManager.disableAlpha();
            if(blend)GlStateManager.enableBlend();else GlStateManager.disableBlend();
            if(depth)GlStateManager.enableDepth();else GlStateManager.disableDepth();
            GlStateManager.tryBlendFuncSeparate(src,dst,srcA,dstA);
            GlStateManager.color(1F,1F,1F,1F);
        }
    }
}

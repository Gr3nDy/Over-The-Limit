package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/**
 * Capture the flag: PGM wears a carried flag as the helmet (some maps hand it over in the hand),
 * and a flag that was dropped lies on the ground as a banner item, so both states are visible
 * client-side. A bobbing arrow in the flag's own colour marks them, depth-tested like the
 * world itself.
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
        if(FaceDoll.preview)return;
        boolean ctf=UtilitySettings.ctf,touchdown=Touchdown.active();
        boolean carriers=ctf&&UtilitySettings.ctfCarrierMarker;
        boolean loose=ctf&&UtilitySettings.ctfLooseFlagMarker;
        boolean ctfBeam=ctf&&UtilitySettings.ctfBeam&&!touchdown;
        boolean tdBeam=touchdown&&UtilitySettings.touchdownBeam;
        if(!carriers&&!loose&&!ctfBeam&&!tdBeam)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.theWorld==null||mc.getRenderViewEntity()==null)return;
        float partial=event.partialTicks;
        Entity camera=mc.getRenderViewEntity();
        double cx=lerp(camera.lastTickPosX,camera.posX,partial);
        double cy=lerp(camera.lastTickPosY,camera.posY,partial);
        double cz=lerp(camera.lastTickPosZ,camera.posZ,partial);
        if(carriers||ctfBeam||tdBeam)for(EntityPlayer player:mc.theWorld.playerEntities){
            if(player==mc.thePlayer)continue;
            // PGM wears the carried flag as the helmet; some maps hand it over in the hand instead.
            ItemStack head=player.getEquipmentInSlot(4);
            boolean headFlag=flagItem(head);
            ItemStack held=player.getHeldItem();
            ItemStack flag=headFlag?head:held;
            if(!flagItem(flag))continue;
            double px=lerp(player.lastTickPosX,player.posX,partial),py=lerp(player.lastTickPosY,player.posY,partial),pz=lerp(player.lastTickPosZ,player.posZ,partial);
            int rgb=bannerColor(flag.getMetadata());
            if(carriers)arrow(mc,px-cx,py-cy+player.height+0.55,pz-cz,rgb,(player.ticksExisted+partial)*0.2F);
            // The beam only marks a flag actually worn on the head, in the carrier's nametag colour.
            if(headFlag&&(ctfBeam||tdBeam)){
                double dx=mc.thePlayer.posX-px,dy=mc.thePlayer.posY-py,dz=mc.thePlayer.posZ-pz;
                // Run the beam all the way up to the world height limit instead of stopping mid-air.
                double top=Math.max(py+1,mc.theWorld.getHeight());
                DtmMonuments.beam(new double[]{px-0.25,py,pz-0.25,px+0.25,top,pz+0.25},cx,cy,cz,nameColor(mc,player),
                    DtmMonuments.arrowAlpha(Math.sqrt(dx*dx+dy*dy+dz*dz)));
            }
        }
        // A dropped flag lies on the ground as a banner item. On a Touchdown map every dropped
        // banner is the Football or a post flag, which belongs to that module instead.
        if(loose&&!touchdown)for(Object o:mc.theWorld.loadedEntityList){
            if(!(o instanceof EntityItem))continue;
            ItemStack stack=((EntityItem)o).getEntityItem();
            if(!flagItem(stack))continue;
            Entity item=(EntityItem)o;
            double ix=lerp(item.lastTickPosX,item.posX,partial),iy=lerp(item.lastTickPosY,item.posY,partial),iz=lerp(item.lastTickPosZ,item.posZ,partial);
            int rgb=bannerColor(stack.getMetadata());
            arrow(mc,ix-cx,iy-cy+0.9,iz-cz,rgb,(item.ticksExisted+partial)*0.2F);
        }
    }

    /** The colour of a player's nametag, the same source the bow trail uses. */
    static int nameColor(Minecraft mc,EntityPlayer player){
        String formatted=player.getDisplayName()==null?player.getName():player.getDisplayName().getFormattedText();
        char code=BallTrail.nameColorCode(formatted,player.getName());
        return code=='r'?0xFFFFFF:mc.fontRendererObj.getColorCode(code);
    }

    private static double lerp(double last,double now,float partial){
        return last+(now-last)*partial;
    }

    /** One downward arrow at x/y/z; the phase comes from the entity's age so every arrow bobs on its own. Shared by CTF and DTM. */
    static void arrow(Minecraft mc,double x,double y,double z,int rgb,float phase){arrow(mc,x,y,z,rgb,phase,0.9F);}

    static void arrow(Minecraft mc,double x,double y,double z,int rgb,float phase,float opacity){
        RenderManager view=mc.getRenderManager();
        // Two hops per second: enough to catch the eye without becoming noise.
        float bob=(float)Math.sin(phase)*0.12F;
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull=GL11.glIsEnabled(GL11.GL_CULL_FACE),texture=GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean lighting=GL11.glIsEnabled(GL11.GL_LIGHTING),alpha=GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean mask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int src=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),dst=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcA=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),dstA=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(x,y+bob,z);
            GlStateManager.rotate(-view.playerViewY,0,1,0);
            GlStateManager.rotate(view.playerViewX*(mc.gameSettings.thirdPersonView==2?-1:1),1,0,0);
            GlStateManager.disableTexture2D();GlStateManager.disableLighting();GlStateManager.disableCull();
            GlStateManager.disableAlpha();GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            // Depth-tested: terrain between the player and the target hides the arrow.
            GlStateManager.enableDepth();GlStateManager.depthMask(false);
            GlStateManager.color((rgb>>16&255)/255F,(rgb>>8&255)/255F,(rgb&255)/255F,opacity);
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

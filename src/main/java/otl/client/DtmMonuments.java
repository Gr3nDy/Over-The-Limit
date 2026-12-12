package otl.client;

import java.util.ArrayList;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/**
 * Destroy the monument: the blocks that have to come down are the map's monument blocks, read
 * from its XML like the region borders. Each one gets the CTF-style bobbing arrow centred over
 * it (the middle of a 2x2 included) and, optionally, an outline box in the picked colour. Both
 * draw through walls, and a block that is gone stops being marked.
 */
final class DtmMonuments {
    static final DtmMonuments INSTANCE=new DtmMonuments();
    private DtmMonuments(){}

    /** Centre of a box in the MapInfo format {minx,miny,minz,maxx,maxy,maxz} with exclusive max. */
    static double[] center(double[] box){
        return new double[]{(box[0]+box[3])/2D,(box[1]+box[4])/2D,(box[2]+box[5])/2D};
    }

    /** The actual blocks still standing inside a monument region; a huge region falls back to its box. */
    static java.util.List<int[]> blocks(Minecraft mc,double[] box){
        java.util.List<int[]> cells=new ArrayList<>();
        if(mc==null||mc.theWorld==null)return cells;
        int x0=(int)Math.floor(box[0]),y0=(int)Math.floor(box[1]),z0=(int)Math.floor(box[2]);
        int x1=(int)Math.ceil(box[3])-1,y1=(int)Math.ceil(box[4])-1,z1=(int)Math.ceil(box[5])-1;
        long volume=(long)(x1-x0+1)*(y1-y0+1)*(z1-z0+1);
        if(volume>8192){
            cells.add(new int[]{x0,y0,z0,x1-x0+1,y1-y0+1,z1-z0+1});
            return cells;
        }
        for(int x=x0;x<=x1;x++)for(int y=y0;y<=y1;y++)for(int z=z0;z<=z1;z++)
            if(block(mc,x,y,z)!=Blocks.air)cells.add(new int[]{x,y,z,1,1,1});
        return cells;
    }

    /** Bounds of the blocks themselves (exclusive max), so the arrow centres on them, not the region. */
    static double[] blockBounds(java.util.List<int[]> cells){
        double[] bounds={Double.MAX_VALUE,Double.MAX_VALUE,Double.MAX_VALUE,-Double.MAX_VALUE,-Double.MAX_VALUE,-Double.MAX_VALUE};
        for(int[] c:cells){
            bounds[0]=Math.min(bounds[0],c[0]);bounds[1]=Math.min(bounds[1],c[1]);bounds[2]=Math.min(bounds[2],c[2]);
            bounds[3]=Math.max(bounds[3],c[0]+c[3]);bounds[4]=Math.max(bounds[4],c[1]+c[4]);bounds[5]=Math.max(bounds[5],c[2]+c[5]);
        }
        return bounds;
    }

    private static Block block(Minecraft mc,int x,int y,int z){
        return mc.theWorld.getBlockState(new BlockPos(x,y,z)).getBlock();
    }

    @SubscribeEvent public void render(RenderWorldLastEvent event){
        if(!UtilitySettings.dtm||(!UtilitySettings.dtmArrow&&!UtilitySettings.dtmOutline)||FaceDoll.preview)return;
        MapInfo map=Regions.currentMap();
        // Having parsed monument boxes is the gate: gamemode labels vary (dtm, dtc, dtcm, none).
        if(map==null||map.monuments.isEmpty())return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.theWorld==null||mc.getRenderViewEntity()==null)return;
        float partial=event.partialTicks;
        Entity camera=mc.getRenderViewEntity();
        double cx=lerpm(camera.lastTickPosX,camera.posX,partial);
        double cy=lerpm(camera.lastTickPosY,camera.posY,partial);
        double cz=lerpm(camera.lastTickPosZ,camera.posZ,partial);
        int rgb=UtilitySettings.dtmOutlineColor&0xFFFFFF;
        java.util.List<int[]> outlined=new ArrayList<>();
        for(double[] box:map.monuments){
            java.util.List<int[]> cells=blocks(mc,box);
            if(cells.isEmpty())continue;
            outlined.addAll(cells);
            if(UtilitySettings.dtmArrow){
                double[] bounds=blockBounds(cells);
                double[] c=center(bounds);
                CtfFlags.arrow(mc,c[0]-cx,bounds[4]+0.55-cy,c[2]-cz,rgb,(mc.thePlayer.ticksExisted+partial)*0.2F);
            }
        }
        if(UtilitySettings.dtmOutline&&!outlined.isEmpty())outline(outlined,cx,cy,cz,rgb);
    }

    private static double lerpm(double last,double now,float partial){
        return last+(now-last)*partial;
    }

    /** The twelve edges of every block that still has to come down, through walls. */
    private static void outline(java.util.List<int[]> cells,double cx,double cy,double cz,int rgb){
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull=GL11.glIsEnabled(GL11.GL_CULL_FACE),texture=GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean lighting=GL11.glIsEnabled(GL11.GL_LIGHTING),alpha=GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean mask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int src=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),dst=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcA=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),dstA=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        float width=GL11.glGetFloat(GL11.GL_LINE_WIDTH);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.disableTexture2D();GlStateManager.disableLighting();GlStateManager.disableCull();
            GlStateManager.disableAlpha();GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            GlStateManager.disableDepth();GlStateManager.depthMask(false);
            GlStateManager.color((rgb>>16&255)/255F,(rgb>>8&255)/255F,(rgb&255)/255F,0.9F);
            GL11.glLineWidth(2.5F);
            GL11.glBegin(GL11.GL_LINES);
            for(int[] cell:cells){
                double x0=cell[0]-cx,x1=cell[0]+cell[3]-cx,y0=cell[1]-cy,y1=cell[1]+cell[4]-cy,z0=cell[2]-cz,z1=cell[2]+cell[5]-cz;
                edge(x0,y0,z0,x1,y0,z0);edge(x1,y0,z0,x1,y0,z1);edge(x1,y0,z1,x0,y0,z1);edge(x0,y0,z1,x0,y0,z0);
                edge(x0,y1,z0,x1,y1,z0);edge(x1,y1,z0,x1,y1,z1);edge(x1,y1,z1,x0,y1,z1);edge(x0,y1,z1,x0,y1,z0);
                edge(x0,y0,z0,x0,y1,z0);edge(x1,y0,z0,x1,y1,z0);edge(x1,y0,z1,x1,y1,z1);edge(x0,y0,z1,x0,y1,z1);
            }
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
            GL11.glLineWidth(width);
            GlStateManager.color(1F,1F,1F,1F);
        }
    }

    private static void edge(double ax,double ay,double az,double bx,double by,double bz){
        GL11.glVertex3d(ax,ay,az);GL11.glVertex3d(bx,by,bz);
    }
}

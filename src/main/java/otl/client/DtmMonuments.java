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
 * from its XML like the region borders. Only blocks of the declared monument materials count,
 * so blocks a player placed inside the region are not targets. Each monument gets the CTF-style
 * bobbing arrow centred over its blocks (the middle of a 2x2 included) and, optionally, one
 * outline box around them. Both take the monument's team colour when its owner names one, are
 * depth-tested so walls hide them, and a block that is gone stops being marked.
 */
final class DtmMonuments {
    static final DtmMonuments INSTANCE=new DtmMonuments();
    private DtmMonuments(){}

    /** Arrow alpha by distance: full beyond 14 blocks, fading to a sixth of it point blank. */
    static float arrowAlpha(double distance){
        return 0.9F*(float)Math.max(0.18,Math.min(1,distance/14D));
    }

    /** The monument's team colour from its owner id/name, or the picked colour when unnamed. */
    static int colorFor(String owner,int fallback){
        if(owner==null||owner.isEmpty())return fallback;
        String name=MapInfo.norm(owner);
        if(name.contains("darkred"))return 0xAA0000;
        if(name.contains("darkblue"))return 0x0000AA;
        if(name.contains("darkgreen"))return 0x00AA00;
        if(name.contains("darkaqua"))return 0x00AAAA;
        if(name.contains("darkpurple"))return 0xAA00AA;
        if(name.contains("lightpurple")||name.contains("pink")||name.contains("magenta"))return 0xFF55FF;
        if(name.contains("lightblue")||name.contains("blue"))return 0x5555FF;
        if(name.contains("aqua")||name.contains("cyan"))return 0x55FFFF;
        if(name.contains("lime")||name.contains("green"))return 0x55FF55;
        if(name.contains("orange")||name.contains("gold"))return 0xFFAA00;
        if(name.contains("yellow"))return 0xFFFF55;
        if(name.contains("purple"))return 0xAA00AA;
        if(name.contains("brown"))return 0xA0522D;
        if(name.contains("red"))return 0xFF5555;
        if(name.contains("white"))return 0xFFFFFF;
        if(name.contains("gray")||name.contains("grey"))return 0xAAAAAA;
        if(name.contains("black"))return 0x555555;
        return fallback;
    }

    static final java.util.Map<String,java.util.Set<String>> SNAPSHOTS=
        new java.util.LinkedHashMap<String,java.util.Set<String>>(32,0.75F,true){
            @Override protected boolean removeEldestEntry(java.util.Map.Entry<String,java.util.Set<String>> eldest){return size()>64;}
        };

    /**
     * The blocks that were there when this map was first seen. Anything placed later matches the
     * material but was never a monument block, so it drops out of the markers for good. The
     * snapshot is keyed by the map folder rather than the MapInfo object, so an asynchronous map
     * reload never re-snapshots a monument that already has player blocks in it.
     */
    private static java.util.List<int[]> originalsOnly(Minecraft mc,MapInfo map,double[] box,java.util.List<int[]> cells){
        boolean unit=true;
        for(int[] c:cells)if(c[3]!=1||c[4]!=1||c[5]!=1){unit=false;break;}
        if(!unit)return cells;
        scopeToWorld(mc.theWorld);
        String key=(map.dir==null?"":map.dir)+"|"+box[0]+","+box[1]+","+box[2]+","+box[3]+","+box[4]+","+box[5];
        java.util.Set<String> original=SNAPSHOTS.get(key);
        if(original==null){
            // Wait for every chunk of the region before sealing the snapshot, or the first frame
            // would record only the blocks that happened to be loaded. An empty scan seals nothing:
            // a chunk can exist before its blocks arrive, and a sealed empty set hides the
            // monument for the rest of the session.
            if(!boxLoaded(mc,box)||cells.isEmpty())return java.util.Collections.emptyList();
            original=new java.util.HashSet<>();
            for(int[] c:cells)original.add(c[0]+","+c[1]+","+c[2]);
            SNAPSHOTS.put(key,original);
            return cells;
        }
        return originalCells(original,cells);
    }

    private static Object snapshotWorld;

    /**
     * Snapshots belong to one world: the map resolves in the lobby before the teleport, and a
     * box sealed against lobby chunks (loaded, but the wrong blocks) would stay wrong all match.
     * Within a world the folder key still survives an asynchronous MapInfo reload.
     */
    static void scopeToWorld(Object world){
        if(snapshotWorld!=world){SNAPSHOTS.clear();snapshotWorld=world;}
    }

    /** Keeps only cells whose coordinate was present in the first snapshot; large fallback boxes pass through. */
    static java.util.List<int[]> originalCells(java.util.Set<String> original,java.util.List<int[]> cells){
        java.util.List<int[]> kept=new ArrayList<>();
        for(int[] c:cells)if(c[3]!=1||c[4]!=1||c[5]!=1||original.contains(c[0]+","+c[1]+","+c[2]))kept.add(c);
        return kept;
    }

    private static boolean boxLoaded(Minecraft mc,double[] box){
        int x0=(int)Math.floor(box[0])>>4,x1=(int)Math.floor(box[3]-1E-9)>>4;
        int z0=(int)Math.floor(box[2])>>4,z1=(int)Math.floor(box[5]-1E-9)>>4;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)
            if(!mc.theWorld.getChunkProvider().chunkExists(x,z))return false;
        return true;
    }

    /** Centre of a box in the MapInfo format {minx,miny,minz,maxx,maxy,maxz} with exclusive max. */
    static double[] center(double[] box){
        return new double[]{(box[0]+box[3])/2D,(box[1]+box[4])/2D,(box[2]+box[5])/2D};
    }

    /** The blocks' bounds grown (or shrunk) by a percent of their own size on every side. */
    static double[] expanded(double[] bounds,int percent){
        double[] out=bounds.clone();
        for(int axis=0;axis<3;axis++){
            double size=bounds[axis+3]-bounds[axis];
            double grow=size*percent/200D;
            out[axis]=bounds[axis]-grow;
            out[axis+3]=bounds[axis+3]+grow;
            if(out[axis+3]<out[axis]+0.05){
                double mid=(bounds[axis]+bounds[axis+3])/2D;
                out[axis]=mid-0.025;out[axis+3]=mid+0.025;
            }
        }
        return out;
    }

    /** Blocks matching the materials the XML declares; empty when it declares none we know. */
    static java.util.Set<Block> materialBlocks(java.util.List<String> declared){
        java.util.Set<Block> out=new java.util.HashSet<>();
        if(declared==null)return out;
        for(String text:declared){
            if(text==null)continue;
            String line=text.toLowerCase(java.util.Locale.ROOT);
            if(line.contains("obsidian"))out.add(Blocks.obsidian);
            if(line.contains("emerald"))out.add(Blocks.emerald_block);
            if(line.contains("gold block"))out.add(Blocks.gold_block);
            if(line.contains("ender stone"))out.add(Blocks.end_stone);
            if(line.contains("stained clay"))out.add(Blocks.stained_hardened_clay);
            if(line.contains("hardened clay"))out.add(Blocks.hardened_clay);
            if(line.contains("clay"))out.add(Blocks.clay);
            if(line.contains("beacon"))out.add(Blocks.beacon);
            if(line.contains("tnt"))out.add(Blocks.tnt);
            if(line.contains("iron block"))out.add(Blocks.iron_block);
            if(line.contains("diamond"))out.add(Blocks.diamond_block);
            if(line.contains("bedrock"))out.add(Blocks.bedrock);
            if(line.contains("stained glass"))out.add(Blocks.stained_glass);
            else if(line.contains("glass"))out.add(Blocks.glass);
            if(line.contains("wool"))out.add(Blocks.wool);
        }
        return out;
    }

    /** The monument blocks still standing inside a region: declared materials only, when declared. */
    static java.util.List<int[]> blocks(Minecraft mc,double[] box,java.util.Set<Block> materials){
        java.util.List<int[]> cells=new ArrayList<>();
        if(mc==null||mc.theWorld==null)return cells;
        int x0=(int)Math.floor(box[0]),y0=(int)Math.floor(box[1]),z0=(int)Math.floor(box[2]);
        int x1=(int)Math.ceil(box[3])-1,y1=(int)Math.ceil(box[4])-1,z1=(int)Math.ceil(box[5])-1;
        long volume=(long)(x1-x0+1)*(y1-y0+1)*(z1-z0+1);
        if(volume>8192){
            cells.add(new int[]{x0,y0,z0,x1-x0+1,y1-y0+1,z1-z0+1});
            return cells;
        }
        for(int x=x0;x<=x1;x++)for(int y=y0;y<=y1;y++)for(int z=z0;z<=z1;z++){
            Block block=block(mc,x,y,z);
            if(block!=Blocks.air&&(materials.isEmpty()||materials.contains(block)))cells.add(new int[]{x,y,z,1,1,1});
        }
        return cells;
    }

    /** Bounds of the blocks themselves (exclusive max), so the arrow centres on them, not the region. */
    static double[] blockBounds(java.util.List<int[]> cells){        double[] bounds={Double.MAX_VALUE,Double.MAX_VALUE,Double.MAX_VALUE,-Double.MAX_VALUE,-Double.MAX_VALUE,-Double.MAX_VALUE};
        for(int[] c:cells){
            bounds[0]=Math.min(bounds[0],c[0]);bounds[1]=Math.min(bounds[1],c[1]);bounds[2]=Math.min(bounds[2],c[2]);
            bounds[3]=Math.max(bounds[3],c[0]+c[3]);bounds[4]=Math.max(bounds[4],c[1]+c[4]);bounds[5]=Math.max(bounds[5],c[2]+c[5]);
        }
        return bounds;
    }

    /**
     * The crease edges of the blocks: every segment where an exposed face meets another exposed
     * face at a corner. Coplanar neighbours along a flat surface are skipped, so the outline
     * traces the monument's shape as one object with no grid of lines across each block.
     */
    static java.util.List<int[]> contourEdges(java.util.List<int[]> cells){
        java.util.Set<String> present=new java.util.HashSet<>();
        for(int[] c:cells)if(c[3]==1&&c[4]==1&&c[5]==1)present.add(c[0]+","+c[1]+","+c[2]);
        java.util.Map<String,int[]> edges=new java.util.HashMap<>();
        int[][] corners={
            {1,0,0, 1,1,0, 1,1,1, 1,0,1},
            {0,0,0, 0,1,0, 0,1,1, 0,0,1},
            {0,1,0, 1,1,0, 1,1,1, 0,1,1},
            {0,0,0, 1,0,0, 1,0,1, 0,0,1},
            {0,0,1, 1,0,1, 1,1,1, 0,1,1},
            {0,0,0, 1,0,0, 1,1,0, 0,1,0},
        };
        int[][] dirs={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for(int[] c:cells){
            if(c[3]!=1||c[4]!=1||c[5]!=1)continue;
            for(int f=0;f<6;f++){
                int[] d=dirs[f];
                if(present.contains((c[0]+d[0])+","+(c[1]+d[1])+","+(c[2]+d[2])))continue;
                int[] face=corners[f];
                for(int e=0;e<4;e++){
                    int a=e*3,b=(e+1)%4*3;
                    int x1=c[0]+face[a],y1=c[1]+face[a+1],z1=c[2]+face[a+2];
                    int x2=c[0]+face[b],y2=c[1]+face[b+1],z2=c[2]+face[b+2];
                    String k1=x1+","+y1+","+z1,k2=x2+","+y2+","+z2;
                    String key=k1.compareTo(k2)<0?k1+"-"+k2:k2+"-"+k1;
                    int[] mark=edges.get(key);
                    if(mark==null)edges.put(key,new int[]{x1,y1,z1,x2,y2,z2,f});
                    else if(mark[6]!=f)mark[6]=-1; // two faces meet here at an angle: a real edge
                }
            }
        }
        java.util.List<int[]> out=new ArrayList<>();
        for(int[] e:edges.values())if(e[6]==-1)out.add(new int[]{e[0],e[1],e[2],e[3],e[4],e[5]});
        return out;
    }

    /** The twelve edges of a box, for the large-region fallback where blocks are not scanned individually. */
    static java.util.List<int[]> boxEdges(double[] b){
        java.util.List<int[]> out=new ArrayList<>();
        double x0=b[0],x1=b[3],y0=b[1],y1=b[4],z0=b[2],z1=b[5];
        int[][] pairs={{0,0,0, 1,0,0},{1,0,0, 1,0,1},{1,0,1, 0,0,1},{0,0,1, 0,0,0},
            {0,1,0, 1,1,0},{1,1,0, 1,1,1},{1,1,1, 0,1,1},{0,1,1, 0,1,0},
            {0,0,0, 0,1,0},{1,0,0, 1,1,0},{1,0,1, 1,1,1},{0,0,1, 0,1,1}};
        for(int[] p:pairs)out.add(new int[]{(int)(p[0]==0?x0:x1),(int)(p[1]==0?y0:y1),(int)(p[2]==0?z0:z1),
            (int)(p[3]==0?x0:x1),(int)(p[4]==0?y0:y1),(int)(p[5]==0?z0:z1)});
        return out;
    }

    /** One bounds box per contiguous cluster of blocks, so air between separated blocks is never outlined. */
    static java.util.List<double[]> clusterBounds(java.util.List<int[]> cells){
        java.util.List<double[]> out=new ArrayList<>();
        java.util.Set<String> remaining=new java.util.HashSet<>();
        java.util.Map<String,int[]> byKey=new java.util.HashMap<>();
        for(int[] c:cells){String key=c[0]+","+c[1]+","+c[2];remaining.add(key);byKey.put(key,c);}
        int[][] dirs={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        while(!remaining.isEmpty()){
            String seed=remaining.iterator().next();
            java.util.List<int[]> cluster=new ArrayList<>();
            java.util.ArrayDeque<int[]> queue=new java.util.ArrayDeque<>();
            queue.add(byKey.get(seed));remaining.remove(seed);
            while(!queue.isEmpty()){
                int[] c=queue.removeFirst();cluster.add(c);
                for(int[] d:dirs){
                    String key=(c[0]+d[0])+","+(c[1]+d[1])+","+(c[2]+d[2]);
                    if(remaining.remove(key))queue.add(byKey.get(key));
                }
            }
            out.add(blockBounds(cluster));
        }
        return out;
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
        int picked=UtilitySettings.dtmOutlineColor&0xFFFFFF;
        java.util.Set<Block> materials=materialBlocks(map.monumentMaterials);
        for(int i=0;i<map.monuments.size();i++){
            double[] box=map.monuments.get(i);
            int rgb=colorFor(i<map.monumentOwners.size()?map.monumentOwners.get(i):"",picked);
            java.util.List<int[]> cells=originalsOnly(mc,map,box,blocks(mc,box,materials));
            if(cells.isEmpty())continue;
            double[] bounds=blockBounds(cells);
            double[] c=center(bounds);
            double dx=mc.thePlayer.posX-c[0],dy=mc.thePlayer.posY-c[1],dz=mc.thePlayer.posZ-c[2];
            float alpha=arrowAlpha(Math.sqrt(dx*dx+dy*dy+dz*dz));
            if(UtilitySettings.dtmOutline){
                java.util.List<int[]> edges=contourEdges(cells);
                if(edges.isEmpty())edges=boxEdges(bounds);
                outline(edges,c,1f+UtilitySettings.dtmOutlinePad/100f,cx,cy,cz,rgb,alpha);
            }
            if(UtilitySettings.dtmArrow)
                CtfFlags.arrow(mc,c[0]-cx,bounds[4]+0.55-cy,c[2]-cz,rgb,(mc.thePlayer.ticksExisted+partial)*0.2F,alpha);
        }
    }

    private static double lerpm(double last,double now,float partial){
        return last+(now-last)*partial;
    }

    /** The contour edges of the monument blocks, scaled from their centre by the pad percent. */
    private static void outline(java.util.List<int[]> edges,double[] center,float scale,double cx,double cy,double cz,int rgb,float opacity){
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
            GlStateManager.color((rgb>>16&255)/255F,(rgb>>8&255)/255F,(rgb&255)/255F,opacity);
            GL11.glLineWidth(2.5F);
            GL11.glBegin(GL11.GL_LINES);
            for(int[] e:edges){
                double ax=center[0]+(e[0]-center[0])*scale-cx,ay=center[1]+(e[1]-center[1])*scale-cy,az=center[2]+(e[2]-center[2])*scale-cz;
                double bx=center[0]+(e[3]-center[0])*scale-cx,by=center[1]+(e[4]-center[1])*scale-cy,bz=center[2]+(e[5]-center[2])*scale-cz;
                edge(ax,ay,az,bx,by,bz);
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

    /** The beam column over a monument: at most a metre square, from the blocks up 48. */
    static double[] beamBox(double[] bounds){
        double cx=(bounds[0]+bounds[3])/2D,cz=(bounds[2]+bounds[5])/2D;
        double hx=Math.min(0.5,(bounds[3]-bounds[0])/2D),hz=Math.min(0.5,(bounds[5]-bounds[2])/2D);
        return new double[]{cx-hx,bounds[1],cz-hz,cx+hx,bounds[1]+48,cz+hz};
    }

    /** A translucent column to the sky over the blocks, strongest at the base. */
    static void beam(double[] box,double cx,double cy,double cz,int rgb,float alpha){
        double x0=box[0]-cx,x1=box[3]-cx,y0=box[1]-cy,y1=box[4]-cy,z0=box[2]-cz,z1=box[5]-cz;
        float r=(rgb>>16&255)/255F,g=(rgb>>8&255)/255F,b=(rgb&255)/255F;
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull=GL11.glIsEnabled(GL11.GL_CULL_FACE),texture=GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean lighting=GL11.glIsEnabled(GL11.GL_LIGHTING),alphaTest=GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean mask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int src=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),dst=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcA=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),dstA=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.disableTexture2D();GlStateManager.disableLighting();GlStateManager.disableCull();
            GlStateManager.disableAlpha();GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            // Depth-tested like the arrow: terrain hides the beam.
            GlStateManager.enableDepth();GlStateManager.depthMask(false);
            GL11.glBegin(GL11.GL_QUADS);
            quad(r,g,b,alpha,x0,y0,z0,x1,y0,z0,x1,y1,z0,x0,y1,z0);
            quad(r,g,b,alpha,x1,y0,z1,x0,y0,z1,x0,y1,z1,x1,y1,z1);
            quad(r,g,b,alpha,x1,y0,z0,x1,y0,z1,x1,y1,z1,x1,y1,z0);
            quad(r,g,b,alpha,x0,y0,z1,x0,y0,z0,x0,y1,z0,x0,y1,z1);
            GL11.glEnd();
        }finally{
            GlStateManager.popMatrix();GlStateManager.depthMask(mask);
            if(texture)GlStateManager.enableTexture2D();else GlStateManager.disableTexture2D();
            if(lighting)GlStateManager.enableLighting();else GlStateManager.disableLighting();
            if(cull)GlStateManager.enableCull();else GlStateManager.disableCull();
            if(alphaTest)GlStateManager.enableAlpha();else GlStateManager.disableAlpha();
            if(blend)GlStateManager.enableBlend();else GlStateManager.disableBlend();
            if(depth)GlStateManager.enableDepth();else GlStateManager.disableDepth();
            GlStateManager.tryBlendFuncSeparate(src,dst,srcA,dstA);
            GlStateManager.color(1F,1F,1F,1F);
        }
    }

    private static void quad(float r,float g,float b,float alpha,
        double ax,double ay,double az,double bx,double by,double bz,
        double cx2,double cy2,double cz2,double dx,double dy,double dz){
        GlStateManager.color(r,g,b,alpha*0.85F);GL11.glVertex3d(ax,ay,az);GL11.glVertex3d(bx,by,bz);
        GlStateManager.color(r,g,b,alpha*0.15F);GL11.glVertex3d(cx2,cy2,cz2);GL11.glVertex3d(dx,dy,dz);
    }

    private static void edge(double ax,double ay,double az,double bx,double by,double bz){
        GL11.glVertex3d(ax,ay,az);GL11.glVertex3d(bx,by,bz);
    }
}

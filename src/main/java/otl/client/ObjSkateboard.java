package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Small, intentionally limited OBJ reader for the bundled skateboard mesh.
 *
 * <p>The mesh is baked straight out of {@code skateboard_turntable.blend} in metres with the deck
 * up and the wheels at Y=0, so it needs no scaling or re-orienting here.
 *
 * <p>The OBJ carries no texture coordinates, so the atlas mapping is derived from each face's
 * position and normal at load time: deck faces take a plan projection of the deck strip, deck
 * edges take the ply colour, and the wheels and trucks each take a flat patch. That is why a new
 * skin is only a new 256x256 PNG - the mesh never changes.
 *
 * <p>Every frame is drawn through {@link Tessellator} and {@link GlStateManager}. The mesh was
 * originally compiled into a display list, but a list cannot record a client-array draw: it
 * replays a stale buffer pointer and covers the screen in garbage triangles (the white flash).
 * Raw {@code GL11} calls are avoided for the same reason - they desync the state cache that
 * OptiFine and Lunar rely on.
 */
final class ObjSkateboard {
    private static final ResourceLocation FILE=new ResourceLocation("otl","models/skateboard.obj");
    private static int[] vertices;
    /** The same mesh without colour, so the silhouette pass can be tinted black. */
    private static int[] outline;
    private static boolean loaded;
    /** The mesh could not be read. Only a resource reload retries this; the file is bundled. */
    private static boolean failed;
    /**
     * Consecutive frames a draw threw. One bad frame must not hide the board until the client
     * restarts, which is what latching on the first failure used to do; a long run still stops
     * the log spam and the wasted work.
     */
    private static int renderFails;
    private static final int MAX_RENDER_FAILS=20;

    /** Bounds of the deck, used to map it onto the texture's deck strip. */
    private static float minX,maxX,minZ,maxZ;
    /** Where each part sits in the skin atlas, in texture pixels. */
    private static final int TEX=256,DECK_W=64;
    private static final int WHEEL_U=128,WHEEL_V=32,TRUCK_U=128,TRUCK_V=112;

    private ObjSkateboard(){}

    private static void load(){
        if(loaded||failed)return;
        try(BufferedReader r=new BufferedReader(new InputStreamReader(
            Minecraft.getMinecraft().getResourceManager().getResource(FILE).getInputStream(),"UTF-8"))){
            List<float[]> V=new ArrayList<>(),N=new ArrayList<>();
            List<int[]> F=new ArrayList<>();
            String line;
            while((line=r.readLine())!=null){
                String[] a=line.trim().split("\\s+");
                if(a.length<2)continue;
                if("v".equals(a[0])){
                    V.add(new float[]{Float.parseFloat(a[1]),Float.parseFloat(a[2]),Float.parseFloat(a[3])});
                }else if("vn".equals(a[0]))N.add(new float[]{Float.parseFloat(a[1]),Float.parseFloat(a[2]),Float.parseFloat(a[3])});
                else if("f".equals(a[0]))for(int i=1;i+2<a.length;i++)F.add(face(a[1],a[i+1],a[i+2]));
            }
            if(F.isEmpty())throw new IllegalStateException("Empty board mesh");
            bounds(V);
            // The builder never grows its own buffer on a write (only addVertexData does), so it has
            // to be sized for the whole mesh up front or the first full vertex past it throws.
            WorldRenderer mesh=new WorldRenderer(F.size()*3*DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL.getIntegerSize());
            mesh.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
            WorldRenderer hull=new WorldRenderer(F.size()*3*DefaultVertexFormats.POSITION_NORMAL.getIntegerSize());
            hull.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_NORMAL);
            for(int[] f:F){
                float[] c=centroid(V,f);
                float[] n=normal(V,f);
                float[] uv=uv(c,n);
                float shade=shade(n);
                for(int i=0;i<3;i++){
                    float[] p=V.get(f[i*2]);
                    mesh.pos(p[0],p[1],p[2]).tex(uv[0],uv[1]).color(shade,shade,shade,1f)
                        .normal(n[0],n[1],n[2]).endVertex();
                    hull.pos(p[0],p[1],p[2]).normal(n[0],n[1],n[2]).endVertex();
                }
            }
            mesh.finishDrawing();
            hull.finishDrawing();
            if(mesh.getVertexCount()!=F.size()*3||hull.getVertexCount()!=F.size()*3)
                throw new IllegalStateException("Incomplete board mesh");
            vertices=mesh.getVertexState().getRawBuffer();
            outline=hull.getVertexState().getRawBuffer();
            loaded=true;
        }catch(Exception e){
            failed=true;
            System.err.println("OTL: could not read the skateboard mesh: "+e);
        }
    }

    private static void bounds(List<float[]> V){
        minX=maxX=minZ=maxZ=0f;
        boolean first=true;
        for(float[] v:V){
            if(first){minX=maxX=v[0];minZ=maxZ=v[2];first=false;continue;}
            minX=Math.min(minX,v[0]);maxX=Math.max(maxX,v[0]);
            minZ=Math.min(minZ,v[2]);maxZ=Math.max(maxZ,v[2]);
        }
    }

    private static float[] centroid(List<float[]> V,int[] f){
        float[] out=new float[3];
        for(int i=0;i<3;i++){
            float[] p=V.get(f[i*2]);
            for(int k=0;k<3;k++)out[k]+=p[k]/3f;
        }
        return out;
    }

    private static float[] normal(List<float[]> V,int[] f){
        float[] a=V.get(f[0]),b=V.get(f[2]),c=V.get(f[4]);
        float ux=b[0]-a[0],uy=b[1]-a[1],uz=b[2]-a[2];
        float vx=c[0]-a[0],vy=c[1]-a[1],vz=c[2]-a[2];
        float nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx;
        float len=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
        return len<1e-6f?new float[]{0f,1f,0f}:new float[]{nx/len,ny/len,nz/len};
    }

    /** Deck above the trucks, wheels at the bottom, everything between is truck metal. */
    private static float[] uv(float[] c,float[] n){
        float u,v;
        if(c[1]>=0.070f){
            // A face that is mostly horizontal is deck surface; the rest is the ply edge, which
            // gets the deck strip's leftmost column so it reads as one continuous board.
            boolean face=Math.abs(n[1])>0.55f;
            u=face?(c[0]-minX)/Math.max(1e-5f,maxX-minX)*(DECK_W/(float)TEX):1.5f/TEX;
            v=face?(c[2]-minZ)/Math.max(1e-5f,maxZ-minZ):0.5f;
            return new float[]{u,v};
        }
        if(c[1]<=0.052f)return new float[]{WHEEL_U/(float)TEX,WHEEL_V/(float)TEX};
        return new float[]{TRUCK_U/(float)TEX,TRUCK_V/(float)TEX};
    }

    /** Baked lighting: the mesh keeps its own shading so the game's lights stay off it. */
    private static float shade(float[] n){
        return 0.62f+0.38f*Math.max(0f,n[0]*0.45f+n[1]*0.8f+n[2]*0.35f);
    }

    private static int[] face(String... s){
        int[] out=new int[6];
        for(int i=0;i<3;i++){
            String[] p=s[i].split("/");
            out[i*2]=Integer.parseInt(p[0])-1;
            out[i*2+1]=p.length>2&&!p[2].isEmpty()?Integer.parseInt(p[2])-1:-1;
        }
        return out;
    }

    /** World draw: keeps the board's own baked shading and its silhouette. */
    static void render(int skin){
        if(failed||renderFails>=MAX_RENDER_FAILS)return;
        load();
        if(failed)return;
        try{
            drawModel(skin);
            renderFails=0;
        }catch(Throwable e){
            // A world render failure is not recoverable mid-frame, but it is usually a one-off
            // (another mod caught the Tessellator mid-draw). Retry next frame instead of hiding
            // the board for the whole session; stop after a run of failures.
            if(++renderFails==MAX_RENDER_FAILS)
                System.err.println("OTL: skateboard drawing stopped after "+renderFails+" failed frames: "+e);
        }finally{
            restore();
        }
    }

    /** Retry a mesh read after a resource reload, and give drawing a fresh attempt in a new world. */
    static void reset(){
        renderFails=0;
        if(!loaded)failed=false;
    }

    /**
     * Draws one deck into a GUI, tipped {@code pitch} degrees and turned {@code yaw} degrees so
     * the deck's top faces the viewer while the far trucks peek over its edge. The caller has
     * already positioned the origin where the board's middle should land.
     *
     * <p>A failure here must not disable the world render, so it is caught and logged only: a
     * broken menu is better than an invisible board in game.
     */
    static void renderPreview(int skin,float pitch,float yaw){
        if(failed)return;
        load();
        if(failed)return;
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),cull=GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean light=GL11.glIsEnabled(GL11.GL_LIGHTING),texture=GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.disableDepth();
            // Culling has to stay on: the mesh is closed, so the silhouette pass depends on
            // back faces being dropped. Without it the black hull covers the deck.
            GlStateManager.enableCull();
            GlStateManager.cullFace(GL11.GL_BACK);
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1f,1f,1f,1f);
            // GL's Y points up but the GUI's points down, so the tip is applied first and the
            // turn second: the deck's length then lies across the card instead of standing up.
            GlStateManager.rotate(pitch,1f,0f,0f);
            GlStateManager.rotate(yaw,0f,1f,0f);
            drawModel(skin);
        }catch(Throwable e){
            System.err.println("OTL: skateboard preview failed: "+e);
        }finally{
            GlStateManager.popMatrix();
            restore();
            if(depth)GlStateManager.enableDepth();else GlStateManager.disableDepth();
            if(cull)GlStateManager.enableCull();else GlStateManager.disableCull();
            if(light)GlStateManager.enableLighting();else GlStateManager.disableLighting();
            if(texture)GlStateManager.enableTexture2D();else GlStateManager.disableTexture2D();
            if(blend)GlStateManager.enableBlend();else GlStateManager.disableBlend();
            GlStateManager.color(1f,1f,1f,1f);
        }
    }

    private static void drawModel(int skin){
        Minecraft.getMinecraft().getTextureManager().bindTexture(SkateboardSkins.texture(Minecraft.getMinecraft(),skin));
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        // The silhouette goes first. It is an enlarged, back-face-only shell, so with the depth
        // test off - which the picker preview is, so it cannot be clipped by the GUI - drawing it
        // after the deck painted its black shell straight over every triangle. The deck now
        // covers all of it except the thin rim it was scaled past.
        GlStateManager.enableCull();
        GlStateManager.cullFace(GL11.GL_FRONT);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.scale(1.03f,1.03f,1.03f);
            // The outline buffer carries no colour of its own, so this tint actually applies.
            GlStateManager.disableTexture2D();
            GlStateManager.color(0.02f,0.02f,0.02f,1f);
            drawHull();
        }finally{GlStateManager.popMatrix();}
        GlStateManager.cullFace(GL11.GL_BACK);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f,1f,1f,1f);
        draw();
    }

    private static void restore(){
        GlStateManager.cullFace(GL11.GL_BACK);
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GlStateManager.color(1f,1f,1f,1f);
    }

    private static void draw(){
        Tessellator t=Tessellator.getInstance();
        WorldRenderer w=t.getWorldRenderer();
        w.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        w.addVertexData(vertices);
        t.draw();
    }

    private static void drawHull(){
        Tessellator t=Tessellator.getInstance();
        WorldRenderer w=t.getWorldRenderer();
        w.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_NORMAL);
        w.addVertexData(outline);
        t.draw();
    }
}

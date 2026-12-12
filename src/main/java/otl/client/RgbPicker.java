package otl.client;

import java.io.IOException;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** A proper colour picker: saturation/value square, hue bar, hex readout, live preview. */
public final class RgbPicker extends SettingsScreen {
    private static final int SQUARE_W=170,SQUARE_H=118,HUE_W=16,GAP=12;
    private final GuiScreen parent;
    private final IntConsumer apply;
    private final boolean allowDefault;
    private double hue,sat,val;
    private int pickerX,pickerY,dragging;
    RgbPicker(GuiScreen parent,int rgb,IntConsumer apply){this(parent,rgb,apply,false);}
    RgbPicker(GuiScreen parent,int rgb,IntConsumer apply,boolean allowDefault){
        this.parent=parent;this.apply=apply;this.allowDefault=allowDefault;
        double r=(rgb>>16&255)/255D,g=(rgb>>8&255)/255D,b=(rgb&255)/255D;
        double max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b)),delta=max-min;
        val=max;sat=delta==0?0:delta/max;
        if(delta==0)hue=0;
        else if(max==r)hue=60*((g-b)/delta%6D);
        else if(max==g)hue=60*((b-r)/delta+2);
        else hue=60*((r-g)/delta+4);
        if(hue<0)hue+=360;
    }
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "Pick a colour";}
    protected String subtitle(){return "Drag in the square for shade, the rainbow bar for hue.";}
    protected void buildPanel(){
        panel.section("COLOUR");
        pickerX=panel.left();pickerY=panel.row(SQUARE_H+10);
        buttonList.add(new NeutralButton(4,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Use this colour",false));
        if(allowDefault)buttonList.add(new NeutralButton(6,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Use nametag colour",false));
        back(5);
    }
    int rgb(){
        if(val==0)return 0;
        double c=val*sat,x=c*(1-Math.abs(hue/60D%2-1)),m=val-c;
        double r,g,b;
        if(hue<60){r=c;g=x;b=0;}else if(hue<120){r=x;g=c;b=0;}
        else if(hue<180){r=0;g=c;b=x;}else if(hue<240){r=0;g=x;b=c;}
        else if(hue<300){r=x;g=0;b=c;}else{r=c;g=0;b=x;}
        return channel(r+m)<<16|channel(g+m)<<8|channel(b+m);
    }
    private static int channel(double v){return (int)Math.round(Math.max(0,Math.min(1,v))*255D);}
    private static int hsv(double h,double s,double v){
        double c=v*s,x=c*(1-Math.abs(h/60D%2-1)),m=v-c;
        double r,g,b;
        if(h<60){r=c;g=x;b=0;}else if(h<120){r=x;g=c;b=0;}
        else if(h<180){r=0;g=c;b=x;}else if(h<240){r=0;g=x;b=c;}
        else if(h<300){r=x;g=0;b=c;}else{r=c;g=0;b=x;}
        return channel(r+m)<<16|channel(g+m)<<8|channel(b+m);
    }
    protected void drawOverlay(int mx,int my,float partial){
        // The big square: white at the top-left, the pure hue top-right, black along the bottom.
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),cull=GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.disableTexture2D();GlStateManager.disableLighting();GlStateManager.disableDepth();GlStateManager.disableCull();
            GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            WorldRenderer world=Tessellator.getInstance().getWorldRenderer();
            world.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            int cols=17,rows=12;
            for(int cx=0;cx<cols;cx++)for(int cy=0;cy<rows;cy++){
                double x0=pickerX+(double)SQUARE_W*cx/cols,x1=pickerX+(double)SQUARE_W*(cx+1)/cols;
                double y0=pickerY+(double)SQUARE_H*cy/rows,y1=pickerY+(double)SQUARE_H*(cy+1)/rows;
                vertex(world,x0,y0);
                vertex(world,x1,y0);
                vertex(world,x1,y1);
                vertex(world,x0,y1);
            }
            Tessellator.getInstance().draw();
        }finally{
            GlStateManager.popMatrix();
            if(blend)GlStateManager.enableBlend();else GlStateManager.disableBlend();
            if(depth)GlStateManager.enableDepth();else GlStateManager.disableDepth();
            if(cull)GlStateManager.enableCull();else GlStateManager.disableCull();
            GlStateManager.color(1F,1F,1F,1F);
        }
        // Opaque outline so the square reads against any backdrop.
        Gui.drawRect(pickerX-1,pickerY-1,pickerX+SQUARE_W+1,pickerY,0xFFE8E8E8);
        Gui.drawRect(pickerX-1,pickerY+SQUARE_H,pickerX+SQUARE_W+1,pickerY+SQUARE_H+1,0xFFE8E8E8);
        Gui.drawRect(pickerX-1,pickerY,pickerX,pickerY+SQUARE_H,0xFFE8E8E8);
        Gui.drawRect(pickerX+SQUARE_W,pickerY,pickerX+SQUARE_W+1,pickerY+SQUARE_H,0xFFE8E8E8);
        // Hue bar: sixty slices of the rainbow.
        int hueX=pickerX+SQUARE_W+GAP;
        for(int i=0;i<60;i++){
            int y=pickerY+SQUARE_H*i/60;
            Gui.drawRect(hueX,y,hueX+HUE_W,pickerY+SQUARE_H*(i+1)/60+1,0xFF000000|hsv(i*6,1,1));
        }
        Gui.drawRect(hueX-1,pickerY-1,hueX+HUE_W+1,pickerY,0xFFE8E8E8);
        Gui.drawRect(hueX-1,pickerY+SQUARE_H,hueX+HUE_W+1,pickerY+SQUARE_H+1,0xFFE8E8E8);
        Gui.drawRect(hueX-1,pickerY,hueX,pickerY+SQUARE_H,0xFFE8E8E8);
        Gui.drawRect(hueX+HUE_W,pickerY,hueX+HUE_W+1,pickerY+SQUARE_H,0xFFE8E8E8);
        int hueY=pickerY+(int)(hue/360D*SQUARE_H);
        Gui.drawRect(hueX-2,hueY-1,hueX+HUE_W+2,hueY,0xFFFFFFFF);
        Gui.drawRect(hueX-2,hueY+1,hueX+HUE_W+2,hueY+2,0xFFFFFFFF);
        // Cursor ring on the square.
        int cx=pickerX+(int)(sat*SQUARE_W),cy=pickerY+(int)((1-val)*SQUARE_H);
        Gui.drawRect(cx-5,cy-5,cx+6,cy-4,0xFF000000);Gui.drawRect(cx-5,cy+4,cx+6,cy+5,0xFF000000);
        Gui.drawRect(cx-5,cy-4,cx-4,cy+5,0xFF000000);Gui.drawRect(cx+4,cy-4,cx+5,cy+5,0xFF000000);
        Gui.drawRect(cx-4,cy-4,cx+5,cy-3,0xFFFFFFFF);Gui.drawRect(cx-4,cy+3,cx+5,cy+4,0xFFFFFFFF);
        Gui.drawRect(cx-4,cy-3,cx-3,cy+4,0xFFFFFFFF);Gui.drawRect(cx+3,cy-3,cx+4,cy+4,0xFFFFFFFF);
        // Chip and hex readout, like the reference picker.
        int chipX=hueX+HUE_W+GAP;
        Gui.drawRect(chipX,pickerY,chipX+14,pickerY+14,0xFF000000|rgb());
        String hex=String.format("#%06X",rgb());
        fontRendererObj.drawStringWithShadow(hex,chipX+18,pickerY+3,0xFFFFFFFF);
    }
    private void vertex(WorldRenderer world,double x,double y){
        int rgb=hsv(hue,vertexSat(x),vertexVal(y));
        world.pos(x,y,0).color(rgb>>16&255,rgb>>8&255,rgb&255,255).endVertex();
    }
    private double vertexSat(double x){return Math.max(0,Math.min(1,(x-pickerX)/(double)SQUARE_W));}
    private double vertexVal(double y){return Math.max(0,Math.min(1,1-(y-pickerY)/(double)SQUARE_H));}
    @Override protected void mouseClicked(int mx,int my,int button)throws IOException{
        if(button==0&&inSquare(mx,my)){dragging=1;moveSquare(mx,my);return;}
        int hueX=pickerX+SQUARE_W+GAP;
        if(button==0&&mx>=hueX&&mx<hueX+HUE_W&&my>=pickerY&&my<pickerY+SQUARE_H){dragging=2;moveHue(my);return;}
        super.mouseClicked(mx,my,button);
    }
    @Override protected void mouseClickMove(int mx,int my,int button,long elapsed){
        if(dragging==1)moveSquare(mx,my);
        else if(dragging==2)moveHue(my);
        else super.mouseClickMove(mx,my,button,elapsed);
    }
    @Override protected void mouseReleased(int mx,int my,int state){dragging=0;super.mouseReleased(mx,my,state);}
    private boolean inSquare(int mx,int my){return mx>=pickerX&&mx<pickerX+SQUARE_W&&my>=pickerY&&my<pickerY+SQUARE_H;}
    private void moveSquare(int mx,int my){
        sat=Math.max(0,Math.min(1,(mx-pickerX)/(double)SQUARE_W));
        val=Math.max(0,Math.min(1,1-(my-pickerY)/(double)SQUARE_H));
    }
    private void moveHue(int my){hue=Math.max(0,Math.min(1,(my-pickerY)/(double)SQUARE_H))*360D;}
    protected void actionPerformed(GuiButton b){
        if(b.id==4){apply.accept(rgb());mc.displayGuiScreen(parent);return;}
        if(b.id==6){apply.accept(-1);mc.displayGuiScreen(parent);return;}
        if(b.id==5){mc.displayGuiScreen(parent);return;}
    }
}

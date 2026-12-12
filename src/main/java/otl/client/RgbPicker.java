package otl.client;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** A real RGB picker: red, green and blue sliders from 0 to 255 with a live preview and hex readout. */
public final class RgbPicker extends SettingsScreen {
    private final GuiScreen parent;
    private final IntConsumer apply;
    private int red,green,blue,previewX,previewY,previewW;
    private final boolean allowDefault;
    RgbPicker(GuiScreen parent,int rgb,IntConsumer apply){this(parent,rgb,apply,false);}
    RgbPicker(GuiScreen parent,int rgb,IntConsumer apply,boolean allowDefault){
        this.parent=parent;this.apply=apply;this.allowDefault=allowDefault;
        red=rgb>>16&255;green=rgb>>8&255;blue=rgb&255;
    }
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "Pick a colour";}
    protected String subtitle(){return "Slide red, green and blue; the preview is the colour you get.";}
    protected void buildPanel(){
        panel.section("RED");
        buttonList.add(new PresetSlider(1,panel.left(),panel.row(),panel.width(),"Red: ","",PresetSlider.CHANNEL,red,255,s->{red=s.getValueInt();}));
        panel.section("GREEN");
        buttonList.add(new PresetSlider(2,panel.left(),panel.row(),panel.width(),"Green: ","",PresetSlider.CHANNEL,green,255,s->{green=s.getValueInt();}));
        panel.section("BLUE");
        buttonList.add(new PresetSlider(3,panel.left(),panel.row(),panel.width(),"Blue: ","",PresetSlider.CHANNEL,blue,255,s->{blue=s.getValueInt();}));
        previewX=panel.left();previewY=panel.row(26);previewW=panel.width();
        buttonList.add(new NeutralButton(4,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Use this colour",false));
        if(allowDefault)buttonList.add(new NeutralButton(6,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Use nametag colour",false));
        back(5);
    }
    int rgb(){return red<<16|green<<8|blue;}
    protected void drawOverlay(int mx,int my,float partial){
        Gui.drawRect(previewX,previewY,previewX+previewW,previewY+22,0xFF000000|rgb());
        String hex=String.format("#%06X",rgb());
        fontRendererObj.drawStringWithShadow(hex,previewX+previewW-fontRendererObj.getStringWidth(hex)-6,previewY+7,0xFFFFFFFF);
    }
    protected void actionPerformed(GuiButton b){
        if(b.id==4){apply.accept(rgb());mc.displayGuiScreen(parent);return;}
        if(b.id==6){apply.accept(-1);mc.displayGuiScreen(parent);return;}
        if(b.id==5){mc.displayGuiScreen(parent);return;}
    }
}

package otl.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** DTM options: the monument arrow and outline, and the colour they are drawn in. */
public final class DtmSettings extends SettingsScreen {
    private final GuiScreen parent;
    public DtmSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "DTM";}
    protected String subtitle(){return "Destroy the monument helpers.";}
    protected void buildPanel(){
        resetButton("dtm");
        panel.section("MONUMENT MARKERS");
        buttonList.add(new NeutralButton(1,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Monument arrow: "+(UtilitySettings.dtmArrow?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(6,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Sky beam: "+(UtilitySettings.dtmBeam?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(2,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Block outline: "+(UtilitySettings.dtmOutline?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(3,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Pick marker colour...",false));
        buttonList.add(new PresetSlider(5,panel.left(),panel.row(),panel.width(),"Outline size: ","%",PresetSlider.OUTLINE_PAD,UtilitySettings.dtmOutlinePad,0,s->UtilitySettings.dtmOutlinePad=s.getValueInt()));
        panel.note("A bobbing arrow centred over each monument's blocks (drawn through walls, fading as you approach), a beam up to the sky over them with the same fade, plus one outline box around those blocks in the picked colour. Only the monument's declared material counts, so blocks you place are not targets, and terrain hides the outline. Destroyed blocks stop being marked.");
        back(4);
    }
    protected void actionPerformed(GuiButton b){
        if(b.id==90){((ModuleReset)b).reset();initGui();return;}
        if(b.id==5)return; // slider persists on mouse release
        if(b.id==4){mc.displayGuiScreen(parent);return;}
        if(b.id==3){mc.displayGuiScreen(new RgbPicker(this,UtilitySettings.dtmOutlineColor,rgb->{UtilitySettings.dtmOutlineColor=rgb;UtilitySettings.save();}));return;}
        if(b.id==1)UtilitySettings.dtmArrow=!UtilitySettings.dtmArrow;
        if(b.id==6)UtilitySettings.dtmBeam=!UtilitySettings.dtmBeam;
        if(b.id==2)UtilitySettings.dtmOutline=!UtilitySettings.dtmOutline;
        UtilitySettings.save();initGui();
    }
    protected void mouseReleased(int mx,int my,int state){super.mouseReleased(mx,my,state);UtilitySettings.save();}
    public void onGuiClosed(){UtilitySettings.save();}
}

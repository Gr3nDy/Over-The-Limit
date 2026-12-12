package otl.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** CTW options: the wool carrier marker. */
public final class CtwSettings extends SettingsScreen {
    private final GuiScreen parent;
    public CtwSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "CTW";}
    protected String subtitle(){return "Capture the wool helpers.";}
    protected void buildPanel(){
        resetButton("ctw");
        panel.section("WOOL CARRIER");
        buttonList.add(new NeutralButton(1,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Carrier marker: "+(UtilitySettings.ctwCarrierMarker?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(3,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Loose wool marker: "+(UtilitySettings.ctwLooseWoolMarker?"ON":"OFF"),false));
        panel.note("A bobbing arrow in the wool's colour over whoever is holding one and over a wool lying on the ground, drawn through walls.");
        back(2);
    }
    protected void actionPerformed(GuiButton b){
        if(b.id==90){((ModuleReset)b).reset();initGui();return;}
        if(b.id==2){mc.displayGuiScreen(parent);return;}
        if(b.id==1)UtilitySettings.ctwCarrierMarker=!UtilitySettings.ctwCarrierMarker;
        if(b.id==3)UtilitySettings.ctwLooseWoolMarker=!UtilitySettings.ctwLooseWoolMarker;
        UtilitySettings.save();initGui();
    }
    public void onGuiClosed(){UtilitySettings.save();}
}

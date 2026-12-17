package otl.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** CTF options: the flag carrier marker. */
public final class CtfSettings extends SettingsScreen {
    private final GuiScreen parent;
    public CtfSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "CTF";}
    protected String subtitle(){return "Capture the flag helpers.";}
    protected void buildPanel(){
        resetButton("ctf");
        panel.section("FLAG CARRIER");
        buttonList.add(new NeutralButton(1,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Carrier marker: "+(UtilitySettings.ctfCarrierMarker?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(3,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Loose flag marker: "+(UtilitySettings.ctfLooseFlagMarker?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(4,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Sky beam: "+(UtilitySettings.ctfBeam?"ON":"OFF"),false));
        panel.note("A bobbing arrow in the flag's colour over a carrier and over a flag lying on the ground. The sky beam marks only a flag worn on the carrier's head, in their nametag colour. Terrain hides all of them.");
        back(2);
    }
    protected void actionPerformed(GuiButton b){
        if(b.id==90){((ModuleReset)b).reset();initGui();return;}
        if(b.id==2){mc.displayGuiScreen(parent);return;}
        if(b.id==1)UtilitySettings.ctfCarrierMarker=!UtilitySettings.ctfCarrierMarker;
        if(b.id==3)UtilitySettings.ctfLooseFlagMarker=!UtilitySettings.ctfLooseFlagMarker;
        if(b.id==4)UtilitySettings.ctfBeam=!UtilitySettings.ctfBeam;
        UtilitySettings.save();initGui();
    }
    public void onGuiClosed(){UtilitySettings.save();}
}

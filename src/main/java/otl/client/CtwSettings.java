package otl.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** CTW options: centre-screen subtitles for wool events. */
public final class CtwSettings extends SettingsScreen {
    private final GuiScreen parent;
    public CtwSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "CTW";}
    protected String subtitle(){return "Capture the wool helpers.";}
    protected void buildPanel(){
        resetButton("ctw");
        panel.section("EVENT SUBTITLES");
        buttonList.add(new NeutralButton(1,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Picked up subtitle: "+(UtilitySettings.ctwPickupSubtitle?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(3,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Captured subtitle: "+(UtilitySettings.ctwCaptureSubtitle?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(4,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Hide in chat: "+(UtilitySettings.ctwHideChat?"ON":"OFF"),false));
        panel.note("Shows PGM's wool pickup and capture broadcasts as a subtitle in the wool's colour. Hide in chat stops those lines printing as well.");
        back(2);
    }
    protected void actionPerformed(GuiButton b){
        if(b.id==90){((ModuleReset)b).reset();initGui();return;}
        if(b.id==2){mc.displayGuiScreen(parent);return;}
        if(b.id==1)UtilitySettings.ctwPickupSubtitle=!UtilitySettings.ctwPickupSubtitle;
        if(b.id==3)UtilitySettings.ctwCaptureSubtitle=!UtilitySettings.ctwCaptureSubtitle;
        if(b.id==4)UtilitySettings.ctwHideChat=!UtilitySettings.ctwHideChat;
        UtilitySettings.save();initGui();
    }
    public void onGuiClosed(){UtilitySettings.save();}
}

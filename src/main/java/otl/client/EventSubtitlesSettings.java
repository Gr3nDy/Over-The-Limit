package otl.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** Event Subtitles options: action-bar subtitles for objective pickups and captures. */
public final class EventSubtitlesSettings extends SettingsScreen {
    private final GuiScreen parent;
    public EventSubtitlesSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "Event Subtitles";}
    protected String subtitle(){return "Pickup and capture broadcasts as a subtitle.";}
    protected void buildPanel(){
        resetButton("event_subtitles");
        panel.section("EVENT SUBTITLES");
        buttonList.add(new NeutralButton(1,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Picked up subtitle: "+(UtilitySettings.subtitlePickup?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(3,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Captured subtitle: "+(UtilitySettings.subtitleCapture?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(4,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Hide in chat: "+(UtilitySettings.subtitleHideChat?"ON":"OFF"),false));
        panel.note("Shows PGM's pickup and capture broadcasts (wools, flags, footballs, any gamemode) exactly as sent, colours included, as a small action-bar subtitle above the hotbar. Player chat and replies are never caught. Hide in chat stops those broadcasts printing as well. Drag the subtitle in the HUD editor to move it.");
        back(2);
    }
    protected void actionPerformed(GuiButton b){
        if(b.id==90){((ModuleReset)b).reset();initGui();return;}
        if(b.id==2){mc.displayGuiScreen(parent);return;}
        if(b.id==1)UtilitySettings.subtitlePickup=!UtilitySettings.subtitlePickup;
        if(b.id==3)UtilitySettings.subtitleCapture=!UtilitySettings.subtitleCapture;
        if(b.id==4)UtilitySettings.subtitleHideChat=!UtilitySettings.subtitleHideChat;
        UtilitySettings.save();initGui();
    }
    public void onGuiClosed(){UtilitySettings.save();}
}

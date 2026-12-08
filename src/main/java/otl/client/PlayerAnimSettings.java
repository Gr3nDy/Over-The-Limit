package otl.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import java.util.Locale;

/** Player Animation options. The emote and skateboard keys live in Controls. */
public final class PlayerAnimSettings extends SettingsScreen {
    private final GuiScreen parent;
    public PlayerAnimSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "Player Animation";}
    protected String subtitle(){return "Emotes and the skateboard. Nothing changes until you use them.";}
    protected void buildPanel(){
        resetButton("player_animation");
        panel.section("ANIMATION");
        buttonList.add(new NeutralButton(0,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Player Animation: "+(UtilitySettings.playerAnimation?"ON":"OFF"),false));
        panel.section("SKATEBOARD");
        buttonList.add(new NeutralButton(1,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Grind sparks: "+(UtilitySettings.skateSparks?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(2,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Combo popup: "+(UtilitySettings.skateScore?"ON":"OFF"),false));
        buttonList.add(new PresetSlider(3,panel.left(),panel.row(),panel.width(),"Combo size: ","%",PresetSlider.SIZE,UtilitySettings.skateComboScale,100,s->UtilitySettings.skateComboScale=s.getValueInt()));
        buttonList.add(new NeutralButton(5,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Skateboard deck...",false));
        back(4);
    }
    protected void actionPerformed(GuiButton b){
        if(b.id==90){((ModuleReset)b).reset();initGui();return;}
        if(b.id==3)return;
        if(b.id==4){mc.displayGuiScreen(parent);return;}
        if(b.id==5){mc.displayGuiScreen(new SkateboardSettings(this));return;}
        if(b.id==0)UtilitySettings.playerAnimation=!UtilitySettings.playerAnimation;
        if(b.id==1)UtilitySettings.skateSparks=!UtilitySettings.skateSparks;
        if(b.id==2)UtilitySettings.skateScore=!UtilitySettings.skateScore;
        UtilitySettings.save();initGui();
    }
    protected void mouseReleased(int x,int y,int state){super.mouseReleased(x,y,state);UtilitySettings.save();}
    public void onGuiClosed(){UtilitySettings.save();}
}

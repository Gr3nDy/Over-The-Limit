package otl.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** Boat HUD options: how faint the boat icon rests while facing anywhere but northwest. */
public final class BoatHudSettings extends SettingsScreen {
    private final GuiScreen parent;
    public BoatHudSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "Boat HUD";}
    protected String subtitle(){return "A boat icon that lights up facing northwest.";}
    protected void buildPanel(){
        resetButton("boat_hud");
        panel.section("INDICATOR");
        buttonList.add(new PresetSlider(1,panel.left(),panel.row(),panel.width(),"Opacity when not facing northwest: ","%",PresetSlider.PERCENT,UtilitySettings.boatHudOpacity,25,s->UtilitySettings.boatHudOpacity=s.getValueInt()));
        buttonList.add(new NeutralButton(3,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Only while holding a boat: "+(UtilitySettings.boatHudHoldingOnly?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(4,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Only while riding a boat: "+(UtilitySettings.boatHudRidingOnly?"ON":"OFF"),false));
        buttonList.add(new NeutralButton(5,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Northwest arrow: "+(UtilitySettings.boatHudArrow?"ON":"OFF"),false));
        buttonList.add(new PresetSlider(6,panel.left(),panel.row(),panel.width(),"Icon size: ","%",PresetSlider.SIZE,UtilitySettings.boatHudSize,100,s->UtilitySettings.boatHudSize=s.getValueInt()));
        panel.note("Placed boats always leave facing northwest in 1.8.9. This icon is full strength only while you face that way, and rests at the opacity above otherwise. The arrow always points northwest on the icon, and hides while you already face that way. Drag the icon in the HUD editor to move it.");
        back(2);
    }
    protected void actionPerformed(GuiButton b){
        if(b.id==90){((ModuleReset)b).reset();initGui();return;}
        if(b.id==1||b.id==6)return; // sliders persist on mouse release
        if(b.id==2){mc.displayGuiScreen(parent);return;}
        if(b.id==3)UtilitySettings.boatHudHoldingOnly=!UtilitySettings.boatHudHoldingOnly;
        if(b.id==4)UtilitySettings.boatHudRidingOnly=!UtilitySettings.boatHudRidingOnly;
        if(b.id==5)UtilitySettings.boatHudArrow=!UtilitySettings.boatHudArrow;
        UtilitySettings.save();initGui();
    }
    protected void mouseReleased(int mx,int my,int state){super.mouseReleased(mx,my,state);UtilitySettings.save();}
    public void onGuiClosed(){UtilitySettings.save();}
}

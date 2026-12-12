package otl.client.modules;

import net.minecraft.client.gui.GuiScreen;
import otl.client.BoatHudSettings;
import otl.client.OtlModule;
import otl.client.UtilitySettings;

/** Boat HUD: a boat icon at full strength only while facing northwest. */
public final class BoatHudModule extends OtlModule {
    public BoatHudModule(){super("boat_hud","Boat HUD","HUD",18);}
    public boolean enabled(){return UtilitySettings.boatHud;}
    public void setEnabled(boolean on){UtilitySettings.boatHud=on;}
    public void reset(){UtilitySettings.restore("boat_hud","boat_hud_opacity","boat_hud_size","boat_hud_holding_only","boat_hud_riding_only","boat_hud_arrow");}
    public GuiScreen settings(GuiScreen back){return new BoatHudSettings(back);}
}

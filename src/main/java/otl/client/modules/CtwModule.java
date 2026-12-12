package otl.client.modules;

import net.minecraft.client.gui.GuiScreen;
import otl.client.CtwSettings;
import otl.client.OtlModule;
import otl.client.UtilitySettings;

/** CTW: capture the wool helpers. Starts with subtitles for wool pickups and captures. */
public final class CtwModule extends OtlModule {
    public CtwModule(){super("ctw","CTW","VISUAL",17);}
    public boolean enabled(){return UtilitySettings.ctw;}
    public void setEnabled(boolean on){UtilitySettings.ctw=on;}
    public void reset(){UtilitySettings.restore("ctw","ctw_pickup_subtitle","ctw_capture_subtitle","ctw_hide_chat");}
    public GuiScreen settings(GuiScreen back){return new CtwSettings(back);}
}

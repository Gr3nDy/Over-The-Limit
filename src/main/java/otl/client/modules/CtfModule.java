package otl.client.modules;

import net.minecraft.client.gui.GuiScreen;
import otl.client.CtfSettings;
import otl.client.OtlModule;
import otl.client.UtilitySettings;

/** CTF: capture the flag helpers. Starts with an indicator over whoever carries a flag. */
public final class CtfModule extends OtlModule {
    public CtfModule(){super("ctf","CTF","VISUAL",16);}
    public boolean enabled(){return UtilitySettings.ctf;}
    public void setEnabled(boolean on){UtilitySettings.ctf=on;}
    public void reset(){UtilitySettings.restore("ctf","ctf_carrier_marker","ctf_loose_flag_marker","ctf_beam");}
    public GuiScreen settings(GuiScreen back){return new CtfSettings(back);}
}

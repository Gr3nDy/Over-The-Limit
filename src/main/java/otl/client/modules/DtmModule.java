package otl.client.modules;

import net.minecraft.client.gui.GuiScreen;
import otl.client.DtmSettings;
import otl.client.OtlModule;
import otl.client.UtilitySettings;

/** DTM: markers over the monument blocks that have to be destroyed. */
public final class DtmModule extends OtlModule {
    public DtmModule(){super("dtm","DTM","VISUAL",19);}
    public boolean enabled(){return UtilitySettings.dtm;}
    public void setEnabled(boolean on){UtilitySettings.dtm=on;}
    public void reset(){UtilitySettings.restore("dtm","dtm_arrow","dtm_beam","dtm_outline","dtm_outline_color","dtm_outline_pad");}
    public GuiScreen settings(GuiScreen back){return new DtmSettings(back);}
}

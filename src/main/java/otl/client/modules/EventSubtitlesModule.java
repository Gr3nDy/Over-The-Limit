package otl.client.modules;

import net.minecraft.client.gui.GuiScreen;
import otl.client.EventSubtitlesSettings;
import otl.client.OtlModule;
import otl.client.UtilitySettings;

/** Event Subtitles: PGM's pickup and capture broadcasts as action-bar subtitles, in any gamemode. */
public final class EventSubtitlesModule extends OtlModule {
    public EventSubtitlesModule(){super("event_subtitles","Event Subtitles","VISUAL",17);}
    public boolean enabled(){return UtilitySettings.subtitles;}
    public void setEnabled(boolean on){UtilitySettings.subtitles=on;}
    public void reset(){UtilitySettings.restore("subtitles","subtitle_pickup","subtitle_capture","subtitle_hide_chat");}
    public GuiScreen settings(GuiScreen back){return new EventSubtitlesSettings(back);}
}

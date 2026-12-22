package otl.client.modules;

import net.minecraft.client.gui.GuiScreen;
import otl.client.AutovoteSettings;
import otl.client.OtlModule;
import otl.client.UtilitySettings;

/** Autovote: votes for its favorite maps and/or one random map, then optionally unvotes them. */
public final class AutovoteModule extends OtlModule {
    public AutovoteModule() { super("autovote", "Autovote", "MECHANIC", 88); }
    public boolean enabled() { return UtilitySettings.autovote; }
    public void setEnabled(boolean on) { UtilitySettings.autovote = on; }
    public GuiScreen settings(GuiScreen back) { return new AutovoteSettings(back); }
    public void reset() { UtilitySettings.restore("autovote","auto_vote_favorites","auto_vote_random","auto_unvote","auto_unvote_delay","auto_vote_afk_messages"); }
}

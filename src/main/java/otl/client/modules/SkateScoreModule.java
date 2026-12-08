package otl.client.modules;

import otl.client.OtlModule;
import otl.client.UtilitySettings;

/** Trick name and combo chain popup shown while riding the skateboard. */
public final class SkateScoreModule extends OtlModule {
    public SkateScoreModule() { super("skate_score", "Skate Combo", "HUD", 12); }
    public boolean enabled() { return UtilitySettings.skateScore; }
    public void setEnabled(boolean on) { UtilitySettings.skateScore = on; }
    public void reset() { UtilitySettings.restore("skate_score"); }
}

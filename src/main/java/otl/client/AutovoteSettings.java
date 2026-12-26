package otl.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** Autovote options: which maps to vote for, and whether the votes are taken back afterwards. */
public final class AutovoteSettings extends SettingsScreen {
    private final GuiScreen parent;
    public AutovoteSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "Autovote";}
    protected String subtitle(){return "Votes for your favorite maps and one random, then unvotes them.";}
    protected void buildPanel(){
        resetButton("autovote");
        panel.section("PICKS");
        buttonList.add(new NeutralButton(0,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Autovote: "+state(UtilitySettings.autovote),false));
        buttonList.add(new NeutralButton(1,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Vote all favorites: "+state(UtilitySettings.autoVoteFavorites),false));
        buttonList.add(new NeutralButton(2,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Vote one random map: "+state(UtilitySettings.autoVoteRandom),false));
        panel.note("Favorites are the starred maps in the Map Gallery.");
        panel.section("OBSERVER");
        buttonList.add(new NeutralButton(3,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"AFK messages: "+state(UtilitySettings.autoVoteAfkMessages),false));
        panel.note("In observer, 10 minutes without moving pauses autovote until you move again.");
        panel.section("UNVOTE");
        buttonList.add(new NeutralButton(4,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Unvote after voting: "+state(UtilitySettings.autoUnvote),false));
        buttonList.add(new PresetSlider(5,panel.left(),panel.row(),panel.width(),"Unvote after: "," ms",PresetSlider.UNVOTE,UtilitySettings.autoUnvoteDelay,4000,s->UtilitySettings.autoUnvoteDelay=s.getValueInt()));
        panel.note("Voting pays out raindrops; the unvote keeps them and holds no map. Observers always unvote after voting.");
        back(6);
    }
    private String state(boolean on){return on?"ON":"OFF";}
    protected void actionPerformed(GuiButton b){
        if(b.id==90){((ModuleReset)b).reset();initGui();return;}
        if(b.id==5)return; // sliders persist on mouse release
        if(b.id==6){mc.displayGuiScreen(parent);return;}
        if(b.id==0)UtilitySettings.autovote=!UtilitySettings.autovote;
        if(b.id==1)UtilitySettings.autoVoteFavorites=!UtilitySettings.autoVoteFavorites;
        if(b.id==2)UtilitySettings.autoVoteRandom=!UtilitySettings.autoVoteRandom;
        if(b.id==3)UtilitySettings.autoVoteAfkMessages=!UtilitySettings.autoVoteAfkMessages;
        if(b.id==4)UtilitySettings.autoUnvote=!UtilitySettings.autoUnvote;
        UtilitySettings.save();initGui();
    }
    protected void mouseReleased(int mx,int my,int state){super.mouseReleased(mx,my,state);UtilitySettings.save();}
    public void onGuiClosed(){UtilitySettings.save();}
}

package otl.client;

import net.minecraft.client.gui.*;
import java.io.IOException;

public final class BowOptimizerSettings extends SettingsScreen {
    private final GuiScreen parent;
    private int page;
    private final GuiTextField[] trailFields=new GuiTextField[2];
    public BowOptimizerSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "Bow Optimizer";}
    protected String subtitle(){return "Accuracy = server-reported player hits / shots.";}
    protected void buildPanel(){
        java.util.Arrays.fill(trailFields,null);
        resetButton("bow_optimizer");
        buttonList.add(new NeutralButton(0,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Bow Optimizer: "+(UtilitySettings.bowOptimizer?"ON":"OFF"),false));
        int tabs=panel.row(18);
        buttonList.add(new NeutralButton(20,panel.columnX(2,0),tabs,panel.columnWidth(2),18,"General",page==0));
        buttonList.add(new NeutralButton(21,panel.columnX(2,1),tabs,panel.columnWidth(2),18,"Bow Accuracy",page==1));
        if(page==0){
            panel.section("FEEDBACK");
            buttonList.add(new NeutralButton(1,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Optimization: "+(UtilitySettings.bowOptimization?"ON":"OFF"),false));
            buttonList.add(new NeutralButton(17,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Arrow trail: "+(UtilitySettings.bowArrowTrail?"ON":"OFF"),false));
            buttonList.add(new NeutralButton(18,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Hide arrow particles: "+(UtilitySettings.bowHideArrowParticles?"ON":"OFF"),false));
            panel.note("Arrow trail draws a thin line behind a flying arrow. Hide arrow particles removes the vanilla critical sparkle close to an arrow; melee crits stay.");
            panel.section("ARROW TRAIL COLORS");
            trailField(0,"Your arrows",UtilitySettings.bowOwnTrailColor);
            trailField(1,"Other players' arrows",UtilitySettings.bowOtherTrailColor);
            panel.note("Pick a color or enter a custom hex value. Nametag color is the default.");
            buttonList.add(new NeutralButton(8,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Bow Hit Sound: "+(UtilitySettings.bowHitSound?"ON":"OFF"),false));
            buttonList.add(new NeutralButton(14,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Bow-Kill Sound: "+(UtilitySettings.bowKillSound?"ON":"OFF"),false));
            buttonList.add(new NeutralButton(9,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Hit Marker: "+(UtilitySettings.bowHitMarker?"ON":"OFF"),false));
            buttonList.add(new NeutralButton(19,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Charge Bar: "+(UtilitySettings.bowChargeBar?"ON":"OFF"),false));
            buttonList.add(new PresetSlider(10,panel.left(),panel.row(),panel.width(),"Hit marker size: ","%",PresetSlider.HIT_SIZE,UtilitySettings.bowHitMarkerSize,100,s->UtilitySettings.bowHitMarkerSize=s.getValueInt()));
        }else{
            panel.section("ACCURACY READOUT");
            buttonList.add(new NeutralButton(2,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Live Bow Accuracy: "+(UtilitySettings.bowAccuracy?"ON":"OFF"),false));
            int row=panel.row();
            buttonList.add(new PresetSlider(3,panel.columnX(2,0),row,panel.columnWidth(2),"Background: ","%",PresetSlider.PERCENT,UtilitySettings.bowAccuracyOpacity,25,s->UtilitySettings.bowAccuracyOpacity=s.getValueInt()));
            buttonList.add(new PresetSlider(5,panel.columnX(2,1),row,panel.columnWidth(2),"Size: ","%",PresetSlider.SIZE,UtilitySettings.bowAccuracySize,100,s->UtilitySettings.bowAccuracySize=s.getValueInt()));
            row=panel.choice();
            buttonList.add(new ChoiceButton(this,4,panel.columnX(2,0),row,panel.columnWidth(2),"Decimal places",new String[]{"0","1","2"},UtilitySettings.bowAccuracyDecimals,v->UtilitySettings.bowAccuracyDecimals=v));
            buttonList.add(new NeutralButton(11,panel.columnX(2,1),row,panel.columnWidth(2),BedrockTokens.CONTROL_H,"Prefix: "+(UtilitySettings.bowAccuracyPrefix?"ON":"OFF"),false));
            row=panel.row();
            buttonList.add(new PresetSlider(15,panel.columnX(2,0),row,panel.columnWidth(2),"Fade In: ","%",PresetSlider.PERCENT,UtilitySettings.bowAccuracyFadeIn,0,s->UtilitySettings.bowAccuracyFadeIn=s.getValueInt()));
            buttonList.add(new PresetSlider(16,panel.columnX(2,1),row,panel.columnWidth(2),"Fade Out: ","%",PresetSlider.PERCENT,UtilitySettings.bowAccuracyFadeOut,50,s->UtilitySettings.bowAccuracyFadeOut=s.getValueInt()));
            buttonList.add(new ChoiceButton(this,12,panel.left(),panel.choice(),panel.width(),"Mode",java.util.Arrays.stream(BowAccuracy.Mode.values()).map(v->v.label).toArray(String[]::new),UtilitySettings.bowAccuracyMode.ordinal(),v->UtilitySettings.bowAccuracyMode=BowAccuracy.Mode.values()[v]));
            buttonList.add(new NeutralButton(13,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Animate Percentage: "+(UtilitySettings.bowAccuracyAnimate?"ON":"OFF"),false));
        }
        pin(new NeutralButton(6,actionX(),footerY(),110,BedrockTokens.CONTROL_H,"Reset HUD position",false));
        back(7);
    }
    private void trailField(int index,String label,int rgb){
        buttonList.add(new NeutralButton(30+index,panel.left(),panel.row(),panel.width(),BedrockTokens.CONTROL_H,"Pick color: "+label,false));
        int y=panel.label("Custom hex");
        GuiTextField field=new GuiTextField(30+index,fontRendererObj,panelX()+panelW()-82,y+1,65,18);
        field.setMaxStringLength(7);
        field.setText(rgb<0?"":String.format("#%06X",rgb));
        trailFields[index]=field;
    }
    static int trailColorInput(String text){
        if(text.isEmpty())return -1;
        if(!text.matches("#?[0-9a-fA-F]{6}"))return -2;
        return Integer.parseInt(text.startsWith("#")?text.substring(1):text,16);
    }
    @Override protected void drawOverlay(int mx,int my,float partial){
        for(GuiTextField field:trailFields)if(field!=null){
            field.setTextColor(trailColorInput(field.getText())==-2?0xFF5555:0xFFFFFF);
            field.drawTextBox();
        }
    }
    @Override protected void mouseClicked(int x,int y,int button)throws IOException{
        for(GuiTextField field:trailFields)if(field!=null){
            if(y>=contentTop()&&y<contentBottom())field.mouseClicked(x,y,button);
            else field.setFocused(false);
        }
        super.mouseClicked(x,y,button);
    }
    @Override protected void keyTyped(char typed,int key)throws IOException{
        for(int i=0;i<trailFields.length;i++){
            GuiTextField field=trailFields[i];
            if(field==null||!field.isFocused()||key==1)continue;
            if(field.textboxKeyTyped(typed,key)){
                int rgb=trailColorInput(field.getText());
                if(rgb>=-1){
                    if(i==0)UtilitySettings.bowOwnTrailColor=rgb;
                    else UtilitySettings.bowOtherTrailColor=rgb;
                }
            }
            return;
        }
        super.keyTyped(typed,key);
    }
    protected void actionPerformed(GuiButton button){
        if(button.id==30||button.id==31){mc.displayGuiScreen(new ColorSwatches(this,button.id-27));return;}
        if(button.id==90){((ModuleReset)button).reset();initGui();return;}
        if(button.id==3||button.id==5||button.id==10||button.id==15||button.id==16)return;
        if(button.id==20||button.id==21){page=button.id-20;initGui();return;}
        if(button.id==7){mc.displayGuiScreen(parent);return;}
        if(button.id==0){UtilitySettings.bowOptimizer=!UtilitySettings.bowOptimizer;BowOptimizer.INSTANCE.echoes.clear();BowAccuracy.INSTANCE.reset();}
        if(button.id==1){UtilitySettings.bowOptimization=!UtilitySettings.bowOptimization;BowOptimizer.INSTANCE.echoes.clear();}
        if(button.id==17)UtilitySettings.bowArrowTrail=!UtilitySettings.bowArrowTrail;
        if(button.id==18)UtilitySettings.bowHideArrowParticles=!UtilitySettings.bowHideArrowParticles;
        if(button.id==2){UtilitySettings.bowAccuracy=!UtilitySettings.bowAccuracy;BowAccuracy.INSTANCE.reset();}
        if(button.id==4)UtilitySettings.bowAccuracyDecimals=(UtilitySettings.bowAccuracyDecimals+1)%3;
        if(button.id==11)UtilitySettings.bowAccuracyPrefix=!UtilitySettings.bowAccuracyPrefix;
        if(button.id==12)UtilitySettings.bowAccuracyMode=BowAccuracy.Mode.values()[(UtilitySettings.bowAccuracyMode.ordinal()+1)%BowAccuracy.Mode.values().length];
        if(button.id==13)UtilitySettings.bowAccuracyAnimate=!UtilitySettings.bowAccuracyAnimate;
        if(button.id==6)UtilitySettings.hudPositions.remove(HudLayout.BOW);
        if(button.id==8){UtilitySettings.bowHitSound=!UtilitySettings.bowHitSound;BowAccuracy.INSTANCE.feedback.clear();}
        if(button.id==14)UtilitySettings.bowKillSound=!UtilitySettings.bowKillSound;
        if(button.id==9){UtilitySettings.bowHitMarker=!UtilitySettings.bowHitMarker;BowAccuracy.INSTANCE.feedback.clear();}
        if(button.id==19)UtilitySettings.bowChargeBar=!UtilitySettings.bowChargeBar;
        UtilitySettings.save();initGui();
    }
    protected void mouseReleased(int x,int y,int state){super.mouseReleased(x,y,state);UtilitySettings.save();}
    public void onGuiClosed(){UtilitySettings.save();}
}

package otl.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * Deck picker: the four skins as selectable rows, with the real mesh drawn live above them so a
 * deck can be judged before it is worn.
 *
 * <p>The preview is the same geometry the game renders under the player, turned to a 3/4 view, so
 * what the card shows is exactly what the board looks like while riding.
 */
public final class SkateboardSettings extends SettingsScreen {
    /** The preview card, sized to the board rather than the panel: a long thin deck cannot fill
     *  a full-width strip without shrinking to nothing. */
    static final int PREVIEW_W=170,PREVIEW_H=100;
    /**
     * The mesh is 0.81 m long and 0.22 m wide, so a three-quarter view is what shows the graphic
     * and the trucks at once. At this tip and turn it projects 0.62 x 0.50 m; 170 px/m fills the
     * card with a few pixels to spare.
     */
    static final float PREVIEW_SCALE=170f;
    /** Tipped forward first, then turned, so the deck's length lies across the card. */
    static final float PREVIEW_PITCH=45f,PREVIEW_YAW=55f;
    /** The mesh keeps its wheels at Y=0; the tipped projection centres at this height instead. */
    static final float PREVIEW_LIFT=-0.0836f;
    private static final int FIRST_DECK=10,BACK=20;

    private final GuiScreen parent;
    private int cardX,cardY,cardW,cardH;

    public SkateboardSettings(GuiScreen parent){this.parent=parent;}
    public boolean doesGuiPauseGame(){return false;}
    protected String title(){return "Skateboard";}
    protected String subtitle(){return "Pick a deck. Other OTL players see it while you ride.";}

    protected void buildPanel(){
        resetButton("player_animation");
        panel.section("PREVIEW");
        int y=panel.row(PREVIEW_H);
        cardW=PREVIEW_W;cardH=PREVIEW_H;
        cardX=panel.left()+(panel.width()-cardW)/2;cardY=y;
        panel.section("DECKS");
        for(int i=0;i<SkateboardSkins.COUNT;i++)
            buttonList.add(new NeutralButton(FIRST_DECK+i,panel.left(),panel.row(),panel.width(),
                BedrockTokens.CONTROL_H,
                SkateboardSkins.name(i)+(i==SkateboardSkins.skin()?"  (worn)":""),i==SkateboardSkins.skin()));
        panel.note("/skateboard opens this menu; add a deck name to switch straight away.");
        back(BACK);
    }

    protected void drawContent(int mx,int my,float partial){
        BedrockUi.inset(cardX,cardY,cardW,cardH);
        // Hovering the card turns the board, so the deck's other side can be checked too.
        float yaw=PREVIEW_YAW;
        if(BedrockUi.hit(mx,my,cardX,cardY,cardW,cardH))
            yaw+=Math.max(-30f,Math.min(30f,(mx-(cardX+cardW/2f))/cardW*60f));
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        try{
            int pick=SkateboardSkins.skin();
            boolean ride=SkateboardSkins.isRide(pick);
            float scale=ride?SkateboardSkins.rideScale(pick):PREVIEW_SCALE;
            float lift=ride?SkateboardSkins.rideLift(pick):PREVIEW_LIFT;
            // The mesh keeps its wheels at Y=0, so the lift is what centres it in the card.
            net.minecraft.client.renderer.GlStateManager.translate(
                cardX+cardW/2f,cardY+cardH/2f+lift*scale,64f);
            net.minecraft.client.renderer.GlStateManager.scale(scale,scale,scale);
            ObjSkateboard.renderPreview(pick,ride?SkateboardSkins.ridePitch(pick):PREVIEW_PITCH,yaw);
        }finally{
            net.minecraft.client.renderer.GlStateManager.popMatrix();
        }
        BedrockUi.plainCentered(fontRendererObj,"Ride: "+SkateboardSkins.name(SkateboardSkins.skin()),
            cardX+cardW/2,cardY+cardH-11,BedrockUi.TEXT);
    }

    protected void actionPerformed(GuiButton b){
        if(b.id==90){((ModuleReset)b).reset();initGui();return;}
        if(b.id==BACK){mc.displayGuiScreen(parent);return;}
        int deck=b.id-FIRST_DECK;
        if(deck<0||deck>=SkateboardSkins.COUNT)return;
        UtilitySettings.skateSkin=deck;
        UtilitySettings.save();
        initGui();
    }

    protected void mouseReleased(int x,int y,int state){super.mouseReleased(x,y,state);UtilitySettings.save();}
    public void onGuiClosed(){UtilitySettings.save();}
}

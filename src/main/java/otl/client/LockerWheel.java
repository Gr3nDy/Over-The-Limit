package otl.client;

import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * The hold-N wheel: the eight loadout slots on a ring. The pointer picks a slot, and letting go
 * puts that deck on and mounts the board; letting go in the middle stows the board instead.
 *
 * <p>A screen never hears a key go up, so the release is polled in {@link #updateScreen()}, after
 * the last frame has already worked out which slot the pointer was over.
 */
final class LockerWheel extends GuiScreen {
    private static final int TILE=34,RING=76,DEAD=30;
    private final int keyCode;
    /** Deck thumbnails actually shipped; a missing bake shows the default deck. */
    private boolean[] present;
    /** The slot the pointer is over, or -1 for the middle. Only trusted once a frame has drawn. */
    private int hover=-1;
    private boolean drawn;

    private LockerWheel(int keyCode){this.keyCode=keyCode;}

    /** Opens the wheel while the key is held; it means nothing unless the player can ride. */
    static void open(Minecraft mc,int keyCode){
        UtilitySettings.load();
        if(keyCode<=0||mc==null||mc.thePlayer==null||mc.currentScreen!=null)return;
        if(!UtilitySettings.playerAnimation||mc.thePlayer.isRiding())return;
        mc.displayGuiScreen(new LockerWheel(keyCode));
    }

    @Override public boolean doesGuiPauseGame(){return false;}
    @Override public void initGui(){
        present=new boolean[SkateboardSkins.COUNT];
        for(int i=0;i<present.length;i++)present[i]=SkateboardSkins.hasThumbnail(mc,i);
    }
    @Override protected void keyTyped(char c,int key)throws IOException{
        if(key==Keyboard.KEY_ESCAPE){mc.displayGuiScreen(null);return;}
        super.keyTyped(c,key);
    }
    @Override public void updateScreen(){
        // Before the first draw no slot has been picked yet, so a very fast tap changes nothing.
        if(!drawn)return;
        if(keyCode>0&&Keyboard.isKeyDown(keyCode))return;
        commit();
    }
    private void commit(){
        Minecraft mc=MinecraftAccess.get();
        int deck=hover>=0?Loadout.slots[hover]:Loadout.EMPTY;
        mc.displayGuiScreen(null);
        if(deck<0){PlayerAnim.stow(mc);return;}
        UtilitySettings.skateSkin=deck;
        UtilitySettings.save();
        PlayerAnim.mount(mc);
    }

    @Override public void drawScreen(int mx,int my,float partial){
        drawn=true;
        drawRect(0,0,width,height,0x70000000);
        int cx=width/2,cy=height/2;
        hover=pick(mx,my,cx,cy);
        int[] art=LockerLayout.fit(TILE-8,TILE-8);
        for(int i=0;i<Loadout.SLOTS;i++){
            int tx=cx+tileX(i)-TILE/2,ty=cy+tileY(i)-TILE/2,deck=Loadout.slots[i];
            BedrockUi.menuSkin(i==hover?4:3,tx,ty,TILE,TILE);
            if(deck<0){
                BedrockUi.plainCentered(fontRendererObj,String.valueOf(i+1),tx+TILE/2,
                    ty+TILE/2-fontRendererObj.FONT_HEIGHT/2,BedrockUi.DIM);
                continue;
            }
            int shown=Math.max(0,Math.min(SkateboardSkins.COUNT-1,deck));
            BedrockUi.deckArt(SkateboardSkins.fallback(shown,present[shown]),
                tx+(TILE-art[0])/2,ty+(TILE-art[1])/2,art[0],art[1]);
            if(i==hover)BedrockUi.outline(tx,ty,TILE,TILE,BedrockTokens.STATE_ENABLED);
        }
        // The middle is "put it away", so the hub says which rather than leaving it to guesswork.
        int deck=hover>=0?Loadout.slots[hover]:Loadout.EMPTY;
        BedrockUi.rounded(cx-30,cy-10,60,20,0xC0000000);
        BedrockUi.plainCentered(fontRendererObj,deck<0?"STOW":SkateboardSkins.name(deck),cx,
            cy-fontRendererObj.FONT_HEIGHT/2,deck<0?BedrockUi.DIM:BedrockUi.TEXT);
        super.drawScreen(mx,my,partial);
    }

    /** The slot the pointer points at, or -1 while it is still in the dead zone. */
    private static int pick(int mx,int my,int cx,int cy){
        int dx=mx-cx,dy=my-cy;
        if(dx*dx+dy*dy<DEAD*DEAD)return -1;
        // The ring starts at the top and runs clockwise, the same order tileX/tileY place them.
        double angle=Math.atan2(dy,dx)+Math.PI/2;
        return Math.floorMod((int)Math.round(angle/(Math.PI/4)),Loadout.SLOTS);
    }
    private static int tileX(int index){
        return (int)Math.round(RING*Math.cos(Math.toRadians(-90+45*index)));
    }
    private static int tileY(int index){
        return (int)Math.round(RING*Math.sin(Math.toRadians(-90+45*index)));
    }
}

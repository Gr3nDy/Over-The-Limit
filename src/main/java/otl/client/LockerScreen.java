package otl.client;

import java.io.IOException;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;

/**
 * The Locker: what the player is wearing, one category at a time.
 *
 * <p>Only skateboards exist so far, so the rail holds one entry. Pressing a card wears that deck
 * and starts a drag, so the same gesture also fills a loadout slot; a filled slot can be dragged
 * onto another (the two swap) or emptied with the trash in its corner. Thumbnails and labels are
 * baked by {@code mockups/render-locker.py}; the well above the cards is the real mesh, so a deck
 * is judged on the same geometry the game draws.
 */
final class LockerScreen extends GuiScreen {
    /** The well is 96 px tall and the tipped board projects 0.50 m, so 180 px/m fills it. */
    private static final float PREVIEW_SCALE=180f;
    private final GuiScreen parent;
    private LockerLayout lay;
    /** Deck thumbnails actually shipped; a missing PNG draws the default instead of the checker. */
    private boolean[] present;
    /** The deck being dragged, and the slot it came from (-1 for the library); -1 when idle. */
    private int dragDeck=-1,dragFrom=-1;

    LockerScreen(GuiScreen parent){this.parent=parent;}
    @Override public boolean doesGuiPauseGame(){return false;}
    @Override public void initGui(){
        UtilitySettings.load();
        lay=LockerLayout.of(width,height,SkateboardSkins.COUNT);
        buttonList.clear();
        dragDeck=-1;dragFrom=-1;
        present=new boolean[SkateboardSkins.COUNT];
        for(int i=0;i<present.length;i++)present[i]=SkateboardSkins.hasThumbnail(mc,i);
    }
    private int art(int index){return SkateboardSkins.fallback(index,present[index]);}

    @Override protected void keyTyped(char c,int key)throws IOException{
        if(key==Keyboard.KEY_ESCAPE||key==mc.gameSettings.keyBindInventory.getKeyCode()){
            mc.displayGuiScreen(parent);
            return;
        }
        super.keyTyped(c,key);
    }
    @Override protected void mouseClicked(int mx,int my,int button)throws IOException{
        if(button!=0){super.mouseClicked(mx,my,button);return;}
        if(BedrockUi.hit(mx,my,lay.x+lay.w-22,lay.y+6,16,16)){mc.displayGuiScreen(parent);return;}
        int slot=slotAt(mx,my);
        if(slot>=0){
            if(Loadout.slots[slot]<0)return;                       // nothing in an empty slot to drag
            // The trash sits in the slot's corner; taking a deck out must not also start a drag.
            if(lay.trashFits()&&BedrockUi.hit(mx,my,lay.trashX(slot),lay.trashY(slot),
                LockerLayout.TRASH,LockerLayout.TRASH)){
                Loadout.clear(Loadout.slots,slot);
                UtilitySettings.save();
                return;
            }
            dragDeck=Loadout.slots[slot];
            dragFrom=slot;
            return;
        }
        int card=deckAt(mx,my);
        if(card>=0){
            wear(card);
            dragDeck=card;
            dragFrom=-1;
            return;
        }
        super.mouseClicked(mx,my,button);
    }
    @Override protected void mouseReleased(int mx,int my,int button){
        if(button==0&&dragDeck>=0){
            int target=slotAt(mx,my);
            if(target>=0){
                Loadout.place(Loadout.slots,dragDeck,target,dragFrom);
                UtilitySettings.save();
            }
            dragDeck=-1;dragFrom=-1;
        }
        super.mouseReleased(mx,my,button);
    }
    /** Wear a deck, and keep it somewhere the wheel can reach it. */
    private void wear(int deck){
        UtilitySettings.skateSkin=deck;
        Loadout.wear(Loadout.slots,deck);
        UtilitySettings.save();
    }
    /** The deck card under the cursor, or -1. Hovering previews; pressing wears. */
    private int deckAt(int mx,int my){
        for(int i=0;i<SkateboardSkins.COUNT;i++)
            if(BedrockUi.hit(mx,my,lay.cardX(i),lay.cardY(i),lay.cardW(),lay.cardH()))return i;
        return -1;
    }
    private int slotAt(int mx,int my){
        for(int i=0;i<Loadout.SLOTS;i++)
            if(BedrockUi.hit(mx,my,lay.slotX(i),lay.slotY(i),lay.slot(),lay.slot()))return i;
        return -1;
    }
    @Override public void onGuiClosed(){UtilitySettings.save();}

    @Override public void drawScreen(int mx,int my,float partial){
        drawRect(0,0,width,height,0x10000000);
        BedrockUi.menuSkin(0,lay.x,lay.y,lay.w,lay.h);
        int hovered=deckAt(mx,my);
        drawSidebar(mx,my);
        drawHeader(mx,my);
        drawPreview(dragDeck>=0?dragDeck:hovered>=0?hovered:SkateboardSkins.skin());
        drawCards(mx,my,hovered);
        drawLoadout(mx,my);
        if(dragDeck>=0)drawGhost(mx,my);
        super.drawScreen(mx,my,partial);
    }

    private void drawSidebar(int mx,int my){
        BedrockUi.menuSkin(1,lay.x+1,lay.y+1,LockerLayout.SIDE-1,lay.h-2);
        BedrockUi.menuLogo(lay.x+7,lay.y+4);
        int top=lay.y+56;
        boolean hot=BedrockUi.hit(mx,my,lay.x+4,top-3,LockerLayout.SIDE-8,18);
        if(hot)BedrockUi.menuSkin(7,lay.x+4,top-3,LockerLayout.SIDE-8,18);
        BedrockUi.menuText("locker_skateboards",11,lay.x+LockerLayout.SIDE/2,top+5,
            LockerLayout.SIDE-26);
    }

    private void drawHeader(int mx,int my){
        BedrockUi.menuSkin(6,lay.bodyX()-3,lay.y+4,lay.bodyW()+5,28);
        BedrockUi.menuText("locker_title",9,lay.bodyX()+36,lay.y+18,64);
        BedrockUi.menuSkin(6,lay.x+lay.w-22,lay.y+6,16,16);
        BedrockUi.menuIcon(3,lay.x+lay.w-22,lay.y+6,BedrockUi.hit(mx,my,lay.x+lay.w-22,lay.y+6,16,16));
    }

    private void drawPreview(int skin){
        BedrockUi.menuSkin(5,lay.bodyX(),lay.previewY(),lay.deckW(),lay.previewH());
        boolean ride=SkateboardSkins.isRide(skin);
        float scale=ride?SkateboardSkins.rideScale(skin):PREVIEW_SCALE;
        GlStateManager.pushMatrix();
        try{
            // The mesh keeps its wheels at Y=0, so the lift is what centres it in the well.
            GlStateManager.translate(lay.bodyX()+lay.deckW()/2f,
                lay.previewY()+lay.previewH()/2f+(ride?SkateboardSkins.rideLift(skin):SkateboardSettings.PREVIEW_LIFT)*scale,64f);
            GlStateManager.scale(scale,scale,scale);
            ObjSkateboard.renderPreview(skin,ride?SkateboardSkins.ridePitch(skin):SkateboardSettings.PREVIEW_PITCH,
                SkateboardSettings.PREVIEW_YAW);
        }finally{
            GlStateManager.popMatrix();
        }
    }

    private void drawCards(int mx,int my,int hovered){
        int[] thumb=lay.art();
        for(int i=0;i<SkateboardSkins.COUNT;i++){
            int cx=lay.cardX(i),cy=lay.cardY(i),cw=lay.cardW(),ch=lay.cardH();
            BedrockUi.menuSkin(i==hovered?4:3,cx,cy,cw,ch);
            // A green rim says which deck is on; a filled card would drown the art.
            if(i==SkateboardSkins.skin())BedrockUi.outline(cx,cy,cw,ch,BedrockTokens.STATE_ENABLED);
            BedrockUi.deckArt(art(i),cx+(cw-thumb[0])/2,cy+(ch-LockerLayout.NAME_BAND-thumb[1])/2,
                thumb[0],thumb[1]);
            String name=SkateboardSkins.name(i);
            BedrockUi.menuText("deck_"+name,name.length(),cx+cw/2,cy+ch-8,cw-10);
        }
    }

    private void drawLoadout(int mx,int my){
        int left=lay.loadX(),top=lay.previewY(),bottom=lay.cardBottom(),size=lay.loadoutW();
        BedrockUi.menuText("locker_loadout",7,left+size/2,lay.loadLabelY(),size);
        BedrockUi.menuSkin(2,left,top,size,bottom-top);
        int slot=lay.slot(),hovered=slotAt(mx,my);
        int[] thumb=lay.slotArt();
        for(int i=0;i<Loadout.SLOTS;i++){
            int sx=lay.slotX(i),sy=lay.slotY(i),deck=Loadout.slots[i];
            BedrockUi.menuSkin(i==hovered&&deck>=0?4:3,sx,sy,slot,slot);
            if(deck<0){
                BedrockUi.plainCentered(fontRendererObj,String.valueOf(i+1),
                    sx+slot/2,sy+slot/2-4,BedrockUi.DIM);
                continue;
            }
            BedrockUi.deckArt(art(deck),sx+(slot-thumb[0])/2,sy+(slot-thumb[1])/2,thumb[0],thumb[1]);
            if(i==hovered){
                // The deck can be dragged out or binned; both start from the slot's own face.
                if(lay.trashFits()){
                    drawRect(lay.trashX(i)-1,lay.trashY(i)-1,lay.trashX(i)+LockerLayout.TRASH+1,
                        lay.trashY(i)+LockerLayout.TRASH+1,0xC0000000);
                    BedrockUi.menuIcon(5,lay.trashX(i),lay.trashY(i),true);
                }
                if(dragDeck>=0)BedrockUi.outline(sx,sy,slot,slot,BedrockTokens.STATE_ENABLED);
            }
        }
    }

    /** The deck under the cursor while it is dragged, so the drop has something to aim at. */
    private void drawGhost(int mx,int my){
        int[] size=LockerLayout.fit(34,44);
        BedrockUi.deckArt(art(dragDeck),mx-size[0]/2,my-size[1]/2,size[0],size[1]);
    }
}

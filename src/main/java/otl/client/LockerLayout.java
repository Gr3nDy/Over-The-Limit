package otl.client;

/**
 * The Locker's geometry, kept out of {@link LockerScreen} so the numbers that decide whether the
 * preview, the cards and the loadout fit can be checked without a game window.
 *
 * <p>Everything derives from the panel rect: the slot size comes from the column height, and the
 * deck grid picks its own columns from the deck count, so a fifth deck or a short window reflows
 * instead of spilling off the panel.
 */
final class LockerLayout {
    static final int SIDE=104,GAP=7,SLOT_GAP=4,SLOT_MAX=60,SLOT_MIN=10,LOADOUT_PAD=2;
    static final int SLOT_COLUMNS=2,SLOT_ROWS=4;
    /** The remove button drawn in a filled slot's top-right corner. */
    static final int TRASH=16;
    /** Baked thumbnail size, from {@code mockups/render-locker.py}; cards scale it down. */
    static final int DECK_W=248,DECK_H=314;
    /** Room under the art for the deck name, and around the art inside the card. */
    static final int NAME_BAND=14,ART_PAD=8;
    /** The live 3D well: wide enough for the board to lie across it, shallow enough to leave card room. */
    static final int PREVIEW_H=96;
    /** The panel's own size limits. Screens and tests both go through {@link #of}. */
    static final int MAX_W=560,MAX_H=320;
    final int x,y,w,h,decks;

    /** The layout for a GUI of this size: one place decides how big the panel is. */
    static LockerLayout of(int screenW,int screenH,int decks){
        int w=Math.min(MAX_W,screenW-16),h=Math.min(MAX_H,screenH-16);
        return new LockerLayout((screenW-w)/2,(screenH-h)/2,w,h,decks);
    }

    LockerLayout(int x,int y,int w,int h,int decks){
        this.x=x;this.y=y;this.w=w;this.h=h;this.decks=Math.max(1,decks);
    }

    int bodyX(){return x+SIDE+9;}
    int bodyW(){return w-SIDE-18;}
    int previewY(){return y+52;}
    int previewH(){return PREVIEW_H;}
    /** The card grid starts under the preview well, with room for the LOADOUT caption beside it. */
    int cardTop(){return previewY()+previewH()+GAP;}
    int cardBottom(){return y+h-10;}
    /** The loadout column runs the full body height, so its slots never shrink to nothing. */
    int columnH(){return Math.max(1,cardBottom()-previewY());}
    /** Slots shrink to fit four rows; a short window never pushes the grid off the panel. */
    int slot(){return Math.max(SLOT_MIN,Math.min(SLOT_MAX,
        (columnH()-2*LOADOUT_PAD-(SLOT_ROWS-1)*SLOT_GAP)/SLOT_ROWS));}
    int loadoutW(){return SLOT_COLUMNS*slot()+(SLOT_COLUMNS-1)*SLOT_GAP+2*LOADOUT_PAD;}
    int deckW(){return bodyW()-loadoutW()-GAP;}
    /** The column count that leaves the largest deck art in a card, so ten decks still read. */
    int gridColumns(){
        int best=1;
        float bestArt=-1f;
        for(int cols=1;cols<=decks;cols++){
            int rows=(int)Math.ceil(decks/(double)cols);
            int cw=Math.max(1,(deckW()-(cols-1)*GAP)/cols);
            int ch=Math.max(1,(cardBottom()-cardTop()-(rows-1)*GAP)/rows);
            // The art is taller than it is wide, so the card's height is usually the binding limit.
            float artH=Math.min(ch-NAME_BAND,(cw-ART_PAD)*(float)DECK_H/DECK_W);
            if(artH>bestArt+0.5f){bestArt=artH;best=cols;}
        }
        return best;
    }
    int gridRows(){return (int)Math.ceil(decks/(double)gridColumns());}
    int cardW(){return Math.max(1,(deckW()-(gridColumns()-1)*GAP)/gridColumns());}
    int cardH(){return Math.max(1,(cardBottom()-cardTop()-(gridRows()-1)*GAP)/gridRows());}
    int cardX(int index){return bodyX()+(index%gridColumns())*(cardW()+GAP);}
    int cardY(int index){return cardTop()+(index/gridColumns())*(cardH()+GAP);}
    int loadX(){return bodyX()+deckW()+GAP;}
    /** Where the 8-slot grid starts: centred in the column, so spare height is split evenly. */
    int slotTop(){
        int used=SLOT_ROWS*slot()+(SLOT_ROWS-1)*SLOT_GAP+2*LOADOUT_PAD;
        return previewY()+(columnH()-used)/2;
    }
    /** The loadout heading sits in the gap above the slot panel, clear of the header. */
    int loadLabelY(){return previewY()-7;}
    /** A slot's top-left corner; the screen's drawing and its hit tests both go through this. */
    int slotX(int index){return loadX()+LOADOUT_PAD+(index%SLOT_COLUMNS)*(slot()+SLOT_GAP);}
    int slotY(int index){return slotTop()+LOADOUT_PAD+(index/SLOT_COLUMNS)*(slot()+SLOT_GAP);}
    /** The remove button on a filled slot: top-right, so it never covers the deck's face. */
    int trashX(int index){return slotX(index)+slot()-TRASH-2;}
    int trashY(int index){return slotY(index)+2;}
    /** A slot too small for the button gets none, rather than one spilling outside it. */
    boolean trashFits(){return slot()>=TRASH+8;}

    /** The baked thumbnail scaled to fit one card, keeping its aspect. Never upscales past the bake. */
    int[] art(){
        return fit(cardW()-ART_PAD,cardH()-NAME_BAND);
    }
    /** A loadout slot's thumbnail: fitted on both axes, or it would spill out of the slot. */
    int[] slotArt(){
        int inner=slot()-6;
        return fit(inner,inner);
    }
    /** The largest size the baked deck fits in, keeping its aspect and never upscaling. */
    static int[] fit(int maxW,int maxH){
        int w=Math.max(1,Math.min(Math.max(1,maxW),DECK_W));
        int h=w*DECK_H/DECK_W;
        if(h>Math.max(1,maxH)){
            h=Math.max(1,maxH);
            w=Math.max(1,h*DECK_W/DECK_H);
        }
        return new int[]{w,h};
    }
}

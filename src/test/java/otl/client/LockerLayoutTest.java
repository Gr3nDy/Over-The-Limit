package otl.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class LockerLayoutTest {
    /** Every GUI size the game can report, from the smallest window up to a 4K screen at scale 1. */
    private static final int[] SCREEN_W={320,427,480,640,854,1280,1920,2560,3840};
    private static final int[] SCREEN_H={240,250,260,300,400,540,720,1080,1440,2160};

    private static LockerLayout at(int screenW,int screenH){
        return at(screenW,screenH,SkateboardSkins.COUNT);
    }
    private static LockerLayout at(int screenW,int screenH,int decks){
        return LockerLayout.of(screenW,screenH,decks);
    }

    @Test public void theGridNeverRunsIntoTheLoadout(){
        for(int sw:SCREEN_W)for(int sh:SCREEN_H)for(int decks=1;decks<=9;decks++){
            LockerLayout lay=at(sw,sh,decks);
            int lastRight=lay.cardX(decks-1)+lay.cardW();
            assertTrue("cards overflow at "+sw+"x"+sh+", "+decks+" decks: "+lastRight+" > "+lay.loadX(),
                lastRight<=lay.loadX());
        }
    }

    @Test public void theGridStaysAboveTheFooter(){
        for(int sw:SCREEN_W)for(int sh:SCREEN_H)for(int decks=1;decks<=9;decks++){
            LockerLayout lay=at(sw,sh,decks);
            int lastBottom=lay.cardY(decks-1)+lay.cardH();
            assertTrue("cards run off the panel at "+sw+"x"+sh+", "+decks+" decks",
                lastBottom<=lay.cardBottom()&&lastBottom>lay.cardTop());
        }
    }

    @Test public void theLoadoutStaysInsideThePanel(){
        for(int sw:SCREEN_W)for(int sh:SCREEN_H){
            LockerLayout lay=at(sw,sh);
            assertTrue("loadout escapes the panel at "+sw+"x"+sh,
                lay.loadX()+lay.loadoutW()<=lay.x+lay.w-8);
        }
    }

    @Test public void eightSlotsFitTheLoadoutColumn(){
        for(int sw:SCREEN_W)for(int sh:SCREEN_H){
            LockerLayout lay=at(sw,sh);
            int used=LockerLayout.SLOT_ROWS*lay.slot()+(LockerLayout.SLOT_ROWS-1)*LockerLayout.SLOT_GAP
                +2*LockerLayout.LOADOUT_PAD;
            assertTrue("slot grid is taller than its panel at "+sw+"x"+sh,used<=lay.columnH());
            int wide=LockerLayout.SLOT_COLUMNS*lay.slot()
                +(LockerLayout.SLOT_COLUMNS-1)*LockerLayout.SLOT_GAP+2*LockerLayout.LOADOUT_PAD;
            assertTrue("slot grid is wider than its panel at "+sw+"x"+sh,wide<=lay.loadoutW());
        }
    }

    /** A thumbnail taller than its card would be drawn over the name, or clipped. */
    @Test public void theThumbnailFitsItsCard(){
        for(int sw:SCREEN_W)for(int sh:SCREEN_H)for(int decks=1;decks<=9;decks++){
            LockerLayout lay=at(sw,sh,decks);
            int[] art=lay.art();
            assertTrue("art is wider than its card at "+sw+"x"+sh+", "+decks+" decks",
                art[0]<=Math.max(1,lay.cardW()-LockerLayout.ART_PAD));
            assertTrue("art is taller than its card at "+sw+"x"+sh+", "+decks+" decks",
                art[1]<=Math.max(1,lay.cardH()-LockerLayout.NAME_BAND));
        }
    }

    /** The slot thumbnail is fitted on both axes, so a tall deck cannot spill out of its square. */
    @Test public void theSlotThumbnailFitsInsideItsSlot(){
        for(int sw:SCREEN_W)for(int sh:SCREEN_H){
            LockerLayout lay=at(sw,sh);
            int[] art=lay.slotArt();
            assertTrue("slot art is wider than its slot at "+sw+"x"+sh,art[0]<=lay.slot()-6);
            assertTrue("slot art is taller than its slot at "+sw+"x"+sh,art[1]<=lay.slot()-6);
            assertTrue("slot art has no size at "+sw+"x"+sh,art[0]>0&&art[1]>0);
        }
    }

    @Test public void theLoadoutHeadingClearsTheHeader(){
        LockerLayout lay=at(1920,1080);
        assertTrue("LOADOUT label overlaps the header",lay.loadLabelY()>lay.y+34);
        assertTrue("LOADOUT label sits on the slot panel",lay.loadLabelY()<lay.cardTop());
    }

    /** Slots, and the trash button on each, sit inside the column at every window size. */
    @Test public void theSlotsAndTheirTrashStayInsideTheColumn(){
        for(int sw:SCREEN_W)for(int sh:SCREEN_H){
            LockerLayout lay=at(sw,sh);
            int left=lay.loadX(),right=lay.loadX()+lay.loadoutW();
            for(int i=0;i<Loadout.SLOTS;i++){
                int sx=lay.slotX(i),sy=lay.slotY(i),size=lay.slot();
                assertTrue("slot "+i+" leaves the column at "+sw+"x"+sh,
                    sx>=left&&sx+size<=right);
                assertTrue("slot "+i+" leaves the panel at "+sw+"x"+sh,
                    sy>=lay.y&&sy+size<=lay.y+lay.h);
                if(!lay.trashFits())continue;
                assertTrue("trash "+i+" leaves its slot at "+sw+"x"+sh,
                    lay.trashX(i)>=sx&&lay.trashX(i)+LockerLayout.TRASH<=sx+size
                        &&lay.trashY(i)>=sy&&lay.trashY(i)+LockerLayout.TRASH<=sy+size);
            }
        }
    }

    /** The grid picks the column count that leaves the biggest deck art, and covers every deck. */
    @Test public void theGridFitsEveryDeckAndMaximisesTheArt(){
        for(int decks=1;decks<=12;decks++){
            LockerLayout lay=at(1920,1080,decks);
            assertTrue("grid cannot hold "+decks+" decks",lay.gridColumns()*lay.gridRows()>=decks);
            assertTrue("an extra empty column was chosen for "+decks+" decks",
                lay.gridColumns()<=decks);
            int[] art=lay.art();
            // Every other column count must produce art no bigger than the chosen one.
            for(int cols=1;cols<=decks;cols++){
                int rows=(int)Math.ceil(decks/(double)cols);
                int cw=Math.max(1,(lay.deckW()-(cols-1)*LockerLayout.GAP)/cols);
                int ch=Math.max(1,(lay.cardBottom()-lay.cardTop()
                    -(rows-1)*LockerLayout.GAP)/rows);
                float alt=Math.min(ch-LockerLayout.NAME_BAND,
                    (cw-LockerLayout.ART_PAD)*(float)LockerLayout.DECK_H/LockerLayout.DECK_W);
                // art() rounds down to whole pixels, so the slack covers that, not a real shortfall.
                assertTrue("a bigger grid was available for "+decks+" decks at "+cols+" columns",
                    art[1]>=alt-1.5f);
            }
        }
    }
}

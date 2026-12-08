package otl.client;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LoadoutTest {
    private static int count(int[] slots,int deck){
        int found=0;
        for(int held:slots)if(held==deck)found++;
        return found;
    }

    /** A fresh loadout is empty everywhere, so the wheel shows numbers instead of decks. */
    @Test public void anEmptyLoadoutHoldsNothing(){
        int[] slots=Loadout.empty();
        assertEquals(Loadout.SLOTS,slots.length);
        for(int held:slots)assertEquals(Loadout.EMPTY,held);
    }

    /** Dragging a deck out of the library puts it in the slot it was dropped on. */
    @Test public void aLibraryDragFillsTheSlotItWasDroppedOn(){
        int[] slots=Loadout.empty();
        Loadout.place(slots,4,5,-1);
        assertEquals(4,slots[5]);
        assertEquals(1,count(slots,4));
    }

    /** A deck lives in one slot at a time: dragging it again moves it rather than copying it. */
    @Test public void aDeckMovesRatherThanDuplicating(){
        int[] slots=Loadout.empty();
        slots[0]=3;
        Loadout.place(slots,3,5,-1);
        assertEquals(Loadout.EMPTY,slots[0]);
        assertEquals(3,slots[5]);
        assertEquals(1,count(slots,3));
    }

    /** Dropping one filled slot onto another swaps them, so neither deck is silently lost. */
    @Test public void droppingOneSlotOntoAnotherSwapsThem(){
        int[] slots=Loadout.empty();
        slots[0]=1;
        slots[1]=2;
        Loadout.place(slots,1,1,0);
        assertEquals(2,slots[0]);
        assertEquals(1,slots[1]);
        assertEquals(1,count(slots,1));
        assertEquals(1,count(slots,2));
    }

    /** The trash only unassigns a deck; it stays worn. */
    @Test public void clearingASlotKeepsTheDeckWorn(){
        int[] slots=Loadout.empty();
        slots[4]=7;
        Loadout.clear(slots,4);
        assertEquals(Loadout.EMPTY,slots[4]);
        assertEquals(Loadout.EMPTY,slots[0]);
    }

    /** Wearing a deck from the library keeps it reachable from the wheel, once. */
    @Test public void wearingPutsTheDeckInTheFirstFreeSlotOnce(){
        int[] slots=Loadout.empty();
        Loadout.wear(slots,5);
        assertEquals(5,slots[0]);
        Loadout.wear(slots,5);
        assertEquals(1,count(slots,5));
        assertEquals(Loadout.EMPTY,slots[1]);
    }

    /** A full loadout is left alone rather than quietly dropping someone's assignment. */
    @Test public void aFullLoadoutIsNotOverwritten(){
        int[] slots=Loadout.empty();
        for(int i=0;i<slots.length;i++)slots[i]=i;
        Loadout.wear(slots,SkateboardSkins.COUNT-1);
        for(int i=0;i<slots.length;i++)assertEquals(i,slots[i]);
    }

    /** Wearing several decks one after another fills the loadout, one board per slot. */
    @Test public void wearingSeveralDecksFillsTheLoadout(){
        int[] slots=Loadout.empty();
        for(int deck=0;deck<Loadout.SLOTS;deck++)Loadout.wear(slots,deck);
        for(int i=0;i<Loadout.SLOTS;i++)assertEquals("slot "+i,i,slots[i]);
    }

    /** A library drag onto an occupied slot pushes the deck that was there into a free slot. */
    @Test public void aLibraryDragNeverLosesTheDeckItLandsOn(){
        int[] slots=Loadout.empty();
        slots[0]=2;
        slots[5]=7;
        // Deck 4 is already in slot 0, so it moves to 5; deck 7 must land somewhere, not vanish.
        Loadout.place(slots,4,5,-1);
        assertEquals(4,slots[5]);
        assertEquals(1,count(slots,4));
        assertEquals(1,count(slots,7));
        assertEquals(2,slots[0]);
    }

    /** However the slots are dragged around, no board is lost while there is room, or duplicated. */
    @Test public void draggingNeverLosesOrDuplicatesABoard(){
        java.util.Random random=new java.util.Random(7);
        for(int trial=0;trial<200;trial++){
            int[] slots=Loadout.empty();
            for(int i=0;i<5;i++)slots[i]=i;              // five boards assigned, three free
            for(int move=0;move<30;move++){
                boolean[] was=new boolean[SkateboardSkins.COUNT];
                for(int deck:slots)if(deck>=0)was[deck]=true;
                boolean room=held(slots)<Loadout.SLOTS;
                int deck=random.nextInt(SkateboardSkins.COUNT);
                int target=random.nextInt(Loadout.SLOTS);
                int from=-1;
                for(int i=0;i<slots.length;i++)if(slots[i]==deck)from=i;
                Loadout.place(slots,deck,target,from);
                assertEquals("the dragged board did not land on move "+move,deck,slots[target]);
                for(int i=0;i<SkateboardSkins.COUNT;i++){
                    assertTrue("board "+i+" is in two slots on move "+move,count(slots,i)<=1);
                    if(was[i]&&room)
                        assertEquals("board "+i+" was lost on move "+move,1,count(slots,i));
                }
            }
        }
    }

    private static int held(int[] slots){
        int n=0;
        for(int deck:slots)if(deck>=0)n++;
        return n;
    }

    /** A deck this build does not have is never stored, so the wheel cannot index past its art. */
    @Test public void anUnknownDeckIsIgnored(){
        int[] slots=Loadout.empty();
        Loadout.wear(slots,SkateboardSkins.COUNT);
        Loadout.place(slots,-1,0,-1);
        for(int held:slots)assertEquals(Loadout.EMPTY,held);
    }
}

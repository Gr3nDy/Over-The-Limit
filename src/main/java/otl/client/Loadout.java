package otl.client;

/**
 * The eight loadout slots the Locker fills and the hold-N wheel reads: each holds a deck index,
 * or {@link #EMPTY}.
 *
 * <p>The rules take the array they act on, so they can be checked without a game window;
 * {@link #slots} is only the array the screen and the wheel share, filled by {@link UtilitySettings}.
 */
final class Loadout {
    static final int SLOTS=8,EMPTY=-1;
    /** The live loadout, kept per profile like the worn deck. */
    static int[] slots=empty();

    private Loadout(){}

    static int[] empty(){
        int[] slots=new int[SLOTS];
        java.util.Arrays.fill(slots,EMPTY);
        return slots;
    }

    /**
     * Put a deck in a slot. A deck already held elsewhere moves instead of being duplicated, and a
     * deck that was in the target slot is never lost: it takes the dragged deck's old place, or the
     * first free slot.
     */
    static void place(int[] slots,int deck,int target,int from){
        if(deck<0||target<0||target>=slots.length)return;
        int displaced=slots[target],previous=-1;
        for(int i=0;i<slots.length;i++)if(slots[i]==deck){previous=i;slots[i]=EMPTY;}
        slots[target]=deck;
        if(displaced<0||displaced==deck)return;
        int home=from>=0&&from!=target?from:previous;
        if(home>=0&&home!=target&&slots[home]==EMPTY){slots[home]=displaced;return;}
        for(int i=0;i<slots.length;i++)if(slots[i]==EMPTY){slots[i]=displaced;return;}
    }

    /** Empty a slot. A deck is only unassigned, never unworn. */
    static void clear(int[] slots,int index){
        if(index>=0&&index<slots.length)slots[index]=EMPTY;
    }

    /**
     * Keep the worn deck reachable from the wheel: into the first free slot, unless it is already
     * held. A full loadout is left alone rather than quietly dropping someone's assignment.
     */
    static void wear(int[] slots,int deck){
        if(deck<0||deck>=SkateboardSkins.COUNT)return;
        for(int held:slots)if(held==deck)return;
        for(int i=0;i<slots.length;i++)if(slots[i]==EMPTY){slots[i]=deck;return;}
    }
}

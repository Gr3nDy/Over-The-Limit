package otl.client;

/**
 * Arcade scoring for the skateboard: tricks pay on landing, and chaining them raises a
 * multiplier. Pure tick arithmetic, so it can be tested without a world.
 *
 * <p>Time is measured in client ticks. A combo dies after {@link #WINDOW_TICKS} quiet ticks.
 *
 * <p>A grind does not pay points, but it does join the chain: starting one adds a step to the
 * multiplier and keeps the window alive, so a grind can be chained into the next trick. The HUD
 * shows the live grind count beside the name instead of the chain while the rail lasts.
 */
final class SkateScoreRules {
    static final int OLLIE_POINTS=100,FLIP_POINTS=150,SHOVE_POINTS=150,TRE_POINTS=250;
    static final int WINDOW_TICKS=60;
    /** An airtime shorter than this is a hop, not a trick: no points and no multiplier. */
    static final int MIN_AIR_TICKS=4;
    /** The grind counter steps once per second of rail contact. */
    static final int TICKS_PER_GRIND_COUNT=20;
    /**
     * Rail contact must last this long before it is a grind. Fences and iron bars are everywhere
     * on PGM maps, so without it every fence walked over fires its own chime and count.
     */
    static final int MIN_GRIND_TICKS=6;
    /** Losing the rail for fewer ticks than this does not end a grind: detection flickers. */
    static final int GRIND_GRACE_TICKS=10;

    private int total,combo,lastTick;
    private boolean air,grinding,started;
    private int airTrick=0,airStart,railSince=-1,offTicks,grindCount;

    int total(){return total;}
    /** The multiplier the next payout earns, which is also the chain shown on the HUD. */
    int multiplier(){return Math.max(1,combo);}
    boolean grindStarted(){return started;}
    /** How many steps the current grind has counted, 0 when off the rail. */
    int grindCount(){return grindCount;}
    /** The trick that was last launched, kept after landing so the popup can name it. */
    int lastTrick(){return airTrick;}

    /** A trick left the ground; points are only paid if it lands. */
    void takeOff(int trick,int tick){
        air=true;
        airTrick=trick;
        airStart=tick;
        touch(tick);
    }

    /** Landing after a trick. Returns the points awarded, 0 when the air was just a hop. */
    int land(int tick){
        if(!air)return 0;
        air=false;
        int trick=airTrick;
        if(tick-airStart<MIN_AIR_TICKS)return 0;
        return award(base(trick),tick);
    }

    /**
     * Called every tick; {@code onRail} is whether the board is riding a rail right now.
     * Returns the live grind count, or 0 when off the rail.
     */
    int grind(boolean onRail,int tick){
        started=false;
        if(!onRail){
            // A single dropped tick must not restart the grind: the chime and the counter would
            // fire again every time the player pauses on a fence.
            if(grinding&&++offTicks<GRIND_GRACE_TICKS){
                touch(tick);
                return grindCount;
            }
            grinding=false;
            grindCount=0;
            railSince=-1;
            offTicks=0;
            return 0;
        }
        offTicks=0;
        if(railSince<0)railSince=tick;
        if(!grinding){
            // Brushing past one fence block is not a grind; a real rail lasts far longer.
            if(tick-railSince+1<MIN_GRIND_TICKS)return 0;
            grinding=true;
            started=true;
        }
        // Keep the chain alive while grinding. A grind also counts as a combo step, but it pays
        // no points of its own: only the landing of a trick does.
        touch(tick);
        if(started)combo++;
        grindCount=(tick-railSince)/TICKS_PER_GRIND_COUNT+1;
        return grindCount;
    }

    /** Fell off, took damage or stepped off: the chain is over, the score is not. */
    void bail(){
        air=false;
        grinding=false;
        started=false;
        airTrick=0;
        grindCount=0;
        railSince=-1;
        offTicks=0;
        combo=0;
    }

    void reset(){
        bail();
        total=0;
        lastTick=0;
    }

    private int award(int base,int tick){
        touch(tick);
        combo++;
        int points=base*multiplier();
        total+=points;
        return points;
    }

    /** Keeps the chain alive, and ends it if the gap was too long. */
    private void touch(int tick){
        if(tick-lastTick>WINDOW_TICKS)combo=0;
        lastTick=tick;
    }

    /** Trick id follows the animation clips: 0 ollie, 1 kickflip, 2 360 shove-it, 3 treflip. */
    static int base(int trick){
        switch(trick){
            case 0:return OLLIE_POINTS;
            case 1:return FLIP_POINTS;
            case 3:return TRE_POINTS;
            default:return SHOVE_POINTS;
        }
    }
}

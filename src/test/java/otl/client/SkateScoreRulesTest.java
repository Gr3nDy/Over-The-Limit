package otl.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class SkateScoreRulesTest {
    @Test public void trickOnlyPaysWhenItLands(){
        SkateScoreRules rules=new SkateScoreRules();
        rules.takeOff(1,0);
        assertEquals(0,rules.total());
        assertEquals(150,rules.land(12));
        assertEquals(150,rules.total());
        assertEquals(0,rules.land(13)); // already back on the ground
    }

    @Test public void aShortHopIsNotATrick(){
        SkateScoreRules rules=new SkateScoreRules();
        rules.takeOff(0,0);
        assertEquals(0,rules.land(3));
        assertEquals(0,rules.total());
        assertEquals(1,rules.multiplier());
    }

    @Test public void grindsCountUpAndJoinTheChainWithoutPayingPoints(){
        SkateScoreRules rules=new SkateScoreRules();
        // One landed trick: the chain is x1.
        rules.takeOff(0,0);
        rules.land(10);
        assertEquals(1,rules.multiplier());
        // The count waits for the contact to hold, so brushing a fence never starts one.
        assertEquals(0,rules.grind(true,20));
        assertEquals(0,rules.grind(true,24));
        assertEquals(1,rules.grind(true,20+SkateScoreRules.MIN_GRIND_TICKS-1));
        assertEquals(1,rules.grind(true,39));
        assertEquals(2,rules.grind(true,40));
        assertEquals(3,rules.grind(true,60));
        // Starting a grind is one step on the chain, and it keeps the window open.
        assertEquals(2,rules.multiplier());
        // But it is not a trick, so it never pays.
        assertEquals(SkateScoreRules.OLLIE_POINTS,rules.total());
    }

    @Test public void theGrindCountResetsWhenTheRailEnds(){
        SkateScoreRules rules=new SkateScoreRules();
        for(int tick=0;tick<45;tick++)rules.grind(true,tick);
        assertEquals(3,rules.grindCount());
        // One dropped tick is tolerated, so the count carries on instead of starting over.
        assertEquals(3,rules.grind(false,45));
        assertEquals(3,rules.grind(true,46));
        assertEquals(3,rules.grindCount());
        // Losing the rail for longer than the grace really ends it.
        for(int i=0;i<SkateScoreRules.GRIND_GRACE_TICKS;i++)rules.grind(false,47+i);
        assertEquals(0,rules.grindCount());
        // The next rail starts the count over.
        for(int i=0;i<SkateScoreRules.MIN_GRIND_TICKS;i++)rules.grind(true,60+i);
        assertEquals(1,rules.grindCount());
    }

    @Test public void tricksRaiseTheChainWithoutACap(){
        SkateScoreRules rules=new SkateScoreRules();
        for(int i=0;i<12;i++){
            int tick=i*20;
            rules.takeOff(0,tick);
            rules.land(tick+10);
        }
        assertEquals(12,rules.multiplier());
    }

    @Test public void grindingKeepsTheChainAliveButAQuietGapEndsIt(){
        SkateScoreRules rules=new SkateScoreRules();
        rules.takeOff(0,0);
        rules.land(10);                    // chain is now x1 after one trick
        rules.takeOff(0,20);
        rules.land(30);                    // x2
        for(int tick=31;tick<90;tick++)rules.grind(true,tick);
        // x2 from the two tricks, plus the one step starting the grind adds.
        assertEquals(3,rules.multiplier());
        // A long quiet gap still ends the chain, grind or not.
        rules.grind(true,90+SkateScoreRules.WINDOW_TICKS+1);
        assertEquals(1,rules.multiplier());
    }

    @Test public void landingAfterALongAirKeepsTheChainFromTakeOff(){
        SkateScoreRules rules=new SkateScoreRules();
        rules.takeOff(0,0);
        assertEquals(SkateScoreRules.OLLIE_POINTS*1,rules.land(SkateScoreRules.WINDOW_TICKS));
        rules.takeOff(2,100);
        assertEquals(SkateScoreRules.SHOVE_POINTS*2,rules.land(110));
    }

    @Test public void bailingDropsTheChainButNotTheScore(){
        SkateScoreRules rules=new SkateScoreRules();
        rules.takeOff(0,0);
        rules.land(10);
        assertEquals(SkateScoreRules.OLLIE_POINTS,rules.total());
        rules.bail();
        assertEquals(SkateScoreRules.OLLIE_POINTS,rules.total());
        assertEquals(1,rules.multiplier());
        // The next grind still has to hold for MIN_GRIND_TICKS before it counts.
        for(int i=0;i<SkateScoreRules.MIN_GRIND_TICKS-1;i++)
            assertEquals(0,rules.grind(true,20+i));
        assertEquals(1,rules.grind(true,20+SkateScoreRules.MIN_GRIND_TICKS-1));
    }

    @Test public void resetClearsEverything(){
        SkateScoreRules rules=new SkateScoreRules();
        rules.takeOff(1,0);
        rules.land(10);
        rules.reset();
        assertEquals(0,rules.total());
        assertEquals(1,rules.multiplier());
    }

    @Test public void grindStartFiresOncePerRail(){
        SkateScoreRules rules=new SkateScoreRules();
        // Debounced: the first ticks of contact are not a grind yet, so no chime fires.
        for(int tick=0;tick<SkateScoreRules.MIN_GRIND_TICKS-1;tick++){
            rules.grind(true,tick);
            assertFalse("fired on tick "+tick,rules.grindStarted());
        }
        rules.grind(true,SkateScoreRules.MIN_GRIND_TICKS-1);
        assertTrue(rules.grindStarted());
        rules.grind(true,SkateScoreRules.MIN_GRIND_TICKS);
        assertFalse(rules.grindStarted());
        // A one-tick dropout does not start a second grind either.
        assertEquals(1,rules.grind(false,10));
        assertFalse(rules.grindStarted());
        rules.grind(true,11);
        assertFalse(rules.grindStarted());
        // Only a rail that really ended fires again.
        for(int i=0;i<SkateScoreRules.GRIND_GRACE_TICKS;i++)rules.grind(false,20+i);
        for(int i=0;i<SkateScoreRules.MIN_GRIND_TICKS-1;i++){
            rules.grind(true,40+i);
            assertFalse(rules.grindStarted());
        }
        rules.grind(true,40+SkateScoreRules.MIN_GRIND_TICKS-1);
        assertTrue(rules.grindStarted());
    }

    @Test public void walkingAcrossAFenceDoesNotFireAGrind(){
        SkateScoreRules rules=new SkateScoreRules();
        // Two ticks of contact is a fence walked over, not a rail ridden: no popup, no chime.
        assertEquals(0,rules.grind(true,0));
        assertEquals(0,rules.grind(true,1));
        assertFalse(rules.grindStarted());
        assertEquals(0,rules.grind(false,2));
        // Crossing the next fence in the row is just as silent.
        assertEquals(0,rules.grind(true,20));
        assertEquals(0,rules.grind(true,21));
        assertFalse(rules.grindStarted());
        assertEquals(0,rules.grindCount());
    }

    @Test public void trickIdsMatchTheAnimationClips(){
        assertEquals(SkateScoreRules.OLLIE_POINTS,SkateScoreRules.base(0));
        assertEquals(SkateScoreRules.FLIP_POINTS,SkateScoreRules.base(1));
        assertEquals(SkateScoreRules.SHOVE_POINTS,SkateScoreRules.base(2));
        assertEquals(SkateScoreRules.TRE_POINTS,SkateScoreRules.base(3));
        assertEquals(SkateScoreRules.SHOVE_POINTS,SkateScoreRules.base(99));
    }

    @Test public void skateHudIsAValidLayoutTarget(){
        assertTrue(HudLayout.valid(HudLayout.SKATE));
        assertTrue(HudLayout.valid("skate_score"));
    }

    @Test public void popupNamesTheTrickThatWasLaunchedAndKeepsItAfterLanding(){
        SkateScoreRules rules=new SkateScoreRules();
        rules.takeOff(2,0);
        assertEquals(2,rules.lastTrick());
        rules.land(10);
        assertEquals(2,rules.lastTrick());
        assertEquals("shove_it",SkateScore.trickFile(rules.lastTrick()));
        assertEquals("ollie",SkateScore.trickFile(0));
        assertEquals("kickflip",SkateScore.trickFile(1));
        assertEquals("treflip",SkateScore.trickFile(3));
        assertEquals("ollie",SkateScore.trickFile(-1));
        assertEquals("ollie",SkateScore.trickFile(99));
    }

    @Test public void everyChainStepHasItsOwnChimeAndTheLadderWraps(){
        assertEquals(8,SkateScore.CHIME.length);
        for(int level=1;level<=8;level++)
            assertEquals("level "+level,SkateScore.CHIME[level-1],SkateScore.chimeFor(level));
        // Past the ladder it wraps back to the first hit and keeps climbing.
        assertEquals(SkateScore.CHIME[0],SkateScore.chimeFor(9));
        assertEquals(SkateScore.CHIME[7],SkateScore.chimeFor(16));
        assertEquals(SkateScore.CHIME[0],SkateScore.chimeFor(17));
        assertEquals(SkateScore.CHIME[3],SkateScore.chimeFor(500));   // (500-1) % 8 == 3
        assertEquals(SkateScore.CHIME[0],SkateScore.chimeFor(0));
        assertEquals(SkateScore.CHIME[0],SkateScore.chimeFor(-3));
    }

    @Test public void aFenceFlickerChimesOncePerRail(){
        SkateScore.reset();
        for(int t=0;t<60;t++)SkateScore.rail(true,t);
        assertEquals(1,SkateScore.popups());
        // Walking over the gaps in a fence row drops contact for a tick or two. That is the
        // same grind, so it must not fire the popup and the chime again.
        SkateScore.rail(false,60);
        SkateScore.rail(true,61);
        SkateScore.rail(false,62);
        SkateScore.rail(true,63);
        assertEquals(1,SkateScore.popups());
        // The count carried on from the same rail start (tick 0), it did not restart at 1.
        assertEquals(4,SkateScore.grindCount());
        // A rail that really ended does start a new one, with its own single chime.
        for(int t=64;t<80;t++)SkateScore.rail(false,t);
        for(int t=80;t<86;t++)SkateScore.rail(true,t);
        assertEquals(2,SkateScore.popups());
        SkateScore.reset();
    }

    @Test public void popupFadesOutAndExpires(){
        assertEquals(1f,SkateScore.fade(0L),0f);
        assertEquals(1f,SkateScore.fade(SkateScore.SHOW_NANOS/2),0f);
        float fading=SkateScore.fade(SkateScore.SHOW_NANOS-SkateScore.FADE_NANOS/2);
        assertTrue("halfway through the fade",fading>0.3f&&fading<0.7f);
        assertEquals(0f,SkateScore.fade(SkateScore.SHOW_NANOS+1),0f);
        assertEquals(0f,SkateScore.fade(-1L),0f);
    }

    @Test public void popupStartsOversizedAndSnapsToFullSize(){
        assertEquals(1f+SkateScore.POP_OVERSHOOT,SkateScore.pop(0L),0.001f);
        assertTrue("shrinks over the pop",SkateScore.pop(SkateScore.POP_NANOS/2)<SkateScore.pop(0L));
        assertEquals(1f,SkateScore.pop(SkateScore.POP_NANOS),0f);
        assertEquals(1f,SkateScore.pop(SkateScore.POP_NANOS+1),0f);
        assertEquals(1f,SkateScore.pop(-1L),0f);
    }

    /** The pop is wider than its own box, so at a screen edge it has to be pulled back in. */
    @Test public void thePopIsNudgedBackInsideTheScreen(){
        // Right-anchored at the default position: 96 wide, right edge 4px from a 960 screen.
        float right=960-4-96/2f;
        float shift=SkateScore.popShift(right,96,1.35f,960);
        assertTrue("pulled left",shift<0f);
        assertEquals(960-4,right+shift+96*1.35f/2f,0.01f);
        // And the same on the left edge.
        float left=4+96/2f;
        assertTrue("pushed right",SkateScore.popShift(left,96,1.35f,960)>0f);
        assertEquals(4,left+SkateScore.popShift(left,96,1.35f,960)-96*1.35f/2f,0.01f);
        // At rest it already fits, and something wider than the screen is left alone.
        assertEquals(0f,SkateScore.popShift(right,96,1f,960),0f);
        assertEquals(0f,SkateScore.popShift(480,2000,1.35f,960),0f);
    }
}

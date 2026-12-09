package otl.client;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SkateSfxTest {
    /** The roll loop restarts only after the recording has run out, not every tick. */
    @Test public void theRollLoopRestartsOnlyWhenItRunsOut(){
        SkateSfx.reset();
        long start=1_000_000_000L;
        assertTrue("first push starts the loop",SkateSfx.rollDue(start));
        SkateSfx.rollAt=start;
        assertFalse(SkateSfx.rollDue(start+1));
        assertFalse(SkateSfx.rollDue(start+SkateSfx.ROLL_NANOS-1));
        assertTrue(SkateSfx.rollDue(start+SkateSfx.ROLL_NANOS));
    }

    /** Stopping resets the timer, so the next push is heard immediately instead of waiting. */
    @Test public void stoppingArmsTheNextPush(){
        SkateSfx.rollAt=5_000_000_000L;
        SkateSfx.reset();
        assertTrue(SkateSfx.rollDue(5_000_000_001L));
    }
}

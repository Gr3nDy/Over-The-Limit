package otl.client;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class BowTrailColorTest {
    @Test public void readsColorAtThePlayerNameRatherThanTheRankOrSuffix(){
        assertEquals('c',BallTrail.nameColorCode("\u00a76[VIP] \u00a7C\u00a7lAlex\u00a7b!","Alex"));
        assertEquals('r',BallTrail.nameColorCode("\u00a76[VIP] \u00a7rAlex","Alex"));
        assertEquals('r',BallTrail.nameColorCode("Alex","Alex"));
    }

    @Test public void acceptsRgbAndBlankButRejectsIncompleteColors(){
        assertEquals(0x55FFFF,BowOptimizerSettings.trailColorInput("#55ffff"));
        assertEquals(0,BowOptimizerSettings.trailColorInput("000000"));
        assertEquals(-1,BowOptimizerSettings.trailColorInput(""));
        assertEquals(-2,BowOptimizerSettings.trailColorInput("#55F"));
    }
}

package otl.client;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SkateboardSkinsTest {
    /** Names and 1-based numbers both work; anything else is rejected rather than guessed. */
    @Test public void theCommandAcceptsNamesAndOneBasedNumbers(){
        assertEquals(0,SkateboardSkins.index("grip"));
        assertEquals(3,SkateboardSkins.index("RED"));
        assertEquals(1,SkateboardSkins.index("2"));
        assertEquals(3,SkateboardSkins.index("4"));
        assertEquals(-1,SkateboardSkins.index("0"));
        assertEquals(-1,SkateboardSkins.index("5"));
        assertEquals(-1,SkateboardSkins.index("purple"));
    }

    /** A deck this build has no PNG for draws the default instead of the missing checker. */
    @Test public void aMissingDeckFallsBackToTheDefault(){
        assertEquals(2,SkateboardSkins.fallback(2,true));
        assertEquals(0,SkateboardSkins.fallback(2,false));
        assertEquals(0,SkateboardSkins.fallback(0,false));   // the default is drawn as it is
        assertEquals(3,SkateboardSkins.fallback(9,true));    // out of range clamps, never throws
        assertEquals(0,SkateboardSkins.fallback(-5,false));
        assertEquals(0,SkateboardSkins.fallback(-5,true));
    }
}

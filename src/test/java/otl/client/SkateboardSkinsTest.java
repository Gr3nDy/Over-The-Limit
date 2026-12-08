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
}

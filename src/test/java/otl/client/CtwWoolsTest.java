package otl.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class CtwWoolsTest {
    /**
     * The marker takes the wool's dye colour; a metadata that is not a dye cannot throw.
     * (The block rule itself is an identity check against Blocks.wool, which the test classpath
     * cannot initialise.)
     */
    @Test public void theMarkerFollowsTheWoolColour(){
        for(int meta=0;meta<16;meta++){
            int rgb=CtwWools.woolColor(meta);
            assertTrue("meta "+meta,rgb>=0&&rgb<=0xFFFFFF);
        }
        assertNotEquals(CtwWools.woolColor(14),CtwWools.woolColor(11));
        assertEquals(0xFFFFFF,CtwWools.woolColor(-1));
        assertEquals(0xFFFFFF,CtwWools.woolColor(16));
    }

    @Test public void anEmptyHandIsNotAWool(){
        assertFalse(CtwWools.woolItem(null));
    }
}

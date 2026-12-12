package otl.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class CtfFlagsTest {
    /**
     * The marker takes the banner's dye colour; a metadata that is not a dye cannot throw.
     * (The held-item rule itself is a single identity check against Items.banner, which the test
     * classpath cannot initialise.)
     */
    @Test public void theMarkerFollowsTheBannerColour(){
        for(int meta=0;meta<16;meta++){
            int rgb=CtfFlags.bannerColor(meta);
            assertTrue("meta "+meta,rgb>=0&&rgb<=0xFFFFFF);
        }
        assertNotEquals(CtfFlags.bannerColor(14),CtfFlags.bannerColor(11));
        assertEquals(0xFFFFFF,CtfFlags.bannerColor(-1));
        assertEquals(0xFFFFFF,CtfFlags.bannerColor(16));
    }

    @Test public void anEmptyHandIsNotAFlag(){
        assertFalse(CtfFlags.flagItem(null));
    }
}

package otl.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class CtwSubtitlesTest {
    @Test public void onlyWoolBroadcastsBecomeSubtitles(){
        assertEquals(1,CtwSubtitles.eventKind("Steve picked up the Blue Wool!"));
        assertEquals(2,CtwSubtitles.eventKind("Alex captured the Red Wool"));
        assertEquals(0,CtwSubtitles.eventKind("Steve picked up a sword"));
        assertEquals(0,CtwSubtitles.eventKind("Blue team captured the point"));
        assertEquals(0,CtwSubtitles.eventKind(null));
    }

    /** The subtitle takes the wool's colour from its name; an unnamed wool stays white. */
    @Test public void theSubtitleFollowsTheWoolColour(){
        assertNotEquals(CtwSubtitles.woolTint("picked up the blue wool"),0xFFFFFF);
        assertNotEquals(CtwSubtitles.woolTint("captured the light blue wool"),CtwSubtitles.woolTint("captured the blue wool"));
        assertEquals(0xFFFFFF,CtwSubtitles.woolTint("picked up the wool"));
        assertEquals(0xFFFFFF,CtwSubtitles.woolTint(null));
    }
}

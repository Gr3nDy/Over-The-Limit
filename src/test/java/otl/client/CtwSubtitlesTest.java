package otl.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class CtwSubtitlesTest {
    @Test public void onlyWoolBroadcastsBecomeSubtitles(){
        assertEquals(1,CtwSubtitles.eventKind("Steve picked up the Blue Wool!"));
        assertEquals(1,CtwSubtitles.eventKind("(Blue) Lime Wool was picked up by yatty95 for Blue"));
        assertEquals(2,CtwSubtitles.eventKind("Alex captured the Red Wool"));
        assertEquals(0,CtwSubtitles.eventKind("Steve picked up a sword"));
        assertEquals(0,CtwSubtitles.eventKind("Blue team captured the point"));
        assertEquals(0,CtwSubtitles.eventKind(null));
    }

    @Test public void theHudEditorAcceptsTheSubtitlePosition(){
        assertTrue(HudLayout.valid(HudLayout.CTW));
        assertTrue(HudLayout.valid("ctw_subtitle"));
    }
}

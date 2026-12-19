package otl.client;

import com.google.gson.JsonObject;
import org.junit.Test;

import static org.junit.Assert.*;

public class EventSubtitlesTest {
    @Test public void pickupAndCaptureBroadcastsBecomeSubtitlesAcrossGamemodes(){
        assertEquals(1,EventSubtitles.eventKind("Steve picked up the Blue Wool!"));
        assertEquals(1,EventSubtitles.eventKind("(Blue) Lime Wool was picked up by yatty95 for Blue"));
        assertEquals(2,EventSubtitles.eventKind("Alex captured the Red Wool"));
        assertEquals(2,EventSubtitles.eventKind("(Blue) Lime Wool was captured by yatty95 for Blue"));
        // Flags (CTF/KOTF/Touchdown) and the Touchdown football use the same broadcast shapes.
        assertEquals(1,EventSubtitles.eventKind("DangerMode picked up the Flag"));
        assertEquals(1,EventSubtitles.eventKind("Alex picked up the Blue Flag"));
        assertEquals(2,EventSubtitles.eventKind("DangerMode captured the Flag"));
        assertEquals(2,EventSubtitles.eventKind("(Red) Blue Flag was captured by DangerMode for Red"));
        assertEquals(1,EventSubtitles.eventKind("Alex picked up the Football"));
        assertEquals(2,EventSubtitles.eventKind("Alex captured the Blue Football!"));
    }

    @Test public void otherChatAndPlayerLinesNeverBecomeSubtitles(){
        assertEquals(0,EventSubtitles.eventKind("Steve picked up a sword"));
        assertEquals(0,EventSubtitles.eventKind("Blue team captured the point"));
        assertEquals(0,EventSubtitles.eventKind("To win capture the wool"));
        assertEquals(0,EventSubtitles.eventKind("Capture the Wool by jcane"));
        assertEquals(0,EventSubtitles.eventKind("Alex: I picked up the Blue Wool!"));
        assertEquals(0,EventSubtitles.eventKind("<Alex> Alex captured the Red Wool"));
        assertEquals(0,EventSubtitles.eventKind("(Party) Alex: DangerMode picked up the Flag"));
        assertEquals(0,EventSubtitles.eventKind("Alex replied to Steve: nice wool capture"));
        assertEquals(0,EventSubtitles.eventKind("(Blue) Lime Wool was picked up"));
        assertEquals(0,EventSubtitles.eventKind("DangerMode dropped the Flag"));
        assertEquals(0,EventSubtitles.eventKind(null));
        assertEquals(0,EventSubtitles.eventKind(""));
    }

    @Test public void legacyCtwChoicesMoveToEventSubtitles(){
        JsonObject legacy=new JsonObject();
        legacy.addProperty("ctw",true);
        legacy.addProperty("ctw_pickup_subtitle",false);
        legacy.addProperty("ctw_capture_subtitle",false);
        legacy.addProperty("ctw_hide_chat",false);
        try{
            UtilitySettings.read(legacy);
            assertTrue(UtilitySettings.subtitles);
            assertFalse(UtilitySettings.subtitlePickup);
            assertFalse(UtilitySettings.subtitleCapture);
            assertFalse(UtilitySettings.subtitleHideChat);
            assertTrue(UtilitySettings.snapshot().get("subtitles").getAsBoolean());
            assertFalse(UtilitySettings.snapshot().get("subtitle_pickup").getAsBoolean());
        }finally{
            UtilitySettings.restore("subtitles","subtitle_pickup","subtitle_capture","subtitle_hide_chat");
        }
    }

    @Test public void theModuleIsItsOwnDedicatedEntry(){
        assertNotNull(OtlModule.byId("event_subtitles"));
        assertNull(OtlModule.byId("ctw"));
        assertTrue(HudLayout.valid(HudLayout.SUBTITLES));
        assertTrue(HudLayout.valid("ctw_subtitle")); // saved subtitle positions keep working
    }

    /** The modules screen and settings headers look up labels/<id>.png and modules/<id>.png by id. */
    @Test public void everyModuleHasItsCardArtAndLabel(){
        for(OtlModule m:OtlModule.ALL){
            assertNotNull("missing card art for "+m.id,EventSubtitlesTest.class.getResource("/assets/otl/textures/modules/"+m.id+".png"));
            assertNotNull("missing label for "+m.id,EventSubtitlesTest.class.getResource("/assets/otl/textures/menu/labels/"+m.id+".png"));
        }
    }
}

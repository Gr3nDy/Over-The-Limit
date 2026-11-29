package otl.client;

import org.junit.Test;
import static org.junit.Assert.*;

public class UpdateNoticeTest {
    @Test public void aNewerReleaseIsRecognised(){
        assertTrue(UpdateNotice.newer("v0.7.2","0.7.1"));
        assertTrue(UpdateNotice.newer("0.8.0","0.7.9"));
        // Numeric, not textual: 10 comes after 9.
        assertTrue(UpdateNotice.newer("v0.10.0","0.9.9"));
        assertTrue(UpdateNotice.newer("v1.0.0","0.10.0"));
    }

    @Test public void theSameOrOlderReleaseSaysNothing(){
        assertFalse(UpdateNotice.newer("v0.7.1","0.7.1"));
        assertFalse(UpdateNotice.newer("0.7.0","0.7.1"));
        assertFalse(UpdateNotice.newer("v0.6.9","0.7.1"));
        // A tag with no numbers, or a build string, must not be read as an upgrade.
        assertFalse(UpdateNotice.newer("nightly","0.7.1"));
        assertFalse(UpdateNotice.newer(null,"0.7.1"));
        assertFalse(UpdateNotice.newer("v0.7.1",""));
    }

    @Test public void theReleaseTagIsReadFromTheApiReply(){
        assertEquals("v0.7.2",UpdateNotice.tagOf("{\"tag_name\":\"v0.7.2\",\"name\":\"OTL v0.7.2\"}"));
        assertNull(UpdateNotice.tagOf("{\"message\":\"Not Found\"}"));
        assertNull(UpdateNotice.tagOf("<html>rate limited</html>"));
        assertNull(UpdateNotice.tagOf("{\"tag_name\":null}"));
    }

    @Test public void versionCommandReportsTheCachedUpdateState() throws Exception {
        java.lang.reflect.Field tag=UpdateNotice.class.getDeclaredField("latestTag");tag.setAccessible(true);
        String before=(String)tag.get(null);
        try{
            tag.set(null,null);
            assertTrue(Otl.versionMessage().contains("Update: checking"));
            tag.set(null,"");
            assertTrue(Otl.versionMessage().contains("Update unavailable"));
            tag.set(null,Otl.VERSION);
            assertTrue(Otl.versionMessage().contains("Up to date"));
            tag.set(null,"v999.0.0");
            assertTrue(Otl.versionMessage().contains("Update v999.0.0 available"));
        }finally{tag.set(null,before);}
    }

    @Test public void theUpdateLineOpensTheReleaseItNames() throws Exception {
        assertTrue(UpdateNotice.releasePage("v1.2.3").endsWith("/tag/v1.2.3"));
        java.lang.reflect.Field tag=UpdateNotice.class.getDeclaredField("latestTag");tag.setAccessible(true);
        String before=(String)tag.get(null);
        try{
            tag.set(null,"v999.0.0");
            net.minecraft.util.IChatComponent status=Otl.versionComponent().getSiblings().get(0);
            net.minecraft.event.ClickEvent click=status.getChatStyle().getChatClickEvent();
            assertNotNull(click);
            assertEquals(net.minecraft.event.ClickEvent.Action.OPEN_URL,click.getAction());
            assertEquals(UpdateNotice.releasePage("v999.0.0"),click.getValue());
            tag.set(null,Otl.VERSION);
            assertNull(Otl.versionComponent().getSiblings().get(0).getChatStyle().getChatClickEvent());
        }finally{tag.set(null,before);}
    }

    @Test public void anOldCheckIsNotReportedAsUpToDate() throws Exception {
        java.lang.reflect.Field tag=UpdateNotice.class.getDeclaredField("latestTag");tag.setAccessible(true);
        java.lang.reflect.Field checked=UpdateNotice.class.getDeclaredField("checkedAt");checked.setAccessible(true);
        String beforeTag=(String)tag.get(null);long beforeChecked=(Long)checked.get(null);
        try{
            tag.set(null,Otl.VERSION);
            checked.set(null,System.currentTimeMillis()-120000L);
            assertTrue(Otl.versionMessage().contains("Update: checking"));
            assertNull(Otl.versionComponent().getSiblings().get(0).getChatStyle().getChatClickEvent());
            checked.set(null,System.currentTimeMillis());
            assertTrue(Otl.versionMessage().contains("Up to date"));
        }finally{tag.set(null,beforeTag);checked.set(null,beforeChecked);}
    }
}

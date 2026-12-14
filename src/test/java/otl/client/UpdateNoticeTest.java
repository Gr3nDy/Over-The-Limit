package otl.client;

import java.io.File;
import org.junit.Test;

import static org.junit.Assert.*;

public class UpdateNoticeTest {
    @Test public void digestIsReadFromTheJarAsset(){
        String json="{\"assets\":[{\"name\":\"OTL-source.jar\",\"digest\":\"sha256:aaaa\"},"
            +"{\"name\":\"OTL.jar\",\"digest\":\"sha256:0123abcd\"}]}";
        assertEquals("0123abcd",UpdateNotice.digestOf(json,"OTL.jar"));
        assertNull(UpdateNotice.digestOf(json,"missing.jar"));
        assertNull(UpdateNotice.digestOf(null,"OTL.jar"));
    }

    /** The swap script backs the old jar up first, then retries the move until the game exits. */
    @Test public void updaterScriptBacksUpThenSwapsAndSelfDeletes(){
        String script=UpdateNotice.updaterScript(
            new File("mods/OTL-update.tmp"),new File("mods/OTL.jar"),new File("mods/OTL-old.jar"));
        assertTrue(script.contains("copy /y"));
        assertTrue(script.contains("OTL-old.jar"));
        assertTrue(script.indexOf("copy /y")<script.indexOf("move /y"));
        assertTrue(script.contains(":wait"));
        assertTrue(script.contains("del \"%~f0\""));
    }
}

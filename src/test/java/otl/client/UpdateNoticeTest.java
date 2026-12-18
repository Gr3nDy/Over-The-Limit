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
            new File("mods/OTL-update.tmp"),new File("mods/OTL.jar"),new File("mods/OTL-old.jar.bak"));
        assertTrue(script.contains("copy /y"));
        assertTrue(script.contains("OTL-old.jar.bak"));
        assertTrue(script.indexOf("copy /y")<script.indexOf("move /y"));
        assertTrue(script.contains(":wait"));
        assertTrue(script.contains("del \"%~f0\""));
    }

    /** The release jar must carry version.txt naming the tag, or /otl update rejects it. */
    @Test public void downloadedJarMustCarryMatchingVersionEntry()throws Exception{
        File jar=File.createTempFile("otl-verify",".jar");
        jar.deleteOnExit();
        try(java.util.zip.ZipOutputStream out=new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(jar))){
            out.putNextEntry(new java.util.zip.ZipEntry("otl/client/Otl.class"));
            out.write(new byte[]{1});
            out.closeEntry();
            out.putNextEntry(new java.util.zip.ZipEntry("version.txt"));
            out.write("v0.12.2\n".getBytes("UTF-8"));
            out.closeEntry();
        }
        assertTrue(UpdateNotice.verifies(jar,"v0.12.2"));
        assertFalse(UpdateNotice.verifies(jar,"v0.12.3"));
    }
}

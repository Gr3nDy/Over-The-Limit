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
        assertNull(UpdateNotice.digestOf("{\"assets\":[{\"name\":\"OTL.jar\"}]}","OTL.jar"));
        assertEquals("aa",UpdateNotice.digestOf("{\"assets\":[{\"digest\":\"sha256:aa\",\"name\":\"OTL.jar\"}]}","OTL.jar"));
        assertEquals("bbcc",UpdateNotice.digestOf(
            "{\"assets\":[{\"digest\":\"sha256:bbcc\",\"size\":1,\"name\":\"OTL.jar\"},{\"name\":\"other\",\"digest\":\"sha256:dd\"}]}",
            "OTL.jar"));
    }

    /** The swap waits for the game to release the jar, renames old to backup then tmp to target, and rolls back on failure. */
    @Test public void updaterScriptRenamesOldThenNewAndRollsBack(){
        String script=UpdateNotice.updaterScript(
            new File("mods/OTL-update.tmp"),new File("mods/OTL.jar"),new File("mods/OTL-old.jar.bak"));
        assertFalse("no full jar copy",script.contains("copy /y"));
        assertTrue(script.contains("OTL-old.jar.bak"));
        int toBackup=script.indexOf(".jar\" \""+new File("mods/OTL-old.jar.bak").getAbsolutePath());
        int toTarget=script.indexOf("OTL-update.tmp\" \""+new File("mods/OTL.jar").getAbsolutePath());
        assertTrue("backup rename before install",toBackup>0&&toBackup<toTarget);
        assertTrue("rollback restores backup",script.contains(":rollback"));
        assertTrue(script.indexOf(":rollback")>toTarget);
        int deleteBackup=script.indexOf("del /q \""+new File("mods/OTL-old.jar.bak").getAbsolutePath()+"\"");
        assertTrue("backup deleted after successful swap",deleteBackup>toTarget&&deleteBackup<script.indexOf("del \"%~f0\""));
        assertTrue(script.contains("OTL-old.jar\""));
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

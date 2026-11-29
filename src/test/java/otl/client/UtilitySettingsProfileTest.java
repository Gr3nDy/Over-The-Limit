package otl.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class UtilitySettingsProfileTest {
    @Test public void vanillaBossHealthSettingDefaultsOffPersistsAndResets(){
        boolean before=UtilitySettings.teamBarHideVanillaBossHealth;
        try{
            assertFalse(UtilitySettings.DEFAULTS.get("team_bar_hide_vanilla_boss_health").getAsBoolean());
            JsonObject setting=new JsonObject();setting.addProperty("team_bar_hide_vanilla_boss_health",true);
            UtilitySettings.read(setting);
            assertTrue(UtilitySettings.snapshot().get("team_bar_hide_vanilla_boss_health").getAsBoolean());
            UtilitySettings.restore("team_bar_hide_vanilla_boss_health");
            assertFalse(UtilitySettings.teamBarHideVanillaBossHealth);
        }finally{UtilitySettings.teamBarHideVanillaBossHealth=before;}
    }
    @Test public void numbersModePersistsAndResets(){
        boolean numbers=UtilitySettings.teamBarNumbers;
        try{
            assertFalse(UtilitySettings.DEFAULTS.get("team_bar_numbers").getAsBoolean());
            JsonObject settings=new JsonObject();
            settings.addProperty("team_bar_numbers",true);
            UtilitySettings.read(settings);
            assertTrue(UtilitySettings.teamBarNumbers);
            assertTrue(UtilitySettings.snapshot().get("team_bar_numbers").getAsBoolean());
            UtilitySettings.restore("team_bar_numbers");
            assertFalse(UtilitySettings.teamBarNumbers);
        }finally{UtilitySettings.teamBarNumbers=numbers;}
    }
    @Test public void autoVoteOptionsDefaultOffPersistAndReset(){
        boolean favorites=UtilitySettings.autoVoteFavorites,random=UtilitySettings.autoVoteRandom;
        try{
            assertFalse(UtilitySettings.DEFAULTS.get("auto_vote_favorites").getAsBoolean());
            assertFalse(UtilitySettings.DEFAULTS.get("auto_vote_random").getAsBoolean());
            JsonObject settings=new JsonObject();
            settings.addProperty("auto_vote_favorites",true);settings.addProperty("auto_vote_random",true);
            UtilitySettings.read(settings);
            assertTrue(UtilitySettings.autoVoteFavorites);assertTrue(UtilitySettings.autoVoteRandom);
            assertTrue(UtilitySettings.snapshot().get("auto_vote_favorites").getAsBoolean());
            assertTrue(UtilitySettings.snapshot().get("auto_vote_random").getAsBoolean());
            UtilitySettings.restore("auto_vote_favorites","auto_vote_random");
            assertFalse(UtilitySettings.autoVoteFavorites);assertFalse(UtilitySettings.autoVoteRandom);
        }finally{UtilitySettings.autoVoteFavorites=favorites;UtilitySettings.autoVoteRandom=random;}
    }
    @Test public void galleryFiltersPersistClampAndReset(){
        int source=UtilitySettings.gallerySource;
        String mode=UtilitySettings.galleryMode;
        boolean favorites=UtilitySettings.galleryFavoritesOnly,bundled=UtilitySettings.galleryBundledOnly;
        try{
            assertEquals(0,UtilitySettings.DEFAULTS.get("gallery_source").getAsInt());
            assertEquals("",UtilitySettings.DEFAULTS.get("gallery_mode").getAsString());
            assertFalse(UtilitySettings.DEFAULTS.get("gallery_favorites_only").getAsBoolean());
            assertFalse(UtilitySettings.DEFAULTS.get("gallery_bundled_only").getAsBoolean());
            JsonObject settings=new JsonObject();
            settings.addProperty("gallery_source",9);
            settings.addProperty("gallery_mode","CTW");
            settings.addProperty("gallery_favorites_only",true);
            settings.addProperty("gallery_bundled_only",true);
            UtilitySettings.read(settings);
            assertEquals(2,UtilitySettings.gallerySource);
            assertEquals("ctw",UtilitySettings.galleryMode);
            assertTrue(UtilitySettings.galleryFavoritesOnly);assertTrue(UtilitySettings.galleryBundledOnly);
            JsonObject saved=UtilitySettings.snapshot();
            assertEquals(2,saved.get("gallery_source").getAsInt());
            assertEquals("ctw",saved.get("gallery_mode").getAsString());
            assertTrue(saved.get("gallery_favorites_only").getAsBoolean());
            assertTrue(saved.get("gallery_bundled_only").getAsBoolean());
            UtilitySettings.restore("gallery_source","gallery_mode","gallery_favorites_only","gallery_bundled_only");
            assertEquals(0,UtilitySettings.gallerySource);assertEquals("",UtilitySettings.galleryMode);
            assertFalse(UtilitySettings.galleryFavoritesOnly);assertFalse(UtilitySettings.galleryBundledOnly);
        }finally{
            UtilitySettings.gallerySource=source;UtilitySettings.galleryMode=mode;
            UtilitySettings.galleryFavoritesOnly=favorites;UtilitySettings.galleryBundledOnly=bundled;
        }
    }
    @Test public void controlPointTrackingDefaultsOnPersistsAndResets(){
        boolean before=UtilitySettings.teamBarControlPoints;
        try{
            assertTrue(UtilitySettings.DEFAULTS.get("team_bar_control_points").getAsBoolean());
            JsonObject setting=new JsonObject();setting.addProperty("team_bar_control_points",false);
            UtilitySettings.read(setting);
            assertFalse(UtilitySettings.teamBarControlPoints);
            assertFalse(UtilitySettings.snapshot().get("team_bar_control_points").getAsBoolean());
            UtilitySettings.restore("team_bar_control_points");
            assertTrue(UtilitySettings.teamBarControlPoints);
        }finally{UtilitySettings.teamBarControlPoints=before;}
    }
    @Test public void deadHeadOpacityPersistsClampsAndResets(){
        int before=UtilitySettings.teamBarDeadOpacity;
        try{
            JsonObject setting=new JsonObject();
            setting.addProperty("team_bar_dead_opacity",75);
            UtilitySettings.read(setting);
            assertEquals(75,UtilitySettings.snapshot().get("team_bar_dead_opacity").getAsInt());
            setting.addProperty("team_bar_dead_opacity",0);
            UtilitySettings.read(setting);
            assertEquals(25,UtilitySettings.teamBarDeadOpacity);
            UtilitySettings.restore("team_bar_dead_opacity");
            assertEquals(50,UtilitySettings.teamBarDeadOpacity);
        }finally{UtilitySettings.teamBarDeadOpacity=before;}
    }
    @Test public void factoryDefaultsAreCapturedForNewProfiles()throws Exception{
        Field field=UtilitySettings.class.getDeclaredField("DEFAULTS");field.setAccessible(true);
        JsonObject defaults=(JsonObject)field.get(null);
        assertEquals("Default",defaults.get("profile").getAsString());
        assertTrue(defaults.get("minimap").getAsBoolean());
        assertEquals(100,defaults.get("minimap_size").getAsInt());
        assertTrue(defaults.get("minimap_border").getAsBoolean());
        assertEquals(8,defaults.getAsJsonObject("hud_positions").entrySet().size());
        assertFalse(defaults.has("map_favorites"));
        assertFalse(defaults.has("selected_channels"));
        assertFalse(defaults.has("dev_hosts"));
        assertEquals(25,defaults.get("minimap_opacity").getAsInt());
        assertEquals(0,defaults.get("kill_background_opacity").getAsInt());
        assertEquals(100,defaults.get("chat_background_opacity").getAsInt());
        assertTrue(defaults.get("chat_scrollbar").getAsBoolean());
        // Every Team Bar option is per profile, including the display mode.
        assertFalse(defaults.get("team_bar_numbers").getAsBoolean());
        assertEquals(10,defaults.get("team_bar_players").getAsInt());
        assertEquals(90,defaults.get("team_bar_size").getAsInt());
        assertEquals(50,defaults.get("team_bar_dead_opacity").getAsInt());
        assertTrue(defaults.get("team_bar_objectives").getAsBoolean());
        assertEquals("Default",defaults.get("profile").getAsString());
    }
    @Test public void shippedDefaultProfileMatchesRequestedJson()throws Exception{
        JsonObject expected=new JsonParser().parse(new InputStreamReader(
            getClass().getResourceAsStream("/default-profile.json"),StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(expected,UtilitySettings.DEFAULTS);
    }
}

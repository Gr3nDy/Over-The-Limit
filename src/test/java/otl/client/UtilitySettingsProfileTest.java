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
        boolean module=UtilitySettings.autovote;
        boolean favorites=UtilitySettings.autoVoteFavorites,random=UtilitySettings.autoVoteRandom;
        boolean unvote=UtilitySettings.autoUnvote;
        int delay=UtilitySettings.autoUnvoteDelay;
        boolean afkMessages=UtilitySettings.autoVoteAfkMessages;
        try{
            assertFalse(UtilitySettings.DEFAULTS.get("autovote").getAsBoolean());
            assertFalse(UtilitySettings.DEFAULTS.get("auto_vote_favorites").getAsBoolean());
            assertFalse(UtilitySettings.DEFAULTS.get("auto_vote_random").getAsBoolean());
            assertFalse(UtilitySettings.DEFAULTS.get("auto_unvote").getAsBoolean());
            assertEquals(4000,UtilitySettings.DEFAULTS.get("auto_unvote_delay").getAsInt());
            assertTrue(UtilitySettings.DEFAULTS.get("auto_vote_afk_messages").getAsBoolean());
            JsonObject settings=new JsonObject();
            settings.addProperty("autovote",true);
            settings.addProperty("auto_vote_favorites",true);settings.addProperty("auto_vote_random",true);
            settings.addProperty("auto_unvote",true);settings.addProperty("auto_unvote_delay",2500);
            settings.addProperty("auto_vote_afk_messages",false);
            UtilitySettings.read(settings);
            assertTrue(UtilitySettings.autovote);
            assertTrue(UtilitySettings.autoVoteFavorites);assertTrue(UtilitySettings.autoVoteRandom);
            assertTrue(UtilitySettings.autoUnvote);assertEquals(2500,UtilitySettings.autoUnvoteDelay);
            assertFalse(UtilitySettings.autoVoteAfkMessages);
            assertTrue(UtilitySettings.snapshot().get("autovote").getAsBoolean());
            assertTrue(UtilitySettings.snapshot().get("auto_vote_favorites").getAsBoolean());
            assertTrue(UtilitySettings.snapshot().get("auto_vote_random").getAsBoolean());
            assertTrue(UtilitySettings.snapshot().get("auto_unvote").getAsBoolean());
            assertEquals(2500,UtilitySettings.snapshot().get("auto_unvote_delay").getAsInt());
            assertFalse(UtilitySettings.snapshot().get("auto_vote_afk_messages").getAsBoolean());
            // A saved gap of 0 would unvote before the server counts the vote.
            JsonObject low=new JsonObject();
            low.addProperty("auto_unvote_delay",0);
            UtilitySettings.read(low);
            assertEquals(500,UtilitySettings.autoUnvoteDelay);
            UtilitySettings.restore("autovote","auto_vote_favorites","auto_vote_random","auto_unvote","auto_unvote_delay","auto_vote_afk_messages");
            assertFalse(UtilitySettings.autovote);
            assertFalse(UtilitySettings.autoVoteFavorites);assertFalse(UtilitySettings.autoVoteRandom);
            assertFalse(UtilitySettings.autoUnvote);assertEquals(4000,UtilitySettings.autoUnvoteDelay);
            assertTrue(UtilitySettings.autoVoteAfkMessages);
        }finally{
            UtilitySettings.autovote=module;
            UtilitySettings.autoVoteFavorites=favorites;UtilitySettings.autoVoteRandom=random;
            UtilitySettings.autoUnvote=unvote;UtilitySettings.autoUnvoteDelay=delay;
            UtilitySettings.autoVoteAfkMessages=afkMessages;
        }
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
    @Test public void masterTogglePersistsGloballyAndProfilesCannotOverrideIt(){
        boolean before=UtilitySettings.otlEnabled;
        try{
            assertTrue(UtilitySettings.enabled());
            assertFalse(UtilitySettings.DEFAULTS.has("otl_enabled"));
            JsonObject settings=new JsonObject();settings.addProperty("otl_enabled",false);
            UtilitySettings.read(settings);
            assertFalse(UtilitySettings.enabled());
            assertFalse(UtilitySettings.snapshot().get("otl_enabled").getAsBoolean());
            assertFalse(UtilitySettings.profileSnapshot().has("otl_enabled"));
            UtilitySettings.read(UtilitySettings.DEFAULTS);
            assertFalse("reset defaults must not turn OTL back on",UtilitySettings.enabled());
        }finally{UtilitySettings.otlEnabled=before;}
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
    @Test public void ignoredPlayersPersistGloballyAreDedupedAndResetKeepsThem(){
        java.util.List<String> before=UtilitySettings.ignoredPlayerList();
        java.util.List<String> beforeLiterals=new java.util.ArrayList<>(UtilitySettings.ignoredPlayers);
        java.util.Map<String,String> beforeIds=new java.util.LinkedHashMap<>(UtilitySettings.ignoredIds);
        try{
            UtilitySettings.ignoredIds.clear();UtilitySettings.refreshIgnoredLower();
            com.google.gson.JsonObject settings=new com.google.gson.JsonObject();
            com.google.gson.JsonArray ignore=new com.google.gson.JsonArray();
            ignore.add(new com.google.gson.JsonPrimitive("Alex"));ignore.add(new com.google.gson.JsonPrimitive("alex"));ignore.add(new com.google.gson.JsonPrimitive("bad name"));ignore.add(new com.google.gson.JsonPrimitive("Bob_2"));
            settings.add("ignored_players",ignore);
            UtilitySettings.read(settings);
            org.junit.Assert.assertTrue(UtilitySettings.isIgnored("ALEX"));
            org.junit.Assert.assertTrue(UtilitySettings.isIgnored("bob_2"));
            org.junit.Assert.assertFalse(UtilitySettings.isIgnored("Steve"));
            org.junit.Assert.assertEquals(2,UtilitySettings.ignoredPlayerList().size());
            assertTrue(UtilitySettings.snapshot().getAsJsonArray("ignored_players").size()==2);
            assertFalse(UtilitySettings.profileSnapshot().has("ignored_players"));
            assertFalse(UtilitySettings.addIgnored("ALEX"));
            assertFalse(UtilitySettings.addIgnored("bad name"));
            assertTrue(UtilitySettings.addIgnored("Steve"));
            assertTrue(UtilitySettings.removeIgnored("alex"));
            assertFalse(UtilitySettings.removeIgnored("alex"));
            assertFalse(UtilitySettings.isIgnored("Alex"));
            // Global list survives a profile default reset.
            UtilitySettings.resetDefaults();
            org.junit.Assert.assertTrue(UtilitySettings.isIgnored("Steve"));
            org.junit.Assert.assertTrue(UtilitySettings.isIgnored("Bob_2"));
        }finally{
            UtilitySettings.ignoredPlayers.clear();UtilitySettings.ignoredPlayers.addAll(beforeLiterals);
            UtilitySettings.ignoredIds.clear();UtilitySettings.ignoredIds.putAll(beforeIds);
            UtilitySettings.refreshIgnoredLower();
        }
    }
    @Test public void ignoredIdsDedupeLoadUpdateUnignoreAndSurviveReset(){
        String uuid="811c1b4c-e123-421d-b918-d8fed782c639",uuid2="60cf4bfd-6519-4e8c-a764-76f896f956fd";
        java.util.List<String> beforeLiterals=new java.util.ArrayList<>(UtilitySettings.ignoredPlayers);
        java.util.Map<String,String> beforeIds=new java.util.LinkedHashMap<>(UtilitySettings.ignoredIds);
        try{
            com.google.gson.JsonObject settings=new com.google.gson.JsonObject();
            com.google.gson.JsonArray ignore=new com.google.gson.JsonArray();
            ignore.add(new com.google.gson.JsonPrimitive("oldname"));ignore.add(new com.google.gson.JsonPrimitive("Alex"));
            settings.add("ignored_players",ignore);
            com.google.gson.JsonObject ids=new com.google.gson.JsonObject();
            ids.addProperty(uuid.toUpperCase(java.util.Locale.ROOT),"OldName");
            ids.addProperty("not-a-uuid","Ghost");
            settings.add("ignored_ids",ids);
            UtilitySettings.read(settings);
            assertTrue(UtilitySettings.isIgnored("oldname"));
            assertTrue(UtilitySettings.isIgnored("ALEX"));
            assertEquals(2,UtilitySettings.ignoredCount());
            assertNull(UtilitySettings.ignoredLiteral("OldName"));
            assertTrue(UtilitySettings.snapshot().getAsJsonObject("ignored_ids").has(uuid));
            assertFalse(UtilitySettings.profileSnapshot().has("ignored_ids"));
            // Rename updates the matched name without losing the ignore.
            assertTrue(UtilitySettings.updateIgnoredIdName(uuid,"Renamed"));
            assertTrue(UtilitySettings.isIgnored("renamed"));
            assertFalse(UtilitySettings.isIgnored("OldName"));
            assertTrue(UtilitySettings.removeIgnored("RENAMED"));
            assertFalse(UtilitySettings.isIgnored("renamed"));
            // Ignoring a literal and then seeing the account online upgrades it to the UUID entry.
            assertTrue(UtilitySettings.addIgnored("OfflineGuy"));
            assertEquals(2,UtilitySettings.ignoredCount());
            assertTrue(UtilitySettings.addIgnoredId(uuid2,"OfflineGuy"));
            assertNull(UtilitySettings.ignoredLiteral("OfflineGuy"));
            assertEquals(uuid2,UtilitySettings.ignoredIdForName("OfflineGuy"));
            assertEquals(2,UtilitySettings.ignoredCount());
            // Changing the same UUID to its new name keeps one entry.
            assertTrue(UtilitySettings.updateIgnoredIdName(uuid2,"FreshName"));
            assertTrue(UtilitySettings.isIgnored("FreshName"));
            assertFalse(UtilitySettings.isIgnored("OfflineGuy"));
            // The global account list survives a profile reset in both directions.
            UtilitySettings.resetDefaults();
            assertTrue(UtilitySettings.isIgnored("FreshName"));
            assertTrue(UtilitySettings.isIgnored("Alex"));
            // Combined cap applies to both lists, not to each separately.
            UtilitySettings.ignoredPlayers.clear();UtilitySettings.ignoredIds.clear();
            for(int i=0;i<UtilitySettings.MAX_IGNORED;i++)UtilitySettings.ignoredPlayers.add("P"+i);
            UtilitySettings.refreshIgnoredLower();
            assertFalse(UtilitySettings.addIgnoredId(uuid,"OverCap"));
        }finally{
            UtilitySettings.ignoredPlayers.clear();UtilitySettings.ignoredPlayers.addAll(beforeLiterals);
            UtilitySettings.ignoredIds.clear();UtilitySettings.ignoredIds.putAll(beforeIds);
            UtilitySettings.refreshIgnoredLower();
        }
    }
    @Test public void shippedDefaultProfileMatchesRequestedJson()throws Exception{
        JsonObject expected=new JsonParser().parse(new InputStreamReader(
            getClass().getResourceAsStream("/default-profile.json"),StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(expected,UtilitySettings.DEFAULTS);
    }
}

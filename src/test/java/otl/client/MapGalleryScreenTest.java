package otl.client;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class MapGalleryScreenTest {
    @Test public void sidebarScrollClampsToAvailableHeight(){
        assertEquals(0,MapGalleryScreen.clampScroll(5,4,10));
        assertEquals(0,MapGalleryScreen.clampScroll(-3,20,6));
        assertEquals(14,MapGalleryScreen.clampScroll(30,20,6));
        assertEquals(2,MapGalleryScreen.clampScroll(2,20,6));
    }

    @Test public void gameTagsFollowTheResourcePileTaxonomy(){
        // Folder -> the site's own tags; ctw/dt* maps carry several.
        assertTrue(Arrays.asList(MapTags.games("ctw/outlyne")).contains("wool"));
        assertTrue(Arrays.asList(MapTags.games("PublicMaps/main/DTM/ximorta")).contains("monument"));
        assertTrue(Arrays.asList(MapTags.games("koth/longshot")).contains("hill"));
        assertTrue(Arrays.asList(MapTags.games("koth/longshot")).contains("king"));
        assertFalse(Arrays.asList(MapTags.games("koth/longshot")).contains("wool"));
        assertEquals(0,MapTags.games("mixed/whatever").length);
        for(String tag:MapTags.games("ctw/outlyne"))assertTrue(tag,Arrays.asList(MapTags.GAMES).contains(tag));
    }

    @Test public void sourceModeFavoritesAndBundledFiltersCombine(){
        Set<String> oldFavorites=new LinkedHashSet<>(UtilitySettings.mapFavorites);
        List<String> catalog=Arrays.asList(
            "PublicMaps/main/ctw/public_only",
            "CommunityMaps/master/ctw/community_only",
            "CommunityMaps/master/arcade/remote_arcade");
        try{
            UtilitySettings.mapFavorites.clear();
            List<String> all=MapGalleryScreen.filterPaths("",catalog,0,"",false,false);
            assertTrue(all.contains("CommunityMaps/master/ctw/allure/map.png"));
            assertTrue(all.contains("PublicMaps/main/ctw/public_only/map.png"));
            assertTrue(all.contains("CommunityMaps/master/arcade/remote_arcade/map.png"));

            List<String> publicOnly=MapGalleryScreen.filterPaths("",catalog,2,"",false,false);
            assertTrue(publicOnly.contains("PublicMaps/main/ctw/public_only/map.png"));
            assertFalse(publicOnly.contains("CommunityMaps/master/ctw/allure/map.png"));

            List<String> community=MapGalleryScreen.filterPaths("",catalog,1,"",false,false);
            assertTrue(community.contains("CommunityMaps/master/ctw/allure/map.png"));
            assertFalse(community.contains("PublicMaps/main/ctw/public_only/map.png"));

            List<String> wool=MapGalleryScreen.filterPaths("",catalog,0,"wool",false,false);
            assertTrue(wool.contains("CommunityMaps/master/ctw/allure/map.png"));
            assertTrue(wool.contains("PublicMaps/main/ctw/public_only/map.png"));
            assertFalse(wool.contains("CommunityMaps/master/arcade/remote_arcade/map.png"));

            List<String> arcade=MapGalleryScreen.filterPaths("",catalog,0,"arcade",false,false);
            assertTrue(arcade.contains("CommunityMaps/master/arcade/remote_arcade/map.png"));
            assertFalse(arcade.contains("CommunityMaps/master/ctw/allure/map.png"));

            UtilitySettings.mapFavorites.add("CommunityMaps/master/ctw/allure");
            List<String> favorites=MapGalleryScreen.filterPaths("",catalog,0,"",true,false);
            assertEquals(Collections.singletonList("CommunityMaps/master/ctw/allure/map.png"),favorites);

            List<String> bundled=MapGalleryScreen.filterPaths("",catalog,0,"",false,true);
            assertTrue(bundled.contains("CommunityMaps/master/ctw/allure/map.png"));
            assertFalse(bundled.contains("CommunityMaps/master/ctw/community_only/map.png"));
            assertFalse(bundled.contains("PublicMaps/main/ctw/public_only/map.png"));

            List<String> modes=MapGalleryScreen.modeValues(catalog);
            assertEquals("",modes.get(0));
            assertTrue(modes.contains("wool"));assertTrue(modes.contains("arcade"));
            assertFalse(modes.contains("ctw"));
        }finally{
            UtilitySettings.mapFavorites.clear();UtilitySettings.mapFavorites.addAll(oldFavorites);
        }
    }

    @Test public void variantKeepsTheNameItsMapDeclares(){
        assertEquals("christmas",MapInfo.folderVariant("arcade/standard/turf_warz/christmas"));
        assertEquals("",MapInfo.folderVariant("arcade/standard/turf_warz"));
        // A map whose own name is Christmas keeps it.
        assertEquals("",MapInfo.folderVariant("ctw/christmas"));

        String turf="<map><name>Turf Warz</name><variant id=\"christmas\" world=\"christmas\">Christmas</variant></map>";
        assertEquals("Turf Warz Christmas",MapInfo.variantName(turf,"christmas"));
        assertEquals("",MapInfo.variantName(turf,"halloween"));

        String acapulco="<map><name>Acapulco</name><variant id=\"halloween\" world=\"halloween\" override=\"true\">Acapumpkin</variant></map>";
        assertEquals("Acapumpkin",MapInfo.variantName(acapulco,"halloween"));

        String unnamed="<map><name>Thing</name><variant id=\"pride\" world=\"pride\"></variant></map>";
        assertEquals("",MapInfo.variantName(unnamed,"pride"));
        assertEquals("",MapInfo.variantName(null,"pride"));

        // A world folder with no XML of its own takes the base map's name, or its overriding variant label.
        String sands="<map><name>Shifty Sands</name><variant id=\"default\" world=\"default\"/>"
            +"<variant id=\"halloween\" world=\"halloween\" override=\"true\">Tricky Sands</variant></map>";
        assertEquals("Shifty Sands",MapInfo.worldName(sands,"ctf/shifty_sands/default"));
        assertEquals("Tricky Sands",MapInfo.worldName(sands,"ctf/shifty_sands/halloween"));
        assertEquals("",MapInfo.worldName(sands,"ctf/shifty_sands"));
        assertEquals("",MapInfo.worldName(null,"ctf/shifty_sands/default"));
        // A variant id that is not a seasonal folder name still names its world.
        String ranch="<map><name>Water Drop: Directrix</name><variant id=\"ranch\" world=\"ranch\" override=\"true\">Water Drop: King Ranch</variant></map>";
        assertEquals("Water Drop: King Ranch",MapInfo.worldName(ranch,"arcade/water_drop_directrix/ranch"));
    }

    @Test public void teamsFilterUsesTheMapXml() throws Exception{
        awaitNames();
        assertEquals(6,MapPreview.teams("CommunityMaps/master/ctf/odin"));
        assertEquals(4,MapPreview.teams("CommunityMaps/master/ctw/outlyne"));
        assertEquals(-1,MapPreview.teams("CommunityMaps/master/ctw/does_not_exist"));
        assertTrue(MapGalleryScreen.teamFilterMatches(4,4));
        assertFalse(MapGalleryScreen.teamFilterMatches(4,6));
        assertTrue(MapGalleryScreen.teamFilterMatches(6,-1));
        assertFalse(MapGalleryScreen.teamFilterMatches(-1,6));
        // Site buckets: 6 teams falls in 5-7, 12 teams in 8+.
        assertTrue(MapGalleryScreen.teamFilterMatches(6,5));
        assertTrue(MapGalleryScreen.teamFilterMatches(7,5));
        assertFalse(MapGalleryScreen.teamFilterMatches(8,5));
        assertTrue(MapGalleryScreen.teamFilterMatches(12,8));
        assertTrue(MapGalleryScreen.teamFilterMatches(0,0));

        List<Integer> values=MapGalleryScreen.teamValues();
        assertEquals(Integer.valueOf(-1),values.get(0));
        assertEquals(Integer.valueOf(0),values.get(1));
        assertTrue(values.contains(4));
        assertTrue(values.contains(8));
        assertFalse(values.contains(6));

        List<String> six=MapGalleryScreen.filterPaths("Odin",null,0,"","",5,false,false);
        assertTrue(six.contains("CommunityMaps/master/ctf/odin/map.png"));
        List<String> four=MapGalleryScreen.filterPaths("Odin",null,0,"","",4,false,false);
        assertFalse(four.contains("CommunityMaps/master/ctf/odin/map.png"));
    }

    @Test public void aVariantOpensItsOwnFolderAndName() throws Exception{
        awaitNames();
        String query="CommunityMaps/master/ctw/constellation/christmas";
        MapInfo variant=MapInfo.findLocal(query);
        assertNotNull(variant);
        assertEquals("ctw/constellation/christmas",variant.dir);
        assertEquals("Coldstellation",variant.name);
        MapInfo base=MapInfo.findLocal("CommunityMaps/master/ctw/constellation");
        assertEquals("ctw/constellation",base.dir);
        assertEquals("Constellation",base.name);
    }

    @Test public void catalogRowsDoNotDuplicateBundledMaps(){
        // The public repository stores CTW/Outlyne; the jar stores ctw/outlyne.
        List<String> catalog=Collections.singletonList("PublicMaps/main/CTW/Outlyne");
        List<String> all=MapGalleryScreen.filterPaths("Outlyne",catalog,0,"","",-1,false,false);
        int matches=0;
        for(String path:all)if(path.toLowerCase(Locale.ROOT).endsWith("/outlyne/map.png"))matches++;
        assertEquals(1,matches);
    }

    @Test public void defaultWorldTakesTheBaseMapNameAndPicture() throws Exception{
        awaitNames();
        // The base folder ships only map.xml; its own "default" world ships the picture.
        List<String> shifty=MapGalleryScreen.filterPaths("Shifty Sands",null,0,"","",-1,false,false);
        int cards=0;
        for(String path:shifty){
            String dir=path.substring(0,path.length()-8);
            if(!dir.endsWith("shifty_sands")&&!dir.endsWith("shifty_sands/default"))continue;
            cards++;
            assertEquals("CommunityMaps/master/ctf/shifty_sands/default/map.png",path);
            assertEquals("Shifty Sands",displayNameOf(path));
        }
        assertEquals(1,cards);

        MapInfo info=MapInfo.findLocal("CommunityMaps/master/ctf/shifty_sands/default");
        assertNotNull(info);
        assertEquals("Shifty Sands",info.name);
    }

    @Test public void gallerySortsNumbersFirstThenAlphabetically() throws Exception{
        // Digit runs compare by value, so "2 Rooms" precedes "10 Rooms".
        assertTrue(MapGalleryScreen.compareNames("2 Rooms","10 Rooms")<0);
        assertTrue(MapGalleryScreen.compareNames("10 Rooms","9 Lives")>0);
        // Numbers sort before letters.
        assertTrue(MapGalleryScreen.compareNames("100 Rooms","Acapulco")<0);
        assertTrue(MapGalleryScreen.compareNames("Acapulco","100 Rooms")>0);
        // Case does not affect order; leading zeros do not either.
        assertEquals(0,MapGalleryScreen.compareNames("allure","Allure"));
        assertEquals(0,MapGalleryScreen.compareNames("007","7"));
        assertTrue(MapGalleryScreen.compareNames("Allure","Allure 2")<0);

        awaitNames();
        List<String> names=MapGalleryScreen.filterPaths("",null,0,"","",-1,false,false);
        for(int i=1;i<names.size();i++){
            String prev=names.get(i-1),next=names.get(i);
            assertTrue("out of order: "+prev+" then "+next,
                MapGalleryScreen.compareNames(displayNameOf(prev),displayNameOf(next))<=0);
        }
    }

    private static String displayNameOf(String path){
        String dir=path.substring(0,path.length()-8);
        String name=MapPreview.displayName(dir);
        return name.isEmpty()?dir.substring(dir.lastIndexOf('/')+1).replace('_',' '):name;
    }

    /** Waits for the bundled name/team index; failing loudly beats asserting against a half-loaded list. */
    private static void awaitNames() throws InterruptedException {
        for(int i=0;i<1200&&!MapPreview.namesReady;i++)Thread.sleep(25);
        assertTrue("bundled map names did not finish loading",MapPreview.namesReady);
    }

    @Test public void editionsIncludeMapsThatDeclareVariants() throws Exception{
        awaitNames();
        assertTrue(MapPreview.hasVariants("CommunityMaps/master/5cp/backstreets/map.png"));
        assertFalse(MapPreview.hasVariants("CommunityMaps/master/does/not/exist/map.png"));
        assertTrue(MapGalleryScreen.variantValues(null).contains("variants"));

        List<String> only=MapGalleryScreen.filterPaths("",null,0,"","variants",false,false);
        assertTrue(only.contains("CommunityMaps/master/5cp/backstreets/map.png"));
        assertFalse(only.isEmpty());
        for(String path:only)assertTrue(path,MapPreview.hasVariants(path));
    }

    @Test public void variantFilterSeparatesSeasonalReskinsFromBaseMaps(){
        String base="CommunityMaps/master/ctw/desert_country/map.png";
        String christmas="CommunityMaps/master/ctw/desert_country/christmas/map.png";
        String halloween="CommunityMaps/master/ctw/desert_country/halloween/map.png";
        List<String> catalog=Arrays.asList(
            "CommunityMaps/master/ctw/desert_country",
            "CommunityMaps/master/ctw/desert_country/christmas");

        assertEquals("christmas",MapGalleryScreen.variantOf(christmas));
        assertEquals("",MapGalleryScreen.variantOf(base));
        assertEquals("christmas",MapGalleryScreen.variantOf("PublicMaps/main/CTW/Something/Christmas/map.png"));

        List<String> all=MapGalleryScreen.filterPaths("",catalog,0,"","",false,false);
        assertTrue(all.contains(base));assertTrue(all.contains(christmas));

        List<String> onlyBase=MapGalleryScreen.filterPaths("",catalog,0,"","default",false,false);
        assertTrue(onlyBase.contains(base));
        assertFalse(onlyBase.contains(christmas));
        assertFalse(onlyBase.contains(halloween));

        List<String> onlyChristmas=MapGalleryScreen.filterPaths("",catalog,0,"","christmas",false,false);
        assertTrue(onlyChristmas.contains(christmas));
        assertFalse(onlyChristmas.contains(base));

        List<String> values=MapGalleryScreen.variantValues(catalog);
        assertEquals("",values.get(0));
        assertEquals("default",values.get(1));
        assertTrue(values.contains("christmas"));
    }
}

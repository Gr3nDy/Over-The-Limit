package otl.client;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class MapGalleryScreenTest {
    @Test public void gameListScrollClampsToAvailableGames(){
        assertEquals(0,MapGalleryScreen.gameScroll(5,4,10));
        assertEquals(0,MapGalleryScreen.gameScroll(-3,20,6));
        assertEquals(14,MapGalleryScreen.gameScroll(30,20,6));
        assertEquals(2,MapGalleryScreen.gameScroll(2,20,6));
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

            List<String> ctw=MapGalleryScreen.filterPaths("",catalog,0,"ctw",false,false);
            assertTrue(ctw.contains("CommunityMaps/master/ctw/allure/map.png"));
            assertTrue(ctw.contains("PublicMaps/main/ctw/public_only/map.png"));
            assertFalse(ctw.contains("CommunityMaps/master/arcade/remote_arcade/map.png"));

            UtilitySettings.mapFavorites.add("CommunityMaps/master/ctw/allure");
            List<String> favorites=MapGalleryScreen.filterPaths("",catalog,0,"",true,false);
            assertEquals(Collections.singletonList("CommunityMaps/master/ctw/allure/map.png"),favorites);

            List<String> bundled=MapGalleryScreen.filterPaths("",catalog,0,"",false,true);
            assertTrue(bundled.contains("CommunityMaps/master/ctw/allure/map.png"));
            assertFalse(bundled.contains("CommunityMaps/master/ctw/community_only/map.png"));
            assertFalse(bundled.contains("PublicMaps/main/ctw/public_only/map.png"));

            List<String> modes=MapGalleryScreen.modeValues(catalog);
            assertEquals("",modes.get(0));
            assertTrue(modes.contains("ctw"));assertTrue(modes.contains("arcade"));
        }finally{
            UtilitySettings.mapFavorites.clear();UtilitySettings.mapFavorites.addAll(oldFavorites);
        }
    }

    @Test public void variantFolderIsATagNotPartOfTheMapName(){
        assertEquals("christmas",MapInfo.folderVariant("arcade/standard/turf_warz/christmas"));
        assertEquals("",MapInfo.folderVariant("arcade/standard/turf_warz"));
        // A map whose own name is Christmas keeps it.
        assertEquals("",MapInfo.folderVariant("ctw/christmas"));

        assertEquals("Turf Warz",MapInfo.stripVariant("Turf Warz Christmas","christmas"));
        assertEquals("Infection: Amusement Park",MapInfo.stripVariant("Infection: Amusement Park Halloween Edition","halloween"));
        assertEquals("Christmas Village",MapInfo.stripVariant("Christmas Village","christmas"));
        assertEquals("Acear II",MapInfo.stripVariant("Acear II",""));
    }

    @Test public void variantFilterSeparatesSeasonalReskinsFromBaseMaps(){        String base="CommunityMaps/master/ctw/desert_country/map.png";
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

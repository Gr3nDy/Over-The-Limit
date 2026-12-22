package otl.client;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class PlayerStatsTest {
    private static final String PAGE="<html><head></head><body>"
        +"<script id=\"__NEXT_DATA__\" type=\"application/json\">{\"props\":{\"pageProps\":{"
        +"\"profile\":{"
        +"\"user\":{\"userUuid\":\"dc1d15f8-b460-4ae0-8093-f3e1361dca06\",\"username\":\"Gr3nDy\",\"createdAt\":\"2021-07-11T09:56:33.222Z\"},"
        +"\"battlepass\":{\"level\":10},"
        +"\"raindrops\":{\"season\":258106,\"lifetime\":3257974},"
        +"\"session\":{\"serverName\":\"server-2\",\"endTime\":null},"
        +"\"series\":[{\"seriesId\":73,\"name\":\"Season 40\",\"service\":\"CASUAL\",\"endedAt\":null,\"childrenSeries\":[]},"
        +"{\"seriesId\":70,\"name\":\"Season 39\",\"service\":\"RANKED\",\"endedAt\":null,\"childrenSeries\":[{\"seriesId\":701,\"name\":\"\",\"format\":\"DTM\"},{\"seriesId\":702,\"name\":\"\",\"format\":\"CTW\"}]}],"
        +"\"rankings\":[{\"seriesId\":701,\"rating\":2400,\"rank\":\"master\"}],"
        +"\"groups\":[{\"name\":\"donor\",\"displayName\":\"Supporter\",\"badgeColor\":\"#00AA00\",\"badgeTextColor\":\"#fff\",\"priority\":150},{\"name\":\"mod\",\"displayName\":\"Moderator\",\"badgeColor\":\"#f55\",\"badgeTextColor\":\"#fff\",\"priority\":3}]},"
        +"\"overallStats\":{\"kills\":123355,\"deaths\":107145,\"assists\":15309,\"killstreak\":93,"
        +"\"damageDealt\":128.7,\"damageDealtBow\":33.3,\"damageReceived\":99.3,\"damageReceivedBow\":34.5,"
        +"\"arrowsHit\":287327,\"arrowsShot\":1066755,\"wools\":2292,\"woolsTouched\":6482,\"monuments\":1372,"
        +"\"cores\":356,\"flags\":1576,\"flagsPicked\":3667,\"winstreak\":23,\"matches\":23970,\"wins\":14219,\"ties\":19}"
        +"}}}</script></body></html>";

    @Test public void parsesTheEmbeddedPageData(){
        PlayerStats.Stats stats=PlayerStats.parse(PAGE);
        assertNotNull(stats);
        assertEquals("Gr3nDy",stats.name);
        assertEquals("dc1d15f8-b460-4ae0-8093-f3e1361dca06",String.valueOf(stats.uuid));
        assertEquals("2021-07-11",stats.created);
        assertEquals(10,stats.level);
        assertEquals(258106L,stats.raindropsSeason);
        assertEquals(3257974L,stats.raindropsLifetime);
        assertTrue(stats.online);
        assertEquals("server-2",stats.server);
        assertNull(stats.lastSeen);
        assertEquals(23970L,stats.matches);
        assertEquals(9732L,stats.losses());
        assertEquals(123355L,stats.kills);
        assertEquals(1372L,stats.monuments);
        assertEquals(1066755L,stats.arrowsShot);
        assertEquals(128.7,stats.damageDealt,1E-9);
        assertEquals(java.util.Arrays.asList("CASUAL","RANKED"),stats.services);
        assertEquals(2,stats.seriesList.size());
        PlayerStats.SeriesOption ranked=stats.seriesList.get(1);
        assertEquals(70,ranked.id);
        assertEquals(java.util.Arrays.asList("DTM","CTW"),ranked.formats);
        assertEquals(Integer.valueOf(701),ranked.formatIds.get("DTM"));
        assertEquals(1,stats.rankings.size());
        assertEquals("master",stats.rankings.get(0).rank);
        assertEquals(Integer.valueOf(2400),stats.rankings.get(0).rating);
        assertEquals(2,stats.badges.size());
        assertEquals("Moderator",stats.badges.get(0).label);
        assertEquals(0xFFFF5555,stats.badges.get(0).background);
        assertEquals("Supporter",stats.badges.get(1).label);
        assertEquals(0xFF00AA00,stats.badges.get(1).background);
        assertEquals(0xFFFFFFFF,stats.badges.get(1).text);
    }

    @Test public void filteredStatsUrlsOmitAnyPicks(){
        assertEquals("https://api.oc.tc/api/v2/users/Gr3nDy/stats?status=ENDED",
            PlayerStats.statsUrl("Gr3nDy",null,0,null));
        assertEquals("https://api.oc.tc/api/v2/users/Gr3nDy/stats?status=ENDED&service=RANKED&seriesId=70&format=DTM",
            PlayerStats.statsUrl("Gr3nDy","RANKED",70,"DTM"));
    }

    @Test public void offlinePlayersCarryTheirLastSeenDate(){
        PlayerStats.Stats stats=PlayerStats.parse(PAGE.replace("\"endTime\":null","\"endTime\":\"2026-12-01T10:20:30.000Z\""));
        assertNotNull(stats);
        assertFalse(stats.online);
        assertNull(stats.server);
        assertEquals("2026-12"+"-01",stats.lastSeen);
    }

    @Test public void pagesWithoutEmbeddedDataParseToNothing(){
        assertNull(PlayerStats.parse("<html>not found</html>"));
        assertNull(PlayerStats.parse(""));
        assertNull(PlayerStats.parse(null));
    }

    @Test public void filteredFetchWritesOnlyIntoAFreshCopy(){
        PlayerStats.Stats base=PlayerStats.parse(PAGE);
        PlayerStats.Stats fresh=PlayerStats.filteredCopy(base);
        com.google.gson.JsonObject overall=new com.google.gson.JsonObject();
        overall.addProperty("kills",7);
        overall.addProperty("matches",2);
        PlayerStats.fill(fresh,overall);
        assertEquals(7,fresh.kills);
        assertEquals(2,fresh.matches);
        assertEquals(0,fresh.wins);
        assertEquals("Gr3nDy",fresh.name);
        assertEquals("dc1d15f8-b460-4ae0-8093-f3e1361dca06",String.valueOf(fresh.uuid));
        assertEquals(base.services,fresh.services);
        assertEquals(base.seriesList,fresh.seriesList);
        assertEquals(123355,base.kills);
        assertEquals(23970,base.matches);
    }

    @Test public void friendsAreParsedAndKeptInFilteredCopies(){
        String page=PAGE.replace("\"groups\":[",
            "\"friendships\":[{\"userUuid\":\"811c1b4c-e123-421d-b918-d8fed782c639\",\"username\":\"gabuski\"},"
            +"{\"userUuid\":\"not-a-uuid\",\"username\":\"ItsAdo\"},{\"username\":\"\"},{\"userUuid\":\"60cf4bfd-6519-4e8c-a764-76f896f956fd\"}],"
            +"\"groups\":[");
        PlayerStats.Stats stats=PlayerStats.parse(page);
        assertNotNull(stats);
        assertEquals(2,stats.friends.size());
        assertEquals("gabuski",stats.friends.get(0).name);
        assertEquals("811c1b4c-e123-421d-b918-d8fed782c639",String.valueOf(stats.friends.get(0).uuid));
        assertEquals("ItsAdo",stats.friends.get(1).name);
        assertNull(stats.friends.get(1).uuid);
        PlayerStats.Stats fresh=PlayerStats.filteredCopy(stats);
        assertEquals(stats.friends,fresh.friends);
        assertTrue(PlayerStats.parse(PAGE).friends.isEmpty());
    }

    @Rule public TemporaryFolder temp=new TemporaryFolder();

    private static java.awt.image.BufferedImage skin(int rgb){
        java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(64,64,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<64;y++)for(int x=0;x<64;x++)image.setRGB(x,y,0xFF000000|rgb);
        return image;
    }

    @Test public void skinHistoryKeepsNewestFirstWithoutDuplicates()throws Exception{
        java.nio.file.Path dir=temp.newFolder("skins").toPath();
        PlayerStats.Skin a=new PlayerStats.Skin(skin(0xAA0000),false);
        PlayerStats.Skin b=new PlayerStats.Skin(skin(0x00AA00),false);
        PlayerStats.Skin c=new PlayerStats.Skin(skin(0x0000AA),false);
        java.util.List<PlayerStats.Skin> history=PlayerStats.rememberSkin(dir,a);
        assertEquals(1,history.size());
        history=PlayerStats.rememberSkin(dir,b);
        history=PlayerStats.rememberSkin(dir,c);
        assertEquals(3,history.size());
        assertEquals(0x0000AA,history.get(0).image.getRGB(0,0)&0xFFFFFF);
        assertEquals(0x00AA00,history.get(1).image.getRGB(0,0)&0xFFFFFF);
        assertEquals(0xAA0000,history.get(2).image.getRGB(0,0)&0xFFFFFF);
        history=PlayerStats.rememberSkin(dir,a);
        assertEquals(3,history.size());
        assertEquals(0xAA0000,history.get(0).image.getRGB(0,0)&0xFFFFFF);
        assertEquals(0x0000AA,history.get(1).image.getRGB(0,0)&0xFFFFFF);
        assertEquals(0x00AA00,history.get(2).image.getRGB(0,0)&0xFFFFFF);
        // Reloading from disk (current==null) keeps the same order.
        history=PlayerStats.rememberSkin(dir,null);
        assertEquals(3,history.size());
        assertEquals(0xAA0000,history.get(0).image.getRGB(0,0)&0xFFFFFF);
        assertEquals(0x0000AA,history.get(1).image.getRGB(0,0)&0xFFFFFF);
        assertEquals(0x00AA00,history.get(2).image.getRGB(0,0)&0xFFFFFF);
    }

    @Test public void skinHistoryCapsAt24AndDeletesOldFiles()throws Exception{
        java.nio.file.Path dir=temp.newFolder("many").toPath();
        java.util.List<PlayerStats.Skin> history=null;
        for(int i=0;i<30;i++)history=PlayerStats.rememberSkin(dir,new PlayerStats.Skin(skin(i+1),false));
        assertEquals(PlayerStats.SKIN_HISTORY_MAX,history.size());
        assertEquals(30,history.get(0).image.getRGB(0,0)&0xFFFFFF);
        assertEquals(30-23,history.get(history.size()-1).image.getRGB(0,0)&0xFFFFFF);
        java.io.File[] files=dir.toFile().listFiles((d,n)->n.endsWith(".png"));
        assertNotNull(files);
        assertEquals(PlayerStats.SKIN_HISTORY_MAX,files.length);
    }

    @Test public void archivedSkinHistoryParsesTextureUrlsInOrder(){
        String json="{\"kind\":\"profile\",\"data\":{\"skinHistory\":["
            +"{\"skinTextureUrl\":\"https://textures.minecraft.net/texture/a\",\"modelType\":\"slim\",\"observedAt\":\"2026-12-22T14:55:13.209Z\"},"
            +"{\"skinTextureUrl\":\"https://textures.minecraft.net/texture/b\"},"
            +"{\"skinTextureUrl\":\"\"},{\"modelType\":\"classic\"}]}}";
        java.util.List<String[]> entries=PlayerStats.parseSkinHistory(json);
        assertEquals(2,entries.size());
        assertEquals("https://textures.minecraft.net/texture/a",entries.get(0)[0]);
        assertEquals("slim",entries.get(0)[1]);
        assertEquals("https://textures.minecraft.net/texture/b",entries.get(1)[0]);
        assertEquals("",entries.get(1)[1]);
        assertTrue(PlayerStats.parseSkinHistory("{}").isEmpty());
        assertTrue(PlayerStats.parseSkinHistory(null).isEmpty());
    }

    @Test public void mergedSkinHistoryPutsCurrentFirstWithoutDuplicates(){
        PlayerStats.Skin current=new PlayerStats.Skin(skin(0x111111),false);
        PlayerStats.Skin older=new PlayerStats.Skin(skin(0x222222),false);
        PlayerStats.Skin olderAgain=new PlayerStats.Skin(skin(0x222222),false);
        PlayerStats.Skin localOnly=new PlayerStats.Skin(skin(0x333333),false);
        java.util.List<PlayerStats.Skin> merged=PlayerStats.mergeSkinHistory(current,
            java.util.Arrays.asList(older,olderAgain,current),java.util.Arrays.asList(localOnly,current));
        assertEquals(3,merged.size());
        assertEquals(0x111111,merged.get(0).image.getRGB(0,0)&0xFFFFFF);
        assertEquals(0x222222,merged.get(1).image.getRGB(0,0)&0xFFFFFF);
        assertEquals(0x333333,merged.get(2).image.getRGB(0,0)&0xFFFFFF);
    }

    @Test public void namesAreMinecraftNamesOnly(){
        assertTrue(PlayerStats.validName("Gr3nDy"));
        assertTrue(PlayerStats.validName("a_b_1"));
        assertFalse(PlayerStats.validName(""));
        assertFalse(PlayerStats.validName("has spaces"));
        assertFalse(PlayerStats.validName("waytoolongusername1"));
        assertFalse(PlayerStats.validName("../etc"));
        assertFalse(PlayerStats.validName(null));
    }
}

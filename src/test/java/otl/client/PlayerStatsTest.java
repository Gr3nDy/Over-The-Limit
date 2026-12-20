package otl.client;

import org.junit.Test;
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

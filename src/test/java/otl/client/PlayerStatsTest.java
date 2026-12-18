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
        +"\"session\":{\"serverName\":\"server-2\",\"endTime\":null}},"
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
        assertEquals(23970L,stats.matches);
        assertEquals(9732L,stats.losses());
        assertEquals(123355L,stats.kills);
        assertEquals(1372L,stats.monuments);
        assertEquals(1066755L,stats.arrowsShot);
        assertEquals(128.7,stats.damageDealt,1E-9);
    }

    @Test public void pagesWithoutEmbeddedDataParseToNothing(){
        assertNull(PlayerStats.parse("<html>not found</html>"));
        assertNull(PlayerStats.parse(""));
        assertNull(PlayerStats.parse(null));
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

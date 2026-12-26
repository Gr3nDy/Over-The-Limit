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

    @Test public void activeRankedSeriesIncludeTheParentFormatFirst(){
        String page=PAGE.replace(
            "\"seriesId\":70,\"name\":\"Season 39\",\"service\":\"RANKED\",\"endedAt\":null,\"childrenSeries\":[",
            "\"seriesId\":70,\"name\":\"Season 39\",\"service\":\"RANKED\",\"endedAt\":null,\"format\":\"Touchdown\",\"childrenSeries\":[");
        PlayerStats.Stats stats=PlayerStats.parse(page);
        assertNotNull(stats);
        PlayerStats.SeriesOption ranked=stats.seriesList.get(1);
        assertTrue(ranked.active);
        assertEquals(java.util.Arrays.asList("Touchdown","DTM","CTW"),ranked.formats);
        assertEquals(Integer.valueOf(70),ranked.formatIds.get("Touchdown"));
        assertEquals(Integer.valueOf(701),ranked.formatIds.get("DTM"));
        PlayerStats.Stats closed=PlayerStats.parse(PAGE.replace(
            "\"seriesId\":73,\"name\":\"Season 40\",\"service\":\"CASUAL\",\"endedAt\":null",
            "\"seriesId\":73,\"name\":\"Season 40\",\"service\":\"CASUAL\",\"endedAt\":\"2026-10-31T23:59:59.000Z\""));
        assertNotNull(closed);
        assertFalse(closed.seriesList.get(0).active);
    }

    @Test public void trophiesAreParsedWithChildCounts(){
        String page=PAGE.replace("\"groups\":[",
            "\"trophies\":[{\"trophyId\":28,\"title\":\"Bingo Prodigy\",\"description\":\"Complete a full house on a Bingo event\","
            +"\"iconName\":\"calendar_view_month\",\"color\":\"plum\","
            +"\"childrenTrophies\":[{\"title\":\"Bingo Prodigy #4\"},{\"title\":\"Bingo Prodigy #3\"}]},"
            +"{\"title\":\"Solo\",\"iconName\":\"emoji_events\",\"color\":\"#0a0\"},"
            +"{\"title\":\"Plain\",\"color\":\"not-a-color\"},{\"title\":\"\"}],\"groups\":[");
        PlayerStats.Stats stats=PlayerStats.parse(page);
        assertNotNull(stats);
        assertEquals(3,stats.trophies.size());
        assertEquals("Bingo Prodigy",stats.trophies.get(0).title);
        assertEquals("Complete a full house on a Bingo event",stats.trophies.get(0).description);
        assertEquals("calendar_view_month",stats.trophies.get(0).iconName);
        assertEquals(0xFFDDA0DD,stats.trophies.get(0).color);
        assertEquals(3,stats.trophies.get(0).count);
        assertEquals("Solo",stats.trophies.get(1).title);
        assertEquals(1,stats.trophies.get(1).count);
        assertEquals(0xFF00AA00,stats.trophies.get(1).color);
        assertEquals(0xFFF2C94C,stats.trophies.get(2).color);
        assertEquals("",stats.trophies.get(2).iconName);
        PlayerStats.Stats fresh=PlayerStats.filteredCopy(stats);
        assertEquals(stats.trophies,fresh.trophies);
    }

    @Test public void recentMatchesParseResultMapSeriesAndDate(){
        String json="["
            +"{\"result\":\"WIN\",\"match\":{\"matchId\":\"932b44\",\"map\":{\"name\":\"Ouroboros\",\"image\":\"ouroboros_tl.png\"},"
            +"\"series\":{\"name\":\"Season 41\",\"format\":\"Touchdown\"},\"startedAt\":\"2026-12-22T17:39:35.000Z\"}},"
            +"{\"result\":\"loss\",\"match\":{\"map\":{\"name\":\"Infinity Race\",\"image\":\"../evil.png\"},"
            +"\"series\":{\"name\":\"Season 41\",\"format\":null},\"createdAt\":\"2026-12-22T17:43:15.000Z\"}},"
            +"{\"match\":{\"series\":{\"format\":\"Bridges\"}}},"
            +"{\"bad\":true}]";
        java.util.List<PlayerStats.MatchEntry> matches=PlayerStats.parseMatches(json);
        assertEquals(3,matches.size());
        assertEquals("WIN",matches.get(0).result);
        assertEquals("Ouroboros",matches.get(0).map);
        assertEquals("Season 41 - Touchdown",matches.get(0).series);
        assertEquals("2026-12-22",matches.get(0).date);
        assertEquals("932b44",matches.get(0).matchId);
        assertEquals("https://assets.oc.tc/map-images/ouroboros_tl-thumb.png",matches.get(0).thumbnailUrl());
        assertEquals("https://assets.oc.tc/map-images/ouroboros_tl.png",matches.get(0).imageUrl());
        assertEquals("LOSS",matches.get(1).result);
        assertEquals("Season 41",matches.get(1).series);
        assertNull(matches.get(1).thumbnailUrl());
        assertNull(matches.get(2).thumbnailUrl());
        assertTrue(PlayerStats.parseMatches("{}").isEmpty());
        assertTrue(PlayerStats.parseMatches(null).isEmpty());
        assertEquals("https://oc.tc/img/ranks/unranked.png",PlayerStats.rankImageUrl(null));
        assertEquals("https://oc.tc/img/ranks/gold_1.png",PlayerStats.rankImageUrl("gold_1"));
        assertNull(PlayerStats.rankImageUrl("../x"));
    }

    @Test public void recentMatchesCarryScoreLabelsAndRelativeTime(){
        String json="["
            +"{\"result\":\"WIN\",\"match\":{\"matchId\":\"a1\",\"map\":{\"name\":\"Ouroboros\"},\"createdAt\":\"2026-12-26T00:00:00.000Z\","
            +"\"teams\":[{\"teamId\":1,\"name\":\"Red\",\"score\":null},{\"teamId\":2,\"name\":\"Blue\",\"score\":null}],\"winnerTeam\":{\"teamId\":1}}},"
            +"{\"result\":\"LOSS\",\"match\":{\"matchId\":\"a2\",\"createdAt\":\"2026-12-26T00:00:00.000Z\","
            +"\"teams\":[{\"teamId\":1,\"name\":\"Red\",\"score\":null},{\"teamId\":2,\"name\":\"Blue\",\"score\":null}],\"winnerTeam\":{\"teamId\":2}}},"
            +"{\"result\":\"WIN\",\"match\":{\"matchId\":\"a3\",\"createdAt\":\"2026-12-26T00:00:00.000Z\","
            +"\"teams\":[{\"teamId\":1,\"name\":\"Red\",\"score\":503},{\"teamId\":2,\"name\":\"Blue\",\"score\":3000}],\"winnerTeam\":{\"teamId\":2}}},"
            +"{\"result\":\"WIN\",\"match\":{\"matchId\":\"a4\",\"createdAt\":\"2026-12-26T00:00:00.000Z\",\"teams\":[],\"winnerUser\":{\"username\":\"Kazoha\"}}}"
            +"]";
        java.util.List<PlayerStats.MatchEntry> matches=PlayerStats.parseMatches(json);
        assertEquals(4,matches.size());
        assertEquals("1 - 0",matches.get(0).scoreText());
        assertEquals("Victory",matches.get(0).resultLabel());
        assertEquals("0 - 1",matches.get(1).scoreText());
        assertEquals("Defeat",matches.get(1).resultLabel());
        assertEquals("3000 - 503",matches.get(2).scoreText());
        assertEquals("FFA",matches.get(3).scoreText());
        PlayerStats.MatchEntry fallback=new PlayerStats.MatchEntry("TIE","Map","Season","2026-12-26","x",null,"","0 - 0");
        assertEquals("2026-12-26",fallback.relativeTime());
        assertEquals("Tie",fallback.resultLabel());
        assertEquals("0 - 0",fallback.scoreText());
        long now=java.time.Instant.parse("2026-12-26T00:10:00.000Z").toEpochMilli();
        assertEquals("10 mins ago",PlayerStats.relativeTime("2026-12-26T00:00:00.000Z",now));
        assertEquals("10 hours ago",PlayerStats.relativeTime("2026-12-25T14:00:00.000Z",now));
        assertEquals("just now",PlayerStats.relativeTime("2026-12-26T00:09:50.000Z",now));
        assertEquals("3 days ago",PlayerStats.relativeTime("2026-12-23T00:00:00.000Z",now));
        assertEquals("https://oc.tc/matches/102850",PlayerStatsMatchScreen.matchUrl("102850"));
        assertNull(PlayerStatsMatchScreen.matchUrl("bad/id"));
        assertNull(PlayerStatsMatchScreen.matchUrl(null));
    }

    @Test public void matchDetailParsesNestedTeamParticipations(){
        String json="{\"matchId\":\"6ddb71\",\"map\":{\"name\":\"Ouroboros\",\"image\":\"ouroboros_tl.png\"},"
            +"\"series\":{\"name\":\"Season 6\",\"service\":\"RANKED\",\"format\":\"CTW\"},"
            +"\"startedAt\":\"2026-12-26T02:20:45.000Z\",\"endedAt\":\"2026-12-26T02:22:59.000Z\","
            +"\"teams\":[{\"teamId\":1,\"name\":\"Blue\",\"score\":null,\"color\":\"#5555FF\",\"participations\":["
            +"{\"teamId\":1,\"duration\":1000,\"user\":{\"username\":\"A\"},\"stats\":{\"kills\":3,\"deaths\":1,\"damageDealt\":10.5}},"
            +"{\"teamId\":1,\"duration\":2000,\"user\":{\"username\":\"B\"},\"stats\":{\"kills\":1,\"deaths\":4,\"wools\":2}}]},"
            +"{\"teamId\":2,\"name\":\"Red\",\"score\":null,\"color\":\"#FF5555\",\"participations\":["
            +"{\"teamId\":2,\"duration\":1500,\"user\":{\"username\":\"C\",\"userUuid\":\"811c1b4c-e123-421d-b918-d8fed782c639\"},\"stats\":{\"kills\":7,\"deaths\":2,\"damageReceived\":21.25}}]}],"
            +"\"winnerTeam\":{\"teamId\":1}}";
        PlayerStats.MatchDetail detail=PlayerStats.parseMatchDetail(json);
        assertNotNull(detail);
        assertEquals("Ouroboros",detail.map);
        assertEquals(2,detail.teams.size());
        assertEquals(3,detail.players.size());
        assertEquals("C",detail.players.get(0).username);
        assertEquals(7,detail.players.get(0).kills);
        assertEquals(Integer.valueOf(2),detail.players.get(0).teamId);
        assertEquals("811c1b4c-e123-421d-b918-d8fed782c639",String.valueOf(detail.players.get(0).uuid));
        assertNull(detail.players.get(2).uuid);
        assertEquals(21.25,detail.players.get(0).damageReceived,0.001);
        assertEquals("A",detail.players.get(1).username);
        assertEquals(3,detail.players.get(1).kills);
        assertEquals("B",detail.players.get(2).username);
        assertEquals(2,detail.players.get(2).wools);
        assertEquals("Blue",detail.winnerLabel());
        assertEquals("1 - 0",detail.scoreText("WIN"));
        assertEquals("2m 14s",detail.durationText());
        assertEquals("2026-12-26 02:20 UTC",detail.whenText());
        assertEquals(0xFFFF5555,detail.teams.get(1).color);
    }

    @Test public void freeForAllMatchDetailUsesTopLevelParticipations(){
        String json="{\"matchId\":\"102850\",\"map\":{\"name\":\"Mega Cacti Terror\",\"image\":\"mega_cacti_terror_tl.png\"},"
            +"\"teams\":[],\"winnerUser\":{\"username\":\"Kazoha\"},\"startedAt\":\"2026-12-24T22:20:51.000Z\","
            +"\"participations\":[{\"user\":{\"username\":\"Mrelex_05\"},\"stats\":{\"kills\":3,\"deaths\":1}}]}";
        PlayerStats.MatchDetail detail=PlayerStats.parseMatchDetail(json);
        assertNotNull(detail);
        assertEquals(1,detail.players.size());
        assertEquals("Mrelex_05",detail.players.get(0).username);
        assertEquals("FFA",detail.scoreText("WIN"));
        assertEquals("FFA - Kazoha",detail.winnerLabel());
        assertNull(PlayerStats.parseMatchDetail("{\"nope\":true}"));
        assertNull(PlayerStats.parseMatchDetail(null));
    }

    @Test public void matchTableSortsByColumnAndDirection(){
        String json="{\"matchId\":\"m1\",\"map\":{\"name\":\"M\"},\"teams\":[],\"participations\":["
            +"{\"user\":{\"username\":\"Bravo\"},\"stats\":{\"kills\":2,\"deaths\":5,\"killstreak\":1,\"damageDealt\":30}},"
            +"{\"user\":{\"username\":\"Alpha\"},\"stats\":{\"kills\":5,\"deaths\":5,\"killstreak\":3,\"damageDealt\":10}},"
            +"{\"user\":{\"username\":\"Charlie\"},\"stats\":{\"kills\":2,\"deaths\":1,\"killstreak\":2,\"damageDealt\":20}}]}";
        PlayerStats.MatchDetail detail=PlayerStats.parseMatchDetail(json);
        assertNotNull(detail);
        assertEquals("Alpha",PlayerStatsMatchScreen.sortedPlayers(detail,1,true).get(0).username);
        assertEquals("Bravo",PlayerStatsMatchScreen.sortedPlayers(detail,1,false).get(0).username);
        assertEquals("Bravo",PlayerStatsMatchScreen.sortedPlayers(detail,2,true).get(0).username);
        assertEquals("Charlie",PlayerStatsMatchScreen.sortedPlayers(detail,2,false).get(0).username);
        assertEquals("Alpha",PlayerStatsMatchScreen.sortedPlayers(detail,3,true).get(0).username);
        assertEquals("Bravo",PlayerStatsMatchScreen.sortedPlayers(detail,4,true).get(0).username);
        assertEquals("Alpha",PlayerStatsMatchScreen.sortedPlayers(detail,4,false).get(0).username);
        assertEquals("Alpha",PlayerStatsMatchScreen.sortedPlayers(detail,0,false).get(0).username);
        assertEquals("5",PlayerStatsMatchScreen.trimDecimal(5.0,1));
        assertEquals("12.25",PlayerStatsMatchScreen.trimDecimal(12.25,2));
        assertEquals("2.4",PlayerStatsMatchScreen.trimDecimal(2.44,1));
        assertEquals("0",PlayerStatsMatchScreen.trimDecimal(0.0,2));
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
        java.io.File[] models=dir.toFile().listFiles((d,n)->n.endsWith(".png.model"));
        assertNotNull(models);
        assertEquals(PlayerStats.SKIN_HISTORY_MAX,models.length);
    }

    @Test public void slimBodyTypeIsDetectedAndKeptForOpaqueLocalSkins()throws Exception{
        java.awt.image.BufferedImage classic=skin(0x111111);
        assertFalse(PlayerStats.isSlim(classic));
        java.awt.image.BufferedImage slimTemplate=skin(0x222222);
        // Standard slim arm layout: columns 54-55 and the top-row corners are unused.
        for(int y=16;y<32;y++)for(int x=40;x<56;x++){
            boolean unused=y<20?(x<44||x>49):(x>53);
            slimTemplate.setRGB(x,y,unused?0:0xFF222222);
        }
        assertTrue(PlayerStats.isSlim(slimTemplate));
        // Opaque skins can also be slim; the saved sidecar remembers the model type.
        java.nio.file.Path dir=temp.newFolder("slim").toPath();
        java.util.List<PlayerStats.Skin> history=PlayerStats.rememberSkin(dir,new PlayerStats.Skin(classic,true));
        assertEquals(1,history.size());
        assertTrue(PlayerStats.rememberSkin(dir,null).get(0).slim);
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

    @Test public void craftySkinHistoryDecodesPngsAndKeepsSlimFlag()throws Exception{
        java.io.ByteArrayOutputStream a=new java.io.ByteArrayOutputStream(),b=new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(skin(0xAA0000),"png",a);
        javax.imageio.ImageIO.write(skin(0x00AA00),"png",b);
        String json="{\"success\":true,\"data\":{\"skins_count\":30,\"skins\":["
            +"{\"texture\":\""+java.util.Base64.getEncoder().encodeToString(a.toByteArray())+"\",\"slim\":true,\"changed_at\":\"2026-12-22T15:55:04.502+01:00\"},"
            +"{\"texture\":\"not-a-png\",\"slim\":true},"
            +"{\"texture\":\"\",\"slim\":false},"
            +"{\"texture\":\""+java.util.Base64.getEncoder().encodeToString(b.toByteArray())+"\",\"slim\":false,\"changed_at\":\"2025-02-13T06:28:29.401+01:00\"}]}}";
        java.util.List<PlayerStats.Skin> skins=PlayerStats.parseCraftySkins(json);
        assertEquals(2,skins.size());
        assertEquals(0xAA0000,skins.get(0).image.getRGB(0,0)&0xFFFFFF);
        assertTrue(skins.get(0).slim);
        assertEquals(0x00AA00,skins.get(1).image.getRGB(0,0)&0xFFFFFF);
        assertFalse(skins.get(1).slim);
        assertTrue(PlayerStats.parseCraftySkins("{}").isEmpty());
        assertTrue(PlayerStats.parseCraftySkins(null).isEmpty());
    }

    @Test public void craftyNameHistoryKeepsOrderAndSkipsHiddenOrEmpty(){
        String json="{\"success\":true,\"data\":{\"usernames\":["
            +"{\"username\":\"Sk1er\",\"changed_at\":\"2023-08-25T02:23:42.514+02:00\",\"hidden\":false},"
            +"{\"username\":\"skierboy711\",\"changed_at\":\"2020-03-24T01:00:00.000+01:00\"},"
            +"{\"username\":\"HiddenName\",\"changed_at\":\"2018-01-01T00:00:00.000+01:00\",\"hidden\":true},"
            +"{\"username\":\"\"},"
            +"{\"username\":\"SimplySkier\",\"changed_at\":null},"
            +"{}]}}";
        java.util.List<PlayerStats.NameEntry> names=PlayerStats.parseNameHistory(json);
        assertEquals(3,names.size());
        assertEquals("Sk1er",names.get(0).name);
        assertEquals("2023-08-25T02:23:42.514+02:00",names.get(0).changedAt);
        assertEquals("skierboy711",names.get(1).name);
        assertEquals("SimplySkier",names.get(2).name);
        assertNull(names.get(2).changedAt);
        assertTrue(PlayerStats.parseNameHistory("{}").isEmpty());
        assertTrue(PlayerStats.parseNameHistory(null).isEmpty());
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

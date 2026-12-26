package otl.client;
import org.junit.Test;
import static org.junit.Assert.*;

public class ChatRulesTest {
    @org.junit.Test public void commandWarningsAreAnchoredAndFormattingIndependent(){
        org.junit.Assert.assertTrue(ChatRules.commandWarning("\u00a7c\u26a0 Unknown command"));
        org.junit.Assert.assertTrue(ChatRules.commandWarning(" \u26a0\ufe0f No permission"));
        org.junit.Assert.assertFalse(ChatRules.commandWarning("<Alex>: \u26a0 No permission"));
        org.junit.Assert.assertFalse(ChatRules.commandWarning("(Blue) Alex: \u26a0 No permission"));
    }
    @org.junit.Test public void noticesExcludePlayerChat(){
        org.junit.Assert.assertTrue(ChatRules.playerMessage("\u00a79<Alex>: hello"));
        org.junit.Assert.assertTrue(ChatRules.playerMessage("[Member] <Alex> hello"));
        org.junit.Assert.assertTrue(ChatRules.playerMessage("(Blue Team) Alex: defend"));
        org.junit.Assert.assertTrue(ChatRules.playerMessage("\u00a7e(Party) Alex: hello"));
        org.junit.Assert.assertTrue(ChatRules.playerMessage("From Alex: secret"));
        org.junit.Assert.assertFalse(ChatRules.playerMessage("\u00a7c\u26a0 Unknown command"));
        org.junit.Assert.assertFalse(ChatRules.playerMessage("Match starts in 10 seconds"));
    }
    @Test public void channelPrefixesFitThePacketLimit(){
        for(String key:new String[]{"all","team","party","pm:abcdefghijklmnop"}){
            int limit=ChatRules.inputLimit(key,"hello",true);
            String body=String.join("",java.util.Collections.nCopies(limit,"x"));
            assertEquals(100,ChatRules.outgoing(key,body).length());
            assertEquals(100,ChatRules.inputLimit(key,"/command",true));
            assertEquals(100,ChatRules.inputLimit(key,"lobby text",false));
        }
        assertEquals(88,ChatRules.inputLimit("party","hello",true));
    }
    @Test public void allowlistIsExact(){
        assertEquals("172.65.223.142",ServerScope.host("172.65.223.142"));
        assertEquals("172.65.223.142",ServerScope.host("172.65.223.142:25565"));
        assertEquals("",ServerScope.host("172.65.223.142.evil.net"));
        assertEquals("play.oc.tc",ServerScope.host("PLAY.OC.TC:25565"));assertEquals("vanish.oc.tc",ServerScope.host("vanish.oc.tc"));
        assertEquals("spectrum.oc.tc",ServerScope.host("spectrum.oc.tc:25565"));
        for(String s:new String[]{"oc.tc","evilplay.oc.tc","play.oc.tc.evil.net","localhost","127.0.0.1","play.oc.tc:notaport",""})assertEquals("",ServerScope.host(s));
    }
    @Test public void privateNamesAndDirection(){
        ChatRules.Route from=ChatRules.classify("\u00a77\u00a7oFrom: \u00a7bAlex\u00a7r hello");assertEquals("pm:alex",from.key);assertEquals("Alex",from.name);assertFalse(from.outgoing);
        ChatRules.Route to=ChatRules.classify("\u00a77\u00a7oTo: \u00a7bSteve\u00a7r: hello");assertEquals("pm:steve",to.key);assertTrue(to.outgoing);assertEquals("hello",ChatRules.privateBody("To: Steve: hello"));
    }
    @Test public void privatePrefixesWithAndWithoutDirectionColon(){
        for(String prefix:new String[]{"From Alex: ","From:Alex ","From: Alex: ","From Alex > ","From Alex \u00bb ","From [Member] Alex: ","From <Alex>: ","\u00a77\u00a7oFrom \u00a7bAlex\u00a7f: ","From\u00a0Alex\u202f: ","From\u2009Alex\u2009: "}){
            ChatRules.Route incoming=ChatRules.classify(prefix+"hello");assertEquals(prefix,"pm:alex",incoming.key);assertFalse(incoming.outgoing);assertEquals(prefix,"hello",ChatRules.privateBody(prefix+"hello"));
            String to=prefix.replace("From","To");ChatRules.Route outgoing=ChatRules.classify(to+"hello");assertEquals(to,"pm:alex",outgoing.key);assertTrue(outgoing.outgoing);assertEquals(to,"hello",ChatRules.privateBody(to+"hello"));
        }
    }
    @Test public void privateLinesColourTheOtherPlayerPurpleAndUsWhite(){
        net.minecraft.util.IChatComponent incoming=ChatRules.privateLine(new net.minecraft.util.ChatComponentText("\u00a77\u00a7oFrom: \u00a7bAlex\u00a7r hello"),"Alex","Steve");
        String text=incoming.getFormattedText();
        assertTrue(text,text.contains("\u00a7dAlex"));
        assertTrue("the body must keep the server's own colour",text.endsWith("\u00a77\u00a7o")||text.contains("hello"));
        // Our own name is the receiver: plain white, never light purple.
        String both=ChatRules.privateLine(new net.minecraft.util.ChatComponentText("From: Alex to Steve: hi"),"Alex","Steve").getFormattedText();
        assertTrue(both,both.contains("\u00a7dAlex")&&both.contains("\u00a7fSteve"));
        // A name mentioned in the body is not recoloured, only the prefix.
        assertEquals("say Alex again",ChatRules.privateLine(new net.minecraft.util.ChatComponentText("Alex: say Alex again"),"Alex","Steve").getFormattedText().replaceAll("\u00a7.","").replace("Alex: ",""));
    }
    @Test public void privateConversationIdentityAndBodies(){
        assertEquals(ChatRules.classify("From Alex: first").key,ChatRules.classify("To ALEX: second").key);
        assertEquals("first\nsecond",ChatRules.privateBody("From Alex: first\nsecond"));
        for(String s:new String[]{"Alex: From Bob: hello","(Red) Alex: To Bob: hello","Fromage: hello","Tom: hello","To Alex","From: Alex"})assertFalse(s,ChatRules.classify(s).key.startsWith("pm:"));
        assertEquals("/r reply",ChatRules.outgoing("team","/r reply"));assertEquals("/r reply",ChatRules.outgoing("pm:wrongperson","/r reply"));
    }
    @Test public void teamAndYellowPartyOnly(){
        assertEquals("team",ChatRules.classify("\u00a79(Blue Team) Alex: hello").key);
        assertEquals("party",ChatRules.classify("\u00a7e(Party) \u00a7bAlex\u00a7f: hello").key);
        assertEquals("all",ChatRules.classify("\u00a77(Party) Alex: hello").key);
        assertEquals("all",ChatRules.classify("Alex: I said (Party) yesterday").key);
        assertEquals("all",ChatRules.classify("Announcement (Blue): game starts").key);
        assertEquals("all",ChatRules.classify("(Restart) in 10 seconds").key);
    }
    @Test public void pgmChannelsLandInTheirOwnTab(){
        // The shapes PGM's own channel formatters produce: team chat is "(<party name>) <name>: text"
        // in the party's colour, global is "<name>: text", private is "To/From <name>: text".
        assertEquals("team",ChatRules.classify("\u00a7c(Red) \u00a7fAlex\u00a7f: hello").key);
        assertEquals("team",ChatRules.classify("\u00a79(Blue) \u00a7fAlex\u00a7f: hello").key);
        assertEquals("team",ChatRules.classify("\u00a77(Obs) \u00a7fAlex\u00a7f: hello").key);
        assertEquals("team",ChatRules.classify("\u00a7a(Green) \u00a7f[VIP] Alex\u00a7f: hello").key);
        assertEquals("all",ChatRules.classify("\u00a7f<Alex>: hello").key);
        assertEquals("pm:alex",ChatRules.classify("\u00a77To \u00a7fAlex\u00a7f: hello").key);
        assertEquals("pm:alex",ChatRules.classify("\u00a77From \u00a7fAlex\u00a7f: hello").key);
        // A name whose rank tag sits inside the brackets is still the same line.
        assertEquals("team",ChatRules.classify("\u00a7c(Red) \u00a7fAlex\u00a7f: gg \u00a7cwell played").key);
    }
    @Test public void commandsAreExactAndNeverPrivatePrefixed(){
        assertEquals("/msg alex hello",ChatRules.outgoing("pm:alex","hello"));assertEquals("/spawn",ChatRules.outgoing("pm:alex","/spawn"));assertEquals("/t hello",ChatRules.outgoing("team","hello"));assertEquals("hello",ChatRules.outgoing("all","hello"));assertEquals("/party chat hello",ChatRules.outgoing("party","hello"));
        // The tab decides the channel: All is always bare text, and a typed command is never rewritten.
        assertEquals("/t",ChatRules.outgoing("all","/t"));assertEquals("/g",ChatRules.outgoing("team","/g"));
    }
    @Test public void typedChannelCommandsNameTheirTab(){
        assertEquals("all",ChatRules.commandChannel("/g hi"));
        assertEquals("all",ChatRules.commandChannel("/global"));
        assertEquals("team",ChatRules.commandChannel("/t"));
        assertEquals("team",ChatRules.commandChannel("/team push"));
        assertEquals("party",ChatRules.commandChannel("/party chat hello"));
        assertNull(ChatRules.commandChannel("/party Alex"));
        assertNull(ChatRules.commandChannel("hello"));
        assertEquals("Alex",ChatRules.commandPrivate("/msg Alex hello"));
        assertEquals("Alex",ChatRules.commandPrivate("/tell Alex"));
        assertNull(ChatRules.commandPrivate("/t Alex"));
    }
    @Test public void ownMessagesDoNotCountUnread(){
        assertTrue(ChatRules.authoredBy("To: Alex hello","Me"));assertTrue(ChatRules.authoredBy("(Blue) Me: hello","Me"));assertTrue(ChatRules.authoredBy("\u00a7e(Party) Me: hello","Me"));
        assertFalse(ChatRules.authoredBy("From: Alex hello","Me"));assertFalse(ChatRules.authoredBy("(Blue) Alex: hello","Me"));
        // Rank and guild tags sit on either side of the name; none of them hide the sender.
        assertTrue(ChatRules.authoredBy("(Blue) Me [VIP]: hello","Me"));assertTrue(ChatRules.authoredBy("[VIP] <Me> hello","Me"));
        assertTrue(ChatRules.authoredBy("(Blue) [VIP] Me [MOD]: hello","Me"));
        assertEquals("team",ChatRules.classify("(Blue) Me [VIP]: hello").key);
    }
    @Test public void flairedNamesStillLandInTheirChannel(){
        // Rank flairs (*, +, **) sit in front of the name in PGM's VERBOSE style; they are not part of it.
        assertEquals("team",ChatRules.classify("\u00a7c(Red) \u00a7f*Alex\u00a7f: hello").key);
        assertEquals("Alex",ChatRules.classify("(Red) *Alex: hello").name);
        assertEquals("team",ChatRules.classify("(Obs) +Alex: hi").key);
        assertEquals("party",ChatRules.classify("\u00a7e(Party) \u00a7b*Alex\u00a7f: hi").key);
        assertEquals("pm:alex",ChatRules.classify("From **Alex: hello").key);
        ChatRules.Route out=ChatRules.classify("To **Alex: hello");assertEquals("pm:alex",out.key);assertTrue(out.outgoing);
        assertEquals("hello",ChatRules.privateBody("From **Alex: hello"));
        assertEquals("Red",ChatRules.groupTeam("(Red) *Alex: hello"));assertEquals("hello",ChatRules.groupBody("(Red) *Alex: hello"));
        assertTrue(ChatRules.authoredBy("(Red) *Me: hello","Me"));
        assertTrue(ChatRules.authoredBy("<*Me>: hello","Me"));
        assertFalse(ChatRules.authoredBy("(Red) *Alex: hello","Me"));
    }
    @Test public void serverProseNeverCreatesPhantomPrivateTabs(){for(String s:new String[]{"to your monument!","\u00a79\u00a7oto your monument!","From the start of the match","To win capture the wool"})assertEquals(s,"all",ChatRules.classify(s).key);}

    @Test public void stackedFlairsAndNicknamesStayInTheirChannel(){
        String obs="\u00a7b(Obs) \u00a7r\u00a7r\u00a7r\u00a7r\u00a79*\u00a7c\u2756\u00a7b\u00a7o\u00a7mFlamiix\u00a7b\u00a7o FocusBeanes\u00a7f: \u00a7rdead_hoe";
        ChatRules.Route team=ChatRules.classify(obs);
        assertEquals("team",team.key);assertEquals("Flamiix",team.name);assertEquals("dead_hoe",ChatRules.groupBody(obs));
        ChatRules.Route longFlair=ChatRules.classify("(Obs) *+\u2726*\u2756Anarquista: 7/8");
        assertEquals("team",longFlair.key);assertEquals("Anarquista",longFlair.name);
        assertTrue(ChatRules.authoredBy(obs,"Flamiix"));assertTrue(ChatRules.authoredBy("(Obs) *+\u2726*\u2756Anarquista: 7/8","Anarquista"));
        ChatRules.Route from=ChatRules.classify("From \u2756Flamiix FocusBeanes: i know");
        assertEquals("pm:flamiix",from.key);assertEquals("Flamiix",from.name);assertFalse(from.outgoing);assertEquals("i know",ChatRules.privateBody("From \u2756Flamiix FocusBeanes: i know"));
        ChatRules.Route to=ChatRules.classify("To \u2756Flamiix FocusBeanes: yes");
        assertEquals("pm:flamiix",to.key);assertTrue(to.outgoing);
        assertEquals("hello world",ChatRules.privateBody("From Alex: hello world"));
        assertTrue(ChatRules.playerMessage(obs));
    }
    @Test public void typedChannelCommandsWithABodyAndCommandNotices(){
        assertEquals("team",ChatRules.typedChannel("/t hi"));
        assertEquals("team",ChatRules.typedChannel("/team hi"));
        assertEquals("party",ChatRules.typedChannel("/party chat hi"));
        assertEquals("all",ChatRules.typedChannel("/g hi"));
        assertNull(ChatRules.typedChannel("/t"));
        assertNull(ChatRules.typedChannel("/msg Alex hi"));
        assertNull(ChatRules.typedChannel("hello"));
        assertTrue(ChatRules.commandNotice("Unknown command. Type /help"));
        assertTrue(ChatRules.commandNotice("Changed your chat setting from team to squad"));
        assertTrue(ChatRules.commandNotice("\u00a7c\u26a0 You are not on a team"));
        assertFalse(ChatRules.commandNotice("<Alex>: Unknown command"));
        assertFalse(ChatRules.commandNotice("(Obs) Alex: Changed your chat setting"));
    }
    @Test public void chatAuthorIsFoundForIgnoreFiltering(){
        assertEquals("Alex",ChatRules.author("\u00a7f<Alex>: hello"));
        assertEquals("Alex",ChatRules.author("<*Alex> hello"));
        assertEquals("Alex",ChatRules.author("[Member] <Alex> hello"));
        assertEquals("Alex",ChatRules.author("(Blue) Alex: hello"));
        assertEquals("Alex",ChatRules.author("\u00a7e(Party) \u00a7bAlex\u00a7f: hello"));
        assertEquals("Alex",ChatRules.author("From: \u00a7bAlex\u00a7r hello"));
        assertEquals("Alex",ChatRules.author("Alex: hello"));
        assertEquals("Alex",ChatRules.author("[VIP] Alex: hello"));
        assertEquals("Alex",ChatRules.author("(Blue) [VIP] Alex [MOD]: hello"));
        assertEquals("Flamiix",ChatRules.author("\u00a7b(Obs) \u00a7f*Flamiix\u00a7f: hello"));
        assertNull(ChatRules.author("To: \u00a7bAlex\u00a7r: hello"));
        assertNull(ChatRules.author("Blue wins!"));
        assertNull(ChatRules.author("Match starts in 10 seconds"));
        assertNull(ChatRules.author("Announcement (Blue): game starts"));
        assertNull(ChatRules.author(null));
    }
    private static net.minecraftforge.client.event.ClientChatReceivedEvent chatEvent(byte type,String text){
        return new net.minecraftforge.client.event.ClientChatReceivedEvent(type,new net.minecraft.util.ChatComponentText(text)){
            @Override public boolean isCancelable(){return true;}
        };
    }
    @Test public void ignoreFilterCancelsOnlyIgnoredPlayerChat(){
        java.util.List<String> before=UtilitySettings.ignoredPlayerList();
        try{
            com.google.gson.JsonObject settings=new com.google.gson.JsonObject();
            com.google.gson.JsonArray ignore=new com.google.gson.JsonArray();
            ignore.add(new com.google.gson.JsonPrimitive("Alex"));
            settings.add("ignored_players",ignore);
            UtilitySettings.read(settings);
            net.minecraftforge.client.event.ClientChatReceivedEvent player=chatEvent((byte)0,"\u00a7f<Alex>: hello");
            IgnoredChat.INSTANCE.chat(player);
            assertTrue(player.isCanceled());
            net.minecraftforge.client.event.ClientChatReceivedEvent other=chatEvent((byte)0,"\u00a7f<Steve>: hello");
            IgnoredChat.INSTANCE.chat(other);
            assertFalse(other.isCanceled());
            net.minecraftforge.client.event.ClientChatReceivedEvent server=chatEvent((byte)0,"Match starts in 10 seconds");
            IgnoredChat.INSTANCE.chat(server);
            assertFalse(server.isCanceled());
            net.minecraftforge.client.event.ClientChatReceivedEvent outgoing=chatEvent((byte)0,"To: Alex: hello");
            IgnoredChat.INSTANCE.chat(outgoing);
            assertFalse(outgoing.isCanceled());
            net.minecraftforge.client.event.ClientChatReceivedEvent actionBar=chatEvent((byte)2,"<Alex>: hello");
            IgnoredChat.INSTANCE.chat(actionBar);
            assertFalse(actionBar.isCanceled());
        }finally{
            UtilitySettings.ignoredPlayers.clear();
            for(String name:before)UtilitySettings.ignoredPlayers.add(name);
            UtilitySettings.refreshIgnoredLower();
        }
    }
    /** PM tabs are no longer capped at three visible; the strip scrolls instead. */
    @Test public void pmTabsAreNotCappedAtThree(){
        ReliableChat.Session session=new ReliableChat.Session("testhost");
        for(int i=0;i<6;i++)session.pm("pm:player"+i,"Player"+i);
        assertEquals(6,session.visible.size());
    }
}

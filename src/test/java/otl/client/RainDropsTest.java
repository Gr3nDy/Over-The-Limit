package otl.client;

import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class RainDropsTest {
    @Rule public TemporaryFolder tmp=new TemporaryFolder();

    @Test public void onlyPositiveRewardLinesCount(){
        assertEquals(5,RainDrops.reward("\u00a7b+5 raindrops \u00a77| \u00a7eKill"));
        assertEquals(3,RainDrops.reward("+3 raindrops | Kill Assist"));
        assertEquals(0,RainDrops.reward("You have 50 raindrops."));
        assertEquals(0,RainDrops.reward("Player said +5 raindrops"));
    }

    @Test public void aCommandReplyIsWaitedForButRewardLinesAreNot(){
        assertTrue(RainDrops.reply("You have 50 raindrops."));
        assertTrue(RainDrops.reply("§6Raindrops: 50"));
        assertFalse(RainDrops.reply("+5 raindrops | Kill"));
    }

    @Test public void theSummaryShowsBothSessionsWithMatchesAndAverage(){
        RainDrops.Stats stats=new RainDrops.Stats("D-current");
        stats.raindrops=30;stats.matches=4;
        String line=RainDrops.summary("Current session",stats);
        assertTrue(line.startsWith("\u00a7eRaindrops Current Session\u00a7r\u00a77:"));
        assertFalse("the current session must not show a date",line.contains("D-current"));
        assertTrue(line.contains("\u00a7b\u00a7l30\u00a7r"));
        assertTrue(line.contains("4"));
        assertTrue(line.contains("7.50"));
        assertTrue(line.contains("avg"));
        RainDrops.Stats last=new RainDrops.Stats("D-last 19:30");
        last.raindrops=9;last.matches=2;
        String lastLine=RainDrops.summary("Last session",last);
        assertTrue(lastLine.startsWith("\u00a7eRaindrops Last Session\u00a7r\u00a77:"));
        assertTrue(lastLine.contains("D-last 19:30"));
        assertTrue(lastLine.contains("\u00a7b\u00a7l9\u00a7r"));
        assertTrue(lastLine.contains("4.50"));
    }

    @Test public void aNewLaunchMovesOnlyANonEmptySessionIntoLast(){
        RainDrops.Data stored=new RainDrops.Data();
        stored.current=new RainDrops.Stats("D-current");
        stored.current.raindrops=12;stored.current.matches=2;
        stored.last=new RainDrops.Stats("D-last");
        stored.last.raindrops=99;stored.last.matches=9;
        RainDrops.Data rolled=RainDrops.rollover(stored,"D-next");
        assertEquals("D-next",rolled.current.date);
        assertEquals(0,rolled.current.raindrops);
        assertEquals("D-current",rolled.last.date);
        assertEquals(12,rolled.last.raindrops);

        stored.current=new RainDrops.Stats("D-next");
        rolled=RainDrops.rollover(stored,"D-later");
        assertEquals("D-last",rolled.last.date);
    }

    @Test public void statsSurviveARoundTrip(){
        RainDrops.Data data=new RainDrops.Data();
        data.current=new RainDrops.Stats("D-current");
        data.current.raindrops=41;data.current.matches=3;
        data.last=new RainDrops.Stats("D-last");
        data.last.raindrops=7;data.last.matches=2;
        Path file=tmp.getRoot().toPath().resolve("raindrops.json");
        try{RainDrops.write(file,data);}catch(Exception e){fail(e.getMessage());}
        RainDrops.Data loaded=RainDrops.read(file);
        assertEquals(41,loaded.current.raindrops);
        assertEquals(3,loaded.current.matches);
        assertEquals("D-current",loaded.current.date);
        assertEquals(7,loaded.last.raindrops);
        assertEquals("D-last",loaded.last.date);
    }
}

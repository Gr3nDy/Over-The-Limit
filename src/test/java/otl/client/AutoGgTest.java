package otl.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class AutoGgTest {
    /** Channel commands after which a plain gg would land somewhere other than global chat. */
    @Test public void channelCommandsAreTracked(){
        assertTrue(AutoGg.switchesAway("/msg alex hi"));
        assertTrue(AutoGg.switchesAway("/r hi"));
        assertTrue(AutoGg.switchesAway("/t defend"));
        assertTrue(AutoGg.switchesAway("/party chat hi"));
        assertFalse(AutoGg.switchesAway("/g hi"));
        assertFalse(AutoGg.switchesAway("gg"));
        assertFalse(AutoGg.switchesAway("/toggle chat"));
        assertFalse(AutoGg.switchesAway("/warp spawn"));
        assertFalse(AutoGg.switchesAway(null));
    }

    @Test public void theGgTextMatchesTheChannel(){
        assertEquals("gg",AutoGg.ggText(false));
        assertEquals("!gg",AutoGg.ggText(true));
    }

    /**
     * The trigger hole this guards: a PM body ending in "wins!" matches MatchEnd's pattern, so
     * only the player-message check keeps private chatter from ending the match.
     */
    @Test public void privateLinesEndingInWinsArePlayerMessages(){
        assertTrue(MatchEnd.is("From: Alex: Blue wins!"));
        assertTrue(ChatRules.playerMessage("From: Alex: Blue wins!"));
        assertTrue(ChatRules.playerMessage("(Blue) Alex: gg blue wins!"));
        assertFalse(ChatRules.playerMessage("Blue wins!"));
        assertFalse(ChatRules.playerMessage("Game over!"));
    }
}

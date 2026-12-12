package otl.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class AutoGgTest {
    /** The gg is sent as an explicit global command, never as plain text into the last channel. */
    @Test public void ggAlwaysGoesToGlobalChat(){
        assertEquals("/g gg",AutoGg.ggMessage());
        assertEquals(ChatRules.channel(ChatRules.ALL)+" gg",AutoGg.ggMessage());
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

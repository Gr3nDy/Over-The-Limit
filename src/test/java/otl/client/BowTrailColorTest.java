package otl.client;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class BowTrailColorTest {
    @Test public void readsColorAtThePlayerNameRatherThanTheRankOrSuffix(){
        assertEquals('c',BallTrail.nameColorCode("\u00a76[VIP] \u00a7C\u00a7lAlex\u00a7b!","Alex"));
        assertEquals('r',BallTrail.nameColorCode("\u00a76[VIP] \u00a7rAlex","Alex"));
        assertEquals('r',BallTrail.nameColorCode("Alex","Alex"));
    }

    /** -1 means the nametag decides; an arrow with no known thrower still honours the other colour. */
    @Test public void anUnloadedThrowerUsesTheOtherPlayersColour(){
        assertEquals(-1,BallTrail.trailOverride(true,true,-1,-1));
        assertEquals(0x00FF00,BallTrail.trailOverride(true,true,0x00FF00,-1));
        assertEquals(0xFF0000,BallTrail.trailOverride(false,true,-1,0xFF0000));
        assertEquals(0xFF0000,BallTrail.trailOverride(false,false,-1,0xFF0000));
        assertEquals(-1,BallTrail.trailOverride(false,false,-1,-1));
    }

    /** The RGB sliders pack back into the 0xRRGGBB the trail colours are stored as. */
    @Test public void thePickerPacksItsChannels(){
        assertEquals(0x112233,new RgbPicker(null,0x112233,v->{},true).rgb());
        assertEquals(0xFFFFFF,new RgbPicker(null,-1,v->{}).rgb());
        assertEquals(0,new RgbPicker(null,0,v->{}).rgb());
    }
}

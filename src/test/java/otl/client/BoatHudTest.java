package otl.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class BoatHudTest {
    /** Normalised yaw: 0 south, 90 west, 135 northwest, 180 north, 270 east. */
    @Test public void onlyTheNorthwestSectorLightsUp(){
        assertTrue(BoatHud.facingNorthWest(135F));
        assertTrue(BoatHud.facingNorthWest(112.5F));
        assertTrue(BoatHud.facingNorthWest(157.5F));
        assertTrue(BoatHud.facingNorthWest(-225F));
        assertFalse(BoatHud.facingNorthWest(90F));   // west
        assertFalse(BoatHud.facingNorthWest(180F));  // north
        assertFalse(BoatHud.facingNorthWest(0F));    // south
        assertFalse(BoatHud.facingNorthWest(-135F)); // northeast
        assertFalse(BoatHud.facingNorthWest(112.4F));
        assertFalse(BoatHud.facingNorthWest(157.6F));
    }

    /** Full strength inside the sector, the chosen dim level outside it. */
    @Test public void opacityFollowsTheSectorAndTheSetting(){
        assertEquals(1F,BoatHud.opacity(135F,25),1E-6);
        assertEquals(0.25F,BoatHud.opacity(0F,25),1E-6);
        assertEquals(0F,BoatHud.opacity(0F,0),1E-6);
        assertEquals(1F,BoatHud.opacity(0F,100),1E-6);
        assertEquals(1F,BoatHud.opacity(0F,250),1E-6);
        assertEquals(0F,BoatHud.opacity(0F,-5),1E-6);
    }
}

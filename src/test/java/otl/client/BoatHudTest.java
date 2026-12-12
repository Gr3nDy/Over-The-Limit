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

    /** With no gate on the icon always shows; a gate on needs its own condition met. */
    @Test public void theHoldingAndRidingGates(){
        assertTrue(BoatHud.shown(false,false,false,false));
        assertFalse(BoatHud.shown(false,false,true,false));
        assertTrue(BoatHud.shown(true,false,true,false));
        assertFalse(BoatHud.shown(false,false,false,true));
        assertTrue(BoatHud.shown(false,true,false,true));
        assertTrue(BoatHud.shown(true,false,true,true));
        assertTrue(BoatHud.shown(false,true,true,true));
        assertFalse(BoatHud.shown(false,false,true,true));
    }

    /** Northwest relative to the facing: ahead is 0, west-facing puts it 45 degrees right. */
    @Test public void theArrowPointsAtNorthwestFromAnyFacing(){
        assertEquals(0F,BoatHud.arrowAngle(135F),1E-6);
        assertEquals(45F,BoatHud.arrowAngle(90F),1E-6);
        assertEquals(-45F,BoatHud.arrowAngle(180F),1E-6);
        assertEquals(135F,BoatHud.arrowAngle(0F),1E-6);
        assertEquals(-135F,BoatHud.arrowAngle(270F),1E-6);
    }

    @Test public void theHudEditorAcceptsTheBoatHudPosition(){
        assertTrue(HudLayout.valid(HudLayout.BOAT));
        assertTrue(HudLayout.valid("boat_hud"));
    }

    /** The editor's corner drag scales the 32px base icon by the saved percent. */
    @Test public void theIconSizeFollowsTheSetting(){
        int before=UtilitySettings.boatHudSize;
        try{
            UtilitySettings.boatHudSize=100;assertEquals(32,BoatHud.iconSize());
            UtilitySettings.boatHudSize=150;assertEquals(48,BoatHud.iconSize());
            UtilitySettings.boatHudSize=50;assertEquals(16,BoatHud.iconSize());
            UtilitySettings.boatHudSize=10;assertEquals(8,BoatHud.iconSize());
        }finally{UtilitySettings.boatHudSize=before;}
    }
}

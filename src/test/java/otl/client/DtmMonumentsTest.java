package otl.client;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.*;

public class DtmMonumentsTest {
    @Test public void onlyDestroyMapsShowMonumentMarkers(){
        assertTrue(DtmMonuments.monumentMap("dtm"));
        assertTrue(DtmMonuments.monumentMap("DTC"));
        assertFalse(DtmMonuments.monumentMap("ctw"));
        assertFalse(DtmMonuments.monumentMap(""));
        assertFalse(DtmMonuments.monumentMap(null));
    }

    /** A 2x2 target is marked in its middle, not on a corner block. */
    @Test public void theMarkerCentresOnTheBlockBox(){
        double[] c=DtmMonuments.center(new double[]{10,20,30,12,21,32});
        assertEquals(11.0,c[0],1E-9);assertEquals(20.5,c[1],1E-9);assertEquals(31.0,c[2],1E-9);
    }

    /** acear_ii wraps its monument cuboid in a region inside a destroyable. */
    @Test public void bundledDtmMonumentsAreParsed(){
        MapInfo map=MapInfo.read("dtm/acear_ii",true,null,id->null);
        assertFalse(map.monuments.isEmpty());
        boolean pillar=false;
        for(double[] box:map.monuments)if(java.util.Arrays.equals(box,new double[]{88,5,0,91,13,2}))pillar=true;
        assertTrue("expected the acear monument pillar, got "+boxes(map.monuments),pillar);
    }

    /** salvo nests destroyables inside destroyables and references regions by id. */
    @Test public void nestedDestroyablesAreParsed(){
        MapInfo map=MapInfo.read("arcade/salvo",true,null,id->null);
        assertFalse(map.monuments.isEmpty());
    }

    private static String boxes(List<double[]> all){
        StringBuilder out=new StringBuilder();
        for(double[] box:all)out.append(java.util.Arrays.toString(box)).append(' ');
        return out.toString();
    }
}

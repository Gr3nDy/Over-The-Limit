package otl.client;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.*;

public class DtmMonumentsTest {
    /** A 2x2 target is marked in its middle, not on a corner block. */    @Test public void theMarkerCentresOnTheBlockBox(){
        double[] c=DtmMonuments.center(new double[]{10,20,30,12,21,32});
        assertEquals(11.0,c[0],1E-9);assertEquals(20.5,c[1],1E-9);assertEquals(31.0,c[2],1E-9);
    }

    /** The arrow sits over the blocks themselves, wherever they stand inside their region. */
    @Test public void theArrowBoundsCoverOnlyTheBlocks(){        java.util.List<int[]> cells=java.util.Arrays.asList(
            new int[]{5,10,5,1,1,1},new int[]{6,10,5,1,1,1},new int[]{5,11,6,1,1,1});
        double[] bounds=DtmMonuments.blockBounds(cells);
        assertArrayEquals(new double[]{5,10,5,7,12,7},bounds,1E-9);
        double[] c=DtmMonuments.center(bounds);
        assertEquals(6.0,c[0],1E-9);assertEquals(12.0,bounds[4],1E-9);
    }

    /** Outline growth is a percent of the blocks' own size per side, and never inverts the box. */
    @Test public void outlineGrowthScalesTheBounds(){
        double[] box={0,0,0,2,2,2};
        assertArrayEquals(new double[]{0,0,0,2,2,2},DtmMonuments.expanded(box,0),1E-9);
        assertArrayEquals(new double[]{-1,-1,-1,3,3,3},DtmMonuments.expanded(box,100),1E-9);
        assertArrayEquals(new double[]{0.5,0.5,0.5,1.5,1.5,1.5},DtmMonuments.expanded(box,-50),1E-9);
    }

    /** The arrow is full strength at range and a faint sixth of it on top of the monument. */
    @Test public void theArrowFadesAsYouApproach(){
        assertEquals(0.9F,DtmMonuments.arrowAlpha(100),1E-6);
        assertEquals(0.9F,DtmMonuments.arrowAlpha(14),1E-6);
        assertEquals(0.45F,DtmMonuments.arrowAlpha(7),1E-6);
        assertEquals(0.9F*0.18F,DtmMonuments.arrowAlpha(0),1E-6);
        assertEquals(0.9F*0.18F,DtmMonuments.arrowAlpha(-3),1E-6);
    }

    /** Declared monument materials are read from the XML so only real targets get outlined. */
    @Test public void declaredMaterialsAreReadFromTheXml(){
        assertTrue(MapInfo.read("dtm/acear_ii",true,null,id->null).monumentMaterials.toString().contains("obsidian"));
        assertTrue(MapInfo.read("arcade/salvo",true,null,id->null).monumentMaterials.toString().contains("stained clay"));
    }

    /** The beam is a narrow column on the blocks' centre, whatever the monument's footprint. */
    @Test public void theBeamCentresOnTheBlocks(){
        assertArrayEquals(new double[]{10,20,30,11,68,31},
            DtmMonuments.beamBox(new double[]{10,20,30,11,21,31}),1E-9);
        assertArrayEquals(new double[]{9.5,10,19.5,10.5,58,20.5},
            DtmMonuments.beamBox(new double[]{8,10,18,12,13,22}),1E-9);
    }

    /** Monuments take their owning team's colour; anything unnamed keeps the picked colour. */
    @Test public void teamColoursComeFromTheOwner(){
        assertEquals(0xFF5555,DtmMonuments.colorFor("red-team",0x123456));
        assertEquals(0x5555FF,DtmMonuments.colorFor("blue",0x123456));
        assertEquals(0x55FF55,DtmMonuments.colorFor("Green Team",0x123456));
        assertEquals(0xFF55FF,DtmMonuments.colorFor("pink",0x123456));
        assertEquals(0xAA0000,DtmMonuments.colorFor("darkred",0x123456));
        assertEquals(0x123456,DtmMonuments.colorFor("",0x123456));
        assertEquals(0x123456,DtmMonuments.colorFor(null,0x123456));
        assertEquals(0x123456,DtmMonuments.colorFor("mystery",0x123456));
    }

    /** Separated blocks get separate outline boxes; touching blocks share one. */
    @Test public void clustersSplitOnAirGaps(){
        java.util.List<int[]> cells=java.util.Arrays.asList(
            new int[]{0,0,0,1,1,1},new int[]{1,0,0,1,1,1},new int[]{5,0,0,1,1,1});
        java.util.List<double[]> clusters=DtmMonuments.clusterBounds(cells);
        assertEquals(2,clusters.size());
        boolean joined=false,separate=false;
        for(double[] b:clusters){
            if(java.util.Arrays.equals(b,new double[]{0,0,0,2,1,1}))joined=true;
            if(java.util.Arrays.equals(b,new double[]{5,0,0,6,1,1}))separate=true;
        }
        assertTrue(joined);assertTrue(separate);
    }

    /** A flat slab is outlined by its outer edges only: no grid lines between the individual blocks. */
    @Test public void theOutlineHasNoPerBlockGrid(){
        java.util.List<int[]> cells=new java.util.ArrayList<>();
        for(int x=0;x<3;x++)for(int z=0;z<3;z++)cells.add(new int[]{x,0,z,1,1,1});
        java.util.List<int[]> edges=DtmMonuments.contourEdges(cells);
        assertFalse("interior top seam must not be drawn",hasEdge(edges,1,1,0,1,1,1));
        assertFalse("interior side seam must not be drawn",hasEdge(edges,0,0,1,0,1,1));
        assertTrue("outer top edge is part of the silhouette",hasEdge(edges,0,1,0,0,1,1));
        assertTrue("outer corner is part of the silhouette",hasEdge(edges,0,0,0,0,1,0));
    }

    /** Blocks placed after the snapshot never join the monument. */
    @Test public void onlyOriginalBlocksSurviveTheSnapshot(){
        java.util.Set<String> original=new java.util.HashSet<>();
        original.add("0,0,0");
        java.util.List<int[]> kept=DtmMonuments.originalCells(original,java.util.Arrays.asList(
            new int[]{0,0,0,1,1,1},new int[]{1,0,0,1,1,1},new int[]{50,60,70,4,4,4}));
        assertEquals(2,kept.size());
        assertEquals(0,kept.get(0)[0]);
        assertEquals(50,kept.get(1)[0]); // large fallback boxes pass through unfiltered
    }

    private static boolean hasEdge(List<int[]> edges,int x1,int y1,int z1,int x2,int y2,int z2){
        for(int[] e:edges){
            if((e[0]==x1&&e[1]==y1&&e[2]==z1&&e[3]==x2&&e[4]==y2&&e[5]==z2)
                ||(e[0]==x2&&e[1]==y2&&e[2]==z2&&e[3]==x1&&e[4]==y1&&e[5]==z1))return true;
        }
        return false;
    }

    /** acear_ii wraps its monument cuboid in a region inside a destroyable. */
    @Test public void bundledDtmMonumentsAreParsed(){        MapInfo map=MapInfo.read("dtm/acear_ii",true,null,id->null);
        assertFalse(map.monuments.isEmpty());
        assertEquals(map.monuments.size(),map.monumentOwners.size());
        boolean pillar=false;
        for(double[] box:map.monuments)if(box[0]==88&&box[3]==91&&box[1]==5&&box[4]==13)pillar=true;
        assertTrue("expected the acear monument pillar, got "+boxes(map.monuments),pillar);
    }

    /** salvo nests destroyables inside destroyables and references regions by id. */
    @Test public void nestedDestroyablesAreParsed(){
        MapInfo map=MapInfo.read("arcade/salvo",true,null,id->null);
        assertFalse(map.monuments.isEmpty());
    }

    /** CTW maps name their wool rooms "monument"; they must not become DTM monument boxes. */
    @Test public void ctwMonumentRegionsAreNotMonuments(){
        MapInfo map=MapInfo.read("ctw/prisma_ctw",true,null,id->null);
        assertTrue(boxes(map.monuments),map.monuments.isEmpty());
    }

    /** The fallback still reads DTM maps that only define a monument-named region union. */
    @Test public void dtmMonumentRegionFallbackStillWorks(){
        MapInfo map=MapInfo.read("mixed/avant_garde",true,null,id->null);
        assertFalse(map.monuments.isEmpty());
    }

    /** Ancient writes both monument cuboids with swapped min/max corners; both must survive. */
    @Test public void ancientMonumentsAreBothParsed(){
        MapInfo map=MapInfo.read("dtcm/ancient",true,null,id->null);
        assertEquals(2,map.monuments.size());
        assertEquals("red-team",map.monumentOwners.get(0));assertEquals("blue-team",map.monumentOwners.get(1));
        assertArrayEquals(new double[]{0,12,-45,2,15,-42},map.monuments.get(0),1E-9);
        assertArrayEquals(new double[]{0,12,44,2,15,47},map.monuments.get(1),1E-9);
    }

    /** A snapshot sealed in the lobby must not survive the teleport into the match world. */
    @Test public void snapshotsAreScopedToOneWorld(){
        Object lobby=new Object(),match=new Object();
        DtmMonuments.scopeToWorld(lobby);
        DtmMonuments.SNAPSHOTS.put("ancient|blue",new java.util.HashSet<String>());
        DtmMonuments.scopeToWorld(lobby);
        assertFalse(DtmMonuments.SNAPSHOTS.isEmpty());
        DtmMonuments.scopeToWorld(match);
        assertTrue(DtmMonuments.SNAPSHOTS.isEmpty());
        DtmMonuments.SNAPSHOTS.put("ancient|blue",new java.util.HashSet<String>());
        DtmMonuments.scopeToWorld(match);
        assertFalse(DtmMonuments.SNAPSHOTS.isEmpty());
    }

    /** Diramu Valley sizes its monument cuboids with size= instead of max=, and references them by region id. */
    @Test public void sizeFormCuboidsAreParsed(){
        MapInfo map=MapInfo.read("dtm/diramu_valley_dtm",true,null,id->null);
        boolean red=false,blue=false;
        for(double[] box:map.monuments){
            if(box[0]==-92&&box[1]==23&&box[2]==231&&box[3]==-91&&box[4]==25&&box[5]==232)red=true;
            if(box[0]==-92&&box[1]==23&&box[2]==173&&box[3]==-91&&box[4]==25&&box[5]==174)blue=true;
        }
        assertTrue("expected both Diramu monuments, got "+boxes(map.monuments),red&&blue);
    }

    private static String boxes(List<double[]> all){
        StringBuilder out=new StringBuilder();
        for(double[] box:all)out.append(java.util.Arrays.toString(box)).append(' ');
        return out.toString();
    }
}

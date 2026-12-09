package otl.client;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SkateboardSkinsTest {
    /** Names and 1-based numbers both work; anything else is rejected rather than guessed. */
    @Test public void theCommandAcceptsNamesAndOneBasedNumbers(){
        assertEquals(0,SkateboardSkins.index("grip"));
        assertEquals(3,SkateboardSkins.index("RED"));
        assertEquals(1,SkateboardSkins.index("2"));
        assertEquals(3,SkateboardSkins.index("4"));
        assertEquals(-1,SkateboardSkins.index("0"));
        assertEquals(-1,SkateboardSkins.index(String.valueOf(SkateboardSkins.COUNT+1)));
        assertEquals(-1,SkateboardSkins.index("purple"));
    }

    /** Every deck index resolves to a distinct name and texture, so none can shadow another. */
    @Test public void everyDeckHasItsOwnName(){
        java.util.Set<String> names=new java.util.HashSet<>();
        java.util.Set<String> textures=new java.util.HashSet<>();
        for(int i=0;i<SkateboardSkins.COUNT;i++){
            names.add(SkateboardSkins.name(i));
            textures.add(SkateboardSkins.texture(i).toString());
            // Each name must round-trip through the command's parser to its own index.
            assertEquals("name "+SkateboardSkins.name(i)+" does not parse back",i,
                SkateboardSkins.index(SkateboardSkins.name(i)));
        }
        assertEquals(SkateboardSkins.COUNT,names.size());
        assertEquals(SkateboardSkins.COUNT,textures.size());
    }

    /** The cart swaps the mesh, so it must own its id instead of borrowing a deck's. */
    @Test public void theCartIsItsOwnLastPick(){
        assertEquals(SkateboardSkins.COUNT-1,SkateboardSkins.CART);
        assertEquals("cart",SkateboardSkins.name(SkateboardSkins.CART));
        org.junit.Assert.assertTrue(SkateboardSkins.isCart(SkateboardSkins.CART));
        org.junit.Assert.assertFalse(SkateboardSkins.isCart(0));
        // A stray id on the wire must not land on the cart just because it is the last one.
        org.junit.Assert.assertFalse(SkateboardSkins.isCart(SkateboardSkins.fallback(0,false)));
    }

    /** A deck this build has no PNG for draws the default instead of the missing checker. */
    @Test public void aMissingDeckFallsBackToTheDefault(){
        assertEquals(2,SkateboardSkins.fallback(2,true));
        assertEquals(0,SkateboardSkins.fallback(2,false));
        assertEquals(0,SkateboardSkins.fallback(0,false));   // the default is drawn as it is
        // Out of range clamps to the last deck, never throws, whatever COUNT is.
        assertEquals(SkateboardSkins.COUNT-1,
            SkateboardSkins.fallback(SkateboardSkins.COUNT+5,true));
        assertEquals(0,SkateboardSkins.fallback(-5,false));
        assertEquals(0,SkateboardSkins.fallback(-5,true));
    }
}

package otl.client;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class MapPreviewTest {
    @Test public void cardFadeNeverWrapsBackToTransparent(){
        int previous=0;
        for(int row=0;row<110;row++){
            int color=MapInfoScreen.bannerShade(row),alpha=color>>>24;
            assertEquals(0,color&0xFFFFFF);assertTrue(alpha>=previous);previous=alpha;
        }
        assertEquals(255,previous);
    }
    @Test public void hoverPreviewSizesAlignWithTooltipsAndStayOnScreen(){
        MapPreview.PreviewBox small=new MapPreview.PreviewBox(854,480,100,100,false,120,8);
        assertEquals(80,small.side);assertEquals(112,small.x);assertEquals(104,small.y);
        MapPreview.PreviewBox large=new MapPreview.PreviewBox(854,480,100,100,true,120,8);
        assertEquals(170,large.side);assertEquals(small.x,large.x);assertEquals(small.y,large.y);
        MapPreview.PreviewBox plain=new MapPreview.PreviewBox(854,480,100,100,false,0,0);
        assertEquals(112,plain.x);assertEquals(88,plain.y);
        MapPreview.PreviewBox bottom=new MapPreview.PreviewBox(854,480,100,470,false,120,8);
        assertEquals(112,bottom.x);assertTrue(bottom.y+bottom.side<458);
        for(int[] size:new int[][]{{320,240},{427,240},{854,480},{100,80}})for(boolean big:new boolean[]{false,true}){
            for(int mx:new int[]{0,size[0]/2,size[0]-1})for(int my:new int[]{0,size[1]/2,size[1]-1}){
                MapPreview.PreviewBox box=new MapPreview.PreviewBox(size[0],size[1],mx,my,big,120,8);
                assertTrue(box.x>=4&&box.y>=4);assertTrue(box.x+box.side+4<=size[0]);assertTrue(box.y+box.side+4<=size[1]);
            }
        }
        MapPreview.PreviewBox labels=new MapPreview.PreviewBox(320,240,310,230,true,120,18,14,14);
        assertTrue(labels.x+labels.side+4<=320&&labels.y+labels.side+28+4<=240);
    }
    @Test public void voteTagsComeOnlyFromExplicitBookHoverText(){
        net.minecraft.util.ChatComponentText line=new net.minecraft.util.ChatComponentText("Allure");
        assertEquals("",MapPreview.voteTags(line));
        line.getChatStyle().setChatHoverEvent(new net.minecraft.event.HoverEvent(net.minecraft.event.HoverEvent.Action.SHOW_TEXT,
            new net.minecraft.util.ChatComponentText("Mode: CTW\nTags: Classic, Casual\nPlayers: 24")));
        assertEquals("Classic, Casual",MapPreview.voteTags(line));
    }
    @Test public void mapCommandRepliesDoNotArmAutoGg() throws Exception {
        Field response=MapPreview.class.getDeclaredField("lastResponseAt");response.setAccessible(true);
        Field waiting=MapPreview.class.getDeclaredField("waitingUntil");waiting.setAccessible(true);
        long oldResponse=response.getLong(null),oldWaiting=waiting.getLong(MapPreview.INSTANCE);
        try{
            waiting.setLong(MapPreview.INSTANCE,0L);response.setLong(null,0L);
            assertTrue(AutoGg.shouldArm("Playing Allure by Author"));
            MapPreview.noteMapCommand(); // works even with previews off
            assertFalse(AutoGg.shouldArm("Playing Allure by Author"));
            assertTrue(AutoGg.shouldArm("Playing Allure by Author")); // the reply was consumed once
            response.setLong(null,System.nanoTime()); // preview-on-command reply
            assertFalse(AutoGg.shouldArm("Playing Allure by Author"));
            assertTrue(AutoGg.shouldArm("The match has started!"));
            assertFalse(AutoGg.shouldArm("Game over!"));
        }finally{response.setLong(null,oldResponse);waiting.setLong(MapPreview.INSTANCE,oldWaiting);}
    }
    @Test public void favoritesKeepRepositoryIdentityAndRejectInvalidPaths(){
        assertEquals("CommunityMaps/master/ctw/allure",UtilitySettings.favoriteKey("ctw/allure/map.png"));
        assertEquals("CommunityMaps/master/ctw/allure",UtilitySettings.favoriteKey("CommunityMaps/master/ctw/allure"));
        assertEquals("PublicMaps/main/ctw/allure",UtilitySettings.favoriteKey("PublicMaps/main/ctw/allure/map.png"));
        assertNull(UtilitySettings.favoriteKey("PublicMaps/main/../secret/map.png"));
        assertNull(UtilitySettings.favoriteKey("PublicMaps/main/ctw\\secret"));
        assertTrue(MapPreview.bundled("ctw/allure/map.png"));
        assertTrue(MapPreview.bundled("CommunityMaps/master/ctw/allure"));
        // The jar is the PublicMaps dataset, so a PublicMaps row for it is bundled too.
        assertTrue(MapPreview.bundled("PublicMaps/main/ctw/allure/map.png"));
        assertFalse(MapPreview.bundled("CommunityMaps/master/ctw/not_a_bundled_map"));
    }
    @Test public void onlyGoldNamedMapLinksGetChatPreviews(){
        net.minecraft.util.ChatComponentText map=new net.minecraft.util.ChatComponentText("100\u2508Rooms");
        net.minecraft.util.ChatStyle style=new net.minecraft.util.ChatStyle().setColor(net.minecraft.util.EnumChatFormatting.GOLD);
        map.setChatStyle(style);
        assertNull(MapPreview.chatQuery(map));
        style.setChatClickEvent(new net.minecraft.event.ClickEvent(net.minecraft.event.ClickEvent.Action.RUN_COMMAND,"/map 100\u2508Rooms"));
        assertEquals("100\u2508Rooms",MapPreview.chatQuery(map));
        net.minecraft.util.ChatComponentText child=new net.minecraft.util.ChatComponentText("Rooms");map.appendSibling(child);
        assertEquals("100\u2508Rooms",MapPreview.chatQuery(child));
        style.setColor(net.minecraft.util.EnumChatFormatting.WHITE);assertNull(MapPreview.chatQuery(map));
        style.setColor(net.minecraft.util.EnumChatFormatting.GOLD);
        for(String command:new String[]{"/map","/vote 1","/maps Allure"}){
            style.setChatClickEvent(new net.minecraft.event.ClickEvent(net.minecraft.event.ClickEvent.Action.RUN_COMMAND,command));
            assertNull(MapPreview.chatQuery(map));
        }
        style.setChatClickEvent(new net.minecraft.event.ClickEvent(net.minecraft.event.ClickEvent.Action.SUGGEST_COMMAND,"/map Promenade"));
        assertEquals("Promenade",MapPreview.chatQuery(map));
        assertNull(MapPreview.chatQuery(null));
    }
    @Test public void namedAndCurrentMapCommandsAreRecognized(){
        assertEquals("Allure",MapPreview.commandQuery(" /MAP   Allure "));
        assertEquals("Haven Tide",MapPreview.commandQuery("/map Haven Tide"));
        assertEquals("100\u2508Rooms",MapPreview.commandQuery("/map 100\u2508Rooms"));
        assertEquals("100rooms",MapInfo.norm(MapPreview.commandQuery("/map 100\u2508Rooms")));
        assertEquals("",MapPreview.commandQuery("/map"));assertEquals("",MapPreview.commandQuery("/map "));
        for(String text:new String[]{"/maple Allure","hello /map Allure","/maps Allure"})assertNull(MapPreview.commandQuery(text));
        assertNull(MapPreview.commandQuery(null));
    }
    @Test public void bookNamesKeepHitCoordinatesAcrossServerSeparatorsAndFormatting(){
        String text="1. \u00a7b100\u2508Rooms\u00a7r (vote)";
        int[] range=MapPreview.nameRange(text,"100_rooms");
        assertNotNull(range);assertEquals("100\u2508Rooms",text.substring(range[0],range[1]));
        assertNotNull(MapPreview.nameRange("Infection: Cataclysm","Infection Cataclysm"));
        assertNull(MapPreview.nameRange("NotAllure","Allure"));
        assertNull(MapPreview.nameRange("Allured","Allure"));
        assertNull(MapPreview.nameRange("Vote","100 Rooms"));
    }
    /** Waits for the bundled name index; failing loudly beats asserting against a half-loaded list. */
    private static void awaitNames() throws InterruptedException {
        for(int i=0;i<1200&&!MapPreview.namesReady;i++)Thread.sleep(25);
        assertTrue("bundled map names did not finish loading",MapPreview.namesReady);
    }

    @Test public void variantNamesResolveToTheirOwnMapInsteadOfAMatchingVariant() throws Exception {
        awaitNames();
        MapPreview.Entry full=MapPreview.resolveEntry("Dark Nebula: Snowball RAGE");
        assertNotNull(full);assertEquals("arcade/standard/bn_dark_nebula",full.path);
        MapPreview.Entry shortVariant=MapPreview.resolveEntry("Snowball RAGE");
        assertNotNull(shortVariant);assertEquals("ctf/happy_rainbow",shortVariant.path);
        MapInfo info=MapInfo.findLocal("Dark Nebula: Snowball RAGE");
        assertNotNull(info);assertEquals("arcade/standard/bn_dark_nebula",info.dir);
    }
    /** Both 101 Rooms and Player Blender carry a Lifesteal variant; the full name must win. */
    @Test public void lifestealVariantResolvesTo101RoomsNotPlayerBlender() throws Exception {
        awaitNames();
        MapPreview.Entry entry=MapPreview.resolveEntry("101 Rooms: Lifesteal");
        assertNotNull(entry);assertEquals("blitz/101_rooms",entry.path);
    }
    @Test public void voteBookVariantLineUsesTheVariantPreview() throws Exception {
        awaitNames();
        MapPreview.Entry variant=MapPreview.resolveEntry("Turf Warz Christmas");
        assertNotNull(variant);assertEquals("arcade/standard/turf_warz/christmas",variant.path);
        assertEquals("Turf Warz Christmas",variant.displayName);
        MapPreview.Entry base=MapPreview.resolveEntry("Turf Warz");
        assertNotNull(base);assertEquals("arcade/standard/turf_warz",base.path);
        MapPreview.Entry renamed=MapPreview.resolveEntry("Acapumpkin");
        assertNotNull(renamed);assertEquals("ctw/acapulco/halloween",renamed.path);
    }
    /**
     * A name wider than the book page is wrapped by splitText, so the hover has to match it
     * across the two rows or the preview never appears for long map names.
     */
    @Test public void aNameWrappedOntoTheNextBookRowStillFindsItsMap() throws Exception {
        awaitNames();
        List<String> rows=Arrays.asList("\u2715 Kalahari","Sanctuary","\u2715 Limbo");
        MapPreview.Hover firstRow=MapPreview.INSTANCE.matchWrapped(rows,0,1,0);
        assertNotNull(firstRow);
        assertEquals("ctf/kalahari_sanctuary",firstRow.entry.path);
        assertEquals("Kalahari",rows.get(0).substring(firstRow.start,firstRow.start+firstRow.len));
        MapPreview.Hover secondRow=MapPreview.INSTANCE.matchWrapped(rows,0,1,1);
        assertNotNull(secondRow);
        assertEquals("ctf/kalahari_sanctuary",secondRow.entry.path);
        assertEquals("Sanctuary",rows.get(1).substring(secondRow.start,secondRow.start+secondRow.len));
        // A name that lives entirely on the neighbouring row is not the row under the cursor.
        List<String> separate=Arrays.asList("\u2715 Limbo","Kalahari Sanctuary");
        assertNull(MapPreview.INSTANCE.matchWrapped(separate,0,1,0));
        // The row on its own still matches, with the same hit coordinates as before.
        MapPreview.Hover single=MapPreview.INSTANCE.matchWrapped(Arrays.asList("\u2715 Kalahari Sanctuary"),0,0,0);
        assertNotNull(single);
        assertEquals("Kalahari Sanctuary","\u2715 Kalahari Sanctuary".substring(single.start,single.start+single.len));
    }

    /**
     * The gallery card and the book hover share this decode path. A blank card for one map
     * means this returned null, so read it through the same resource lookup the game uses.
     */
    @Test public void everyBundledPreviewDecodesThroughTheRuntimePath() throws Exception {
        awaitNames();
        for(String dir:new String[]{"ctf/kalahari_sanctuary","ctw/allure"}){
            assertNotNull(dir,MapPreview.bundledDir("CommunityMaps/master/"+dir));
            try(InputStream in=MapPreview.class.getResourceAsStream("/assets/otl/maps/"+dir+"/map.png")){
                assertNotNull("missing resource for "+dir,in);
                BufferedImage image=MapPreview.readSquare(in);
                assertNotNull("decode failed for "+dir,image);
                assertEquals(image.getWidth(),image.getHeight());
            }
        }
    }

    @Test public void serverResponsesKeepTheExactRepository(){
        assertEquals("PublicMaps/main/fun/blitz/100_rooms",MapPreview.serverQuery("XML: OvercastCommunity/PublicMaps /fun/blitz/100_rooms [View]"));
        assertEquals("CommunityMaps/master/dtcm/haven_tide",MapPreview.serverQuery("XML: OvercastCommunity/CommunityMaps /dtcm/haven_tide [View]"));
        assertEquals("Xyth KotF",MapPreview.serverQuery("Playing Xyth KotF by Unknown"));
        assertEquals("Home by the Sea",MapPreview.serverQuery("Playing Home by the Sea by Alice"));
        assertNull(MapPreview.serverQuery("Alex: XML: OvercastCommunity/PublicMaps /foo"));
    }
    @Test public void galleryIncludesBothRepositoriesWithoutMergingTheirIdentities(){
        java.util.List<String> before=MapRemote.catalog;
        try{
            MapRemote.catalog=java.util.Arrays.asList("PublicMaps/main/ctw/shared","CommunityMaps/master/ctw/shared","CommunityMaps/master/ctw/allure");
            java.util.List<String> paths=new MapGalleryScreen(null).paths();
            assertTrue(paths.contains("PublicMaps/main/ctw/shared/map.png"));
            assertTrue(paths.contains("CommunityMaps/master/ctw/shared/map.png"));
            assertEquals(1,java.util.Collections.frequency(paths,"CommunityMaps/master/ctw/allure/map.png"));
        }finally{MapRemote.catalog=before;}
    }
    @Test public void everyGalleryCellFitsAndUsesTheSameClickCoordinates(){
        for(int[] size:new int[][]{{320,240},{427,240},{640,360},{854,480},{1920,1080}}){
            int top=84;
            MapGalleryScreen.Grid grid=new MapGalleryScreen.Grid(size[0],size[1],top);
            Set<Integer> indices=new HashSet<>();
            for(int i=0;i<grid.perPage();i++){
                int x=grid.x(i),y=grid.y(i);
                assertTrue(x>=0);assertTrue(x+grid.cellWidth<=size[0]);
                assertTrue(y>=top);assertTrue(y+grid.cellHeight<=size[1]-48);
                assertEquals(i,grid.indexAt(x+grid.cellWidth/2,y+grid.cellHeight/2));
                indices.add(grid.indexAt(x+grid.cellWidth/2,y+grid.cellHeight/2));
            }
            assertEquals(grid.perPage(),indices.size());
            assertEquals(-1,grid.indexAt(grid.left-1,top));
            assertEquals(-1,grid.indexAt(grid.left,size[1]-28));
        }
        assertEquals(12,new MapGalleryScreen.Grid(854,480,84).perPage());
    }

    @Test public void thumbnailAndExactBundledPathReferToTheSameMap(){
        MapInfo info=MapInfo.findLocal("ctw/allure");
        assertNotNull(info);assertEquals("ctw/allure",info.dir);assertEquals("Allure",info.name);
        assertEquals(24,info.players);assertTrue(info.objective.contains("wool"));
    }

    @Test public void squarePreviewCropsInsteadOfPadding(){
        BufferedImage source=new BufferedImage(4,2,BufferedImage.TYPE_INT_ARGB);
        source.setRGB(1,0,0xffff0000);source.setRGB(2,1,0xff00ff00);
        BufferedImage result=MapPreview.square(source);
        assertEquals(2,result.getWidth());assertEquals(2,result.getHeight());
        assertEquals(0xffff0000,result.getRGB(0,0));assertEquals(0xff00ff00,result.getRGB(1,1));
        assertSame(result,MapPreview.square(result));
    }

    @Test public void squareCardImageFitsBesideMetadataAndAboveFooter(){
        for(int[] size:new int[][]{{320,240},{427,240},{640,360},{854,480}}){
            int side=MapInfoScreen.imageSide(size[0],size[1]);
            assertTrue(side>0);assertTrue(side+88<=size[1]);
            assertTrue(side*2+40<=Math.min(620,size[0]-20));
        }
    }
}

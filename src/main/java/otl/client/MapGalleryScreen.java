package otl.client;

import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** Bundled community previews plus the cached catalogs of both repositories. */
final class MapGalleryScreen extends GuiScreen {
    private static final int GRID_TOP=48,SIDEBAR_ROW_H=16,SIDEBAR_STEP=18,SIDEBAR_SECTION=20;
    private final GuiScreen parent;
    private GuiTextField search;
    private int page,source,mode,variantFilter,teamsFilter;
    private Grid grid;
    private List<String> filtered=Collections.emptyList();
    private String filterKey;
    private boolean favoritesOnly,bundledOnly;
    private List<String> catalogModes,catalogVariants;
    private Object modesVersion,variantsVersion;
    private boolean variantsNamesReady;
    private List<Integer> teamCache;
    private boolean teamCacheReady;
    private int sidebarX,sidebarWidth,sidebarTop,sidebarBottom,sidebarScroll;
    private final List<int[]> chipBoxes=new ArrayList<>();
    private final List<Object[]> sectionLabels=new ArrayList<>();
    /** Set while the sidebar thumb is held; {@code scrollGrab} is where inside the thumb it was. */
    private boolean draggingScroll;
    private int scrollGrab;

    static final class Grid {
        final int columns,rows,cellWidth,cellHeight,image,left,top;
        Grid(int width,int height,int top){
            this.top=top;
            int available=Math.max(52,height-top-48);
            columns=Math.max(1,Math.min(4,(width-16)/120));
            rows=Math.max(1,Math.min(3,available/104));
            cellWidth=Math.min(120,(width-16)/columns);
            cellHeight=Math.min(120,available/rows);
            image=Math.max(1,Math.min(80,Math.min(cellWidth-12,cellHeight-28)));
            left=(width-columns*cellWidth)/2;
        }
        int perPage(){return columns*rows;}
        int x(int i){return left+i%columns*cellWidth;}
        int y(int i){return top+i/columns*cellHeight;}
        int indexAt(int x,int y){
            x-=left;y-=top;
            return x<0||y<0||x>=columns*cellWidth||y>=rows*cellHeight?-1:y/cellHeight*columns+x/cellWidth;
        }
    }

    MapGalleryScreen(GuiScreen parent){this.parent=parent;}

    public boolean doesGuiPauseGame(){return false;}

    public void initGui(){
        UtilitySettings.load();
        MapRemote.requestCatalog();
        loadFilters();
        String query=search==null?"":search.getText();
        int searchWidth=Math.max(60,Math.min(300,width-sidebarWidth()-44));
        search=new GuiTextField(0,fontRendererObj,16,24,searchWidth,20);
        search.setMaxStringLength(80);
        search.setEnableBackgroundDrawing(false);
        search.setText(query);
        search.setFocused(true);
        buttonList.clear();
        int cx=(width-sidebarWidth())/2;
        buttonList.add(new NeutralButton(1,cx-160,height-28,60,BedrockTokens.CONTROL_H,"Prev",false));
        buttonList.add(new NeutralButton(2,cx-40,height-28,80,BedrockTokens.CONTROL_H,"Back",false));
        buttonList.add(new NeutralButton(3,cx+100,height-28,60,BedrockTokens.CONTROL_H,"Next",false));
        layout();
    }

    /** The sidebar owns the right edge; the grid is centred in what is left. */
    private void layout(){
        int contentWidth=Math.max(96,width-sidebarWidth()-24);
        grid=new Grid(contentWidth,height,GRID_TOP);
        layoutSidebar();
    }

    private int sidebarWidth(){return Math.max(112,Math.min(168,width/4));}

    /** Clamp a scroll offset so the last row never scrolls past the bottom of the viewport. */
    static int clampScroll(int scroll,int content,int visible){
        if(content<=visible)return 0;
        return Math.max(0,Math.min(scroll,content-visible));
    }

    /** Every sidebar row worth of height; the whole column shares one scroll offset. */
    private int sidebarHeight(){
        int rows=3+modeValues().size()+variantValues().size()+teamValuesCached().size()+2;
        return SIDEBAR_SECTION*5+SIDEBAR_STEP*rows+24;
    }

    private int sidebarViewport(){return Math.max(1,sidebarBottom-(GRID_TOP+2));}

    private void layoutSidebar(){
        chipBoxes.clear();sectionLabels.clear();
        sidebarWidth=sidebarWidth();
        sidebarX=width-sidebarWidth-12;
        sidebarTop=GRID_TOP+6;
        sidebarBottom=height-48;
        List<String> games=modeValues();
        if(mode>=games.size())mode=0;
        List<String> variants=variantValues();
        if(variantFilter>=variants.size())variantFilter=0;
        List<Integer> teams=teamValuesCached();
        if(teamsFilter>=teams.size())teamsFilter=0;

        sidebarScroll=clampScroll(sidebarScroll,sidebarHeight(),sidebarViewport());
        int y=sidebarTop-sidebarScroll;
        section("Repository",y);
        y+=SIDEBAR_SECTION;
        for(int id=6;id<=8;id++){row(y,id,0);y+=SIDEBAR_STEP;}
        y+=6;
        section("Games",y);
        y+=SIDEBAR_SECTION;
        for(int i=0;i<games.size();i++){row(y,100+i,i);y+=SIDEBAR_STEP;}
        y+=6;
        section("Editions",y);
        y+=SIDEBAR_SECTION;
        for(int i=0;i<variants.size();i++){row(y,200+i,i);y+=SIDEBAR_STEP;}
        y+=6;
        section("Teams",y);
        y+=SIDEBAR_SECTION;
        for(int i=0;i<teams.size();i++){row(y,300+i,i);y+=SIDEBAR_STEP;}
        y+=6;
        section("Saved",y);
        y+=SIDEBAR_SECTION;
        row(y,10,0);y+=SIDEBAR_STEP;
        row(y,11,0);
    }

    private void section(String label,int y){
        sectionLabels.add(new Object[]{label,sidebarX,y});
    }

    private void row(int y,int id,int meta){
        chipBoxes.add(new int[]{sidebarX,y,sidebarWidth-8,SIDEBAR_ROW_H,id,meta});
    }

    /** Return map paths matching the current search and every active filter. */
    List<String> paths(){
        String query=search==null?"":search.getText();
        List<String> catalog=MapRemote.catalog;
        List<String> values=modeValues();
        if(mode>=values.size())mode=0;
        List<Integer> teams=teamValuesCached();
        if(teamsFilter>=teams.size())teamsFilter=0;
        String key=query+'\u0000'+(catalog==null?0:System.identityHashCode(catalog))+'\u0000'+MapPreview.namesReady+'\u0000'
            +MapPreview.nameVersion+'\u0000'
            +source+'\u0000'+values.get(mode)+'\u0000'+variantValues().get(Math.min(variantFilter,variantValues().size()-1))+'\u0000'
            +teams.get(teamsFilter)+'\u0000'+favoritesOnly+'\u0000'+bundledOnly;
        if(key.equals(filterKey))return filtered;
        filterKey=key;
        filtered=filterPaths(query,catalog,source,values.get(mode),variantValues().get(Math.min(variantFilter,variantValues().size()-1)),
            teams.get(teamsFilter),favoritesOnly,bundledOnly);
        return filtered;
    }

    static List<String> filterPaths(String query,List<String> catalog,int source,String mode,boolean favoritesOnly,boolean bundledOnly){
        return filterPaths(query,catalog,source,mode,"",-1,favoritesOnly,bundledOnly);
    }

    static List<String> filterPaths(String query,List<String> catalog,int source,String mode,String variant,boolean favoritesOnly,boolean bundledOnly){
        return filterPaths(query,catalog,source,mode,variant,-1,favoritesOnly,bundledOnly);
    }

    /** variant is "" for every map, "default" for base maps only, or a seasonal variant name; teams -1 means any. */
    static List<String> filterPaths(String query,List<String> catalog,int source,String mode,String variant,int teams,boolean favoritesOnly,boolean bundledOnly){
        String q=query==null?"":query.toLowerCase(Locale.ROOT).trim();
        String normalized=MapInfo.norm(q);
        String selected=mode==null?"":mode.toLowerCase(Locale.ROOT);
        List<String> out=new ArrayList<>();
        Set<String> paths=new LinkedHashSet<>();
        // Jar rows first: their CommunityMaps identity keeps saved favorites valid.
        for(String p:MapPreviewIndex.PATHS){
            if(p.endsWith("/map.png"))paths.add("CommunityMaps/master/"+p);
            // A map without a preview still belongs in the index; its card just has no picture.
            else if(p.endsWith("/map.xml"))paths.add("CommunityMaps/master/"+p.substring(0,p.length()-8)+"/map.png");
        }
        if(catalog!=null)for(String dir:catalog)paths.add(dir+"/map.png");
        // The same map can arrive from both the jar and a catalog with different casing.
        Set<String> emitted=new HashSet<>();
        for(String p:paths){
            String dir=p.substring(0,p.length()-8);
            if(source==1&&!dir.startsWith("CommunityMaps/master/"))continue;
            if(source==2&&!dir.startsWith("PublicMaps/main/"))continue;
            if(!selected.isEmpty()&&!hasTag(dir,selected))continue;
            if("variants".equals(variant)?!MapPreview.hasVariants(dir):!variantFilterMatches(variantOf(dir),variant))continue;
            if(!teamFilterMatches(MapPreview.teams(dir),teams))continue;
            if(bundledOnly&&!MapPreview.bundled(dir))continue;
            if(favoritesOnly&&!UtilitySettings.mapFavorites.contains(UtilitySettings.favoriteKey(p)))continue;
            String bundled=MapPreview.bundledDir(dir);
            // A map whose picture lives in its own "default" world shows that card alone, never a bare base card.
            if(bundled==null&&MapPreview.hasDefaultWorld(dir))continue;
            // The default world's card stands in for its base map, so both repositories dedupe to one.
            String key=bundled==null?MapPreview.relative(dir):bundled.endsWith("/default")?MapInfo.parent(bundled):bundled;
            if(key==null)key=dir;
            if(!emitted.add(key.toLowerCase(Locale.ROOT)))continue;
            if(q.isEmpty()){
                out.add(p);
            } else {
                String name=mapName(dir).toLowerCase(Locale.ROOT);
                if(name.contains(q)||dir.toLowerCase(Locale.ROOT).contains(q)||(!normalized.isEmpty()&&MapInfo.norm(name).contains(normalized)))out.add(p);
            }
        }
        // Names load in the background, so this re-sorts whenever the index becomes ready.
        out.sort((a,b)->{
            int cmp=compareNames(mapName(a.substring(0,a.length()-8)),mapName(b.substring(0,b.length()-8)));
            return cmp!=0?cmp:a.compareTo(b);
        });
        return out;
    }

    /** Numbers before letters, digit runs by value, then letters case-insensitively. */
    static int compareNames(String a,String b){
        int i=0,j=0;
        while(i<a.length()&&j<b.length()){
            char ca=a.charAt(i),cb=b.charAt(j);
            boolean da=Character.isDigit(ca),db=Character.isDigit(cb);
            if(da&&db){
                int si=i,sj=j;
                while(i<a.length()&&Character.isDigit(a.charAt(i)))i++;
                while(j<b.length()&&Character.isDigit(b.charAt(j)))j++;
                String na=trimZeros(a.substring(si,i)),nb=trimZeros(b.substring(sj,j));
                int cmp=na.length()!=nb.length()?na.length()-nb.length():na.compareTo(nb);
                if(cmp!=0)return cmp;
                continue;
            }
            if(da!=db)return da?-1:1;
            char la=Character.toLowerCase(ca),lb=Character.toLowerCase(cb);
            if(la!=lb)return la-lb;
            i++;j++;
        }
        return (a.length()-i)-(b.length()-j);
    }

    private static String trimZeros(String digits){
        int start=0;
        while(start<digits.length()-1&&digits.charAt(start)=='0')start++;
        return digits.substring(start);
    }

    private List<String> modeValues(){
        if(modesVersion!=MapRemote.catalog||catalogModes==null){
            catalogModes=MapGalleryScreen.modeValues(MapRemote.catalog);
            modesVersion=MapRemote.catalog;
            if(mode>=catalogModes.size())mode=0;
        }
        return catalogModes;
    }

    /** The site's game tags that at least one bundled or catalog map carries, "All" first. */
    static List<String> modeValues(List<String> catalog){
        Set<String> present=new HashSet<>();
        for(String p:MapPreviewIndex.PATHS)for(String tag:MapTags.games(p))present.add(tag);
        if(catalog!=null)for(String dir:catalog)for(String tag:MapTags.games(dir))present.add(tag);
        List<String> out=new ArrayList<>();
        out.add("");
        for(String game:MapTags.GAMES)if(present.contains(game))out.add(game);
        return out;
    }

    /** "christmas" and friends tag a seasonal re-skin; "" means a normal map. */
    static String variantOf(String path){
        String dir=path;
        if(dir.endsWith("/map.png")||dir.endsWith("/map.xml"))dir=dir.substring(0,dir.length()-8);
        for(String prefix:MapRemote.SOURCES)if(dir.startsWith(prefix+"/")){dir=dir.substring(prefix.length()+1);break;}
        return MapInfo.folderVariant(dir);
    }

    static boolean variantFilterMatches(String variant,String filter){
        if(filter==null||filter.isEmpty())return true;
        if("default".equals(filter))return variant.isEmpty();
        return filter.equals(variant);
    }

    /** All, then base maps, then maps that declare variants, then every seasonal variant present. */
    static List<String> variantValues(List<String> catalog){
        Set<String> values=new TreeSet<>();
        for(String p:MapPreviewIndex.PATHS){String v=variantOf(p);if(!v.isEmpty())values.add(v);}
        if(catalog!=null)for(String dir:catalog){String v=variantOf(dir);if(!v.isEmpty())values.add(v);}
        List<String> out=new ArrayList<>();
        out.add("");out.add("default");
        if(anyBundledVariants())out.add("variants");
        out.addAll(values);
        return out;
    }

    private static boolean anyBundledVariants(){
        if(!MapPreview.namesReady)return false;
        for(String p:MapPreviewIndex.PATHS)if(MapPreview.hasVariants(p))return true;
        return false;
    }

    private List<String> variantValues(){
        if(variantsVersion!=MapRemote.catalog||variantsNamesReady!=MapPreview.namesReady||catalogVariants==null){
            catalogVariants=variantValues(MapRemote.catalog);
            variantsVersion=MapRemote.catalog;
            variantsNamesReady=MapPreview.namesReady;
            if(variantFilter>=catalogVariants.size())variantFilter=0;
        }
        return catalogVariants;
    }

    static String filterLabel(String value){
        if(value.isEmpty())return "All";
        if("default".equals(value))return "Base map";
        return value.replace('_',' ').toUpperCase(Locale.ROOT);
    }

    private static boolean hasTag(String dir,String tag){
        for(String t:MapTags.games(dir))if(t.equals(tag))return true;
        return false;
    }

    /** -1 any, otherwise the site's bucket: 0 free-for-all, 2/3/4 exact, 5 for 5-7, 8 for 8+. */
    static boolean teamFilterMatches(int teams,int filter){
        if(filter<0)return true;
        if(teams<0)return false;
        return MapTags.teamBucket(teams)==filter;
    }

    /** Any, free-for-all, then the site's team buckets that the bundle actually contains. */
    static List<Integer> teamValues(){
        Set<Integer> present=new HashSet<>();
        for(String p:MapPreviewIndex.PATHS){
            if(!p.endsWith("/map.png"))continue;
            int n=MapPreview.teams(p);
            if(n>=0)present.add(MapTags.teamBucket(n));
        }
        List<Integer> out=new ArrayList<>();
        out.add(-1);
        out.add(0);
        for(int bucket:new int[]{2,3,4,5,8})if(present.contains(bucket))out.add(bucket);
        return out;
    }

    private List<Integer> teamValuesCached(){
        if(teamCache==null||(MapPreview.namesReady&&!teamCacheReady)){
            teamCache=teamValues();
            teamCacheReady=MapPreview.namesReady;
        }
        return teamCache;
    }

    static String teamLabel(int teams){
        if(teams<0)return "All";
        if(teams==0)return "Free for all";
        if(teams==5)return "5-7 teams";
        if(teams==8)return "8+ teams";
        return teams+" teams";
    }

    void applyChip(int id){
        if(id>=6&&id<=8)source=id-6;
        else if(id>=300){
            List<Integer> values=teamValuesCached();
            teamsFilter=Math.max(0,Math.min(id-300,values.size()-1));
        }
        else if(id>=200){
            List<String> values=variantValues();
            variantFilter=Math.max(0,Math.min(id-200,values.size()-1));
        }
        else if(id>=100){
            List<String> values=modeValues();
            mode=Math.max(0,Math.min(id-100,values.size()-1));
        }
        else if(id==10)favoritesOnly=!favoritesOnly;
        else if(id==11)bundledOnly=!bundledOnly;
        page=0;filterKey=null;saveFilters();layout();
    }

    /** Saved mode is a folder name: a catalog refresh cannot turn it into a different index. */
    private void loadFilters(){
        source=UtilitySettings.gallerySource;
        favoritesOnly=UtilitySettings.galleryFavoritesOnly;
        bundledOnly=UtilitySettings.galleryBundledOnly;
        int saved=modeValues().indexOf(UtilitySettings.galleryMode.toLowerCase(Locale.ROOT));
        mode=saved<0?0:saved;
        int savedVariant=variantValues().indexOf(UtilitySettings.galleryVariant.toLowerCase(Locale.ROOT));
        variantFilter=savedVariant<0?0:savedVariant;
        int savedTeams=teamValuesCached().indexOf(UtilitySettings.galleryTeams);
        teamsFilter=savedTeams<0?0:savedTeams;
    }

    private void saveFilters(){
        UtilitySettings.gallerySource=source;
        List<String> values=modeValues();
        UtilitySettings.galleryMode=mode>0&&mode<values.size()?values.get(mode):"";
        List<String> variants=variantValues();
        UtilitySettings.galleryVariant=variantFilter>0&&variantFilter<variants.size()?variants.get(variantFilter):"";
        List<Integer> teams=teamValuesCached();
        UtilitySettings.galleryTeams=teamsFilter>=0&&teamsFilter<teams.size()?teams.get(teamsFilter):-1;
        UtilitySettings.galleryFavoritesOnly=favoritesOnly;
        UtilitySettings.galleryBundledOnly=bundledOnly;
        UtilitySettings.save();
    }

    protected void actionPerformed(GuiButton b){
        List<String> list=paths();
        int maxPage=pages(list.size());
        if(b.id==1){ // Prev
            page=Math.max(0,page-1);
        } else if(b.id==2){ // Back
            mc.displayGuiScreen(parent);
        } else if(b.id==3){ // Next
            page=Math.min(maxPage-1,page+1);
        }
    }

    protected void keyTyped(char c,int key) throws IOException{
        if(key==1){
            mc.displayGuiScreen(parent);
            return;
        }
        String before=search.getText();
        search.textboxKeyTyped(c,key);
        if(!before.equals(search.getText())){page=0;filterKey=null;}
    }

    /** Mouse wheel scrolls the game list in the sidebar, pages elsewhere. */
    public void handleMouseInput() throws IOException{
        super.handleMouseInput();
        int wheel=Mouse.getEventDWheel();
        if(wheel==0)return;
        int mx=Mouse.getEventX()*width/mc.displayWidth;
        if(mx>=sidebarX-6){
            int my=Mouse.getEventY()*height/mc.displayHeight;
            if(my>=GRID_TOP&&my<sidebarBottom){
                sidebarScroll=clampScroll(sidebarScroll+(wheel>0?-2:2),sidebarHeight(),sidebarViewport());
                return;
            }
        }
        List<String> list=paths();
        int maxPage=pages(list.size());
        if(wheel>0) page=Math.max(0,page-1);
        else page=Math.min(maxPage-1,page+1);
    }

    /** Mouse click on a map cell opens the info card. */
    protected void mouseClicked(int mx,int my,int button) throws IOException{
        super.mouseClicked(mx,my,button);
        search.mouseClicked(mx,my,button);
        if(mc.currentScreen!=this)return;
        if(button!=0) return;
        int[] bar=scrollbar();
        if(bar!=null){
            int thumbY=bar[1]+(bar[3]-bar[2])*sidebarScroll/(bar[4]-bar[3]);
            // The bar is drawn 2 px wide, which is too thin to hit, so the grab area is padded.
            if(mx>=bar[0]-3&&mx<bar[0]+5&&my>=bar[1]&&my<bar[1]+bar[3]){
                draggingScroll=true;
                if(my>=thumbY&&my<thumbY+bar[2]){
                    scrollGrab=my-thumbY;
                }else{
                    // A click on the bare track jumps the thumb there, then keeps dragging it.
                    scrollGrab=bar[2]/2;
                    dragScrollTo(my-scrollGrab);
                    layoutSidebar();
                }
                return;
            }
        }
        for(int[] box:chipBoxes){
            // A chip scrolled outside the panel must not answer clicks meant for the grid.
            if(box[1]+box[3]<=GRID_TOP+2||box[1]>=sidebarBottom)continue;
            if(BedrockUi.hit(mx,my,box[0],box[1],box[2],box[3])){applyChip(box[4]);return;}
        }
        List<String> list=paths();
        int i=grid.indexAt(mx,my),idx=page*grid.perPage()+i;
        if(i>=0&&idx<list.size()){
            String path=list.get(idx);
            int x=grid.x(i),y=grid.y(i);
            if(mx>=x+grid.cellWidth-19&&mx<x+grid.cellWidth-2&&my>=y+3&&my<y+21){
                String key=UtilitySettings.favoriteKey(path);
                if(key!=null){if(!UtilitySettings.mapFavorites.add(key))UtilitySettings.mapFavorites.remove(key);UtilitySettings.save();filterKey=null;}
                return;
            }
            openMapCard(path);
        }
    }

    /** Dragging the sidebar thumb; the grid is paged, so it has nothing to drag. */
    protected void mouseClickMove(int mx,int my,int button,long timeSinceLastClick){
        if(!draggingScroll)return;
        dragScrollTo(my-scrollGrab);
        layoutSidebar();
    }

    protected void mouseReleased(int mx,int my,int state){
        draggingScroll=false;
        super.mouseReleased(mx,my,state);
    }

    /** Open the map info card for the given path. */
    private void openMapCard(String path){
        mc.displayGuiScreen(new MapInfoScreen(path.substring(0,path.length()-8),this));
    }

    private static String mapName(String dir){
        String name=MapPreview.displayName(dir);
        return name==null||name.isEmpty()?dir.substring(dir.lastIndexOf('/')+1).replace('_',' '):name;
    }

    private int pages(int size){return Math.max(1,(size+grid.perPage()-1)/grid.perPage());}

    public void drawScreen(int mx,int my,float partial){
        layout();
        drawDefaultBackground();
        int header=grid.top-4;
        drawRect(0,0,width,header,BedrockUi.PANEL);
        drawRect(0,header-1,width,header,BedrockUi.EDGE);
        drawString(fontRendererObj,"Map Gallery",12,7,BedrockUi.TEXT);
        drawString(fontRendererObj,fontRendererObj.trimStringToWidth(MapRemote.catalogStatus,Math.max(0,width-200)),
            118,7,BedrockUi.DIM);
        BedrockUi.inset(12,18,search.width+8,20);
        search.drawTextBox();

        BedrockUi.rounded(sidebarX-6,GRID_TOP,sidebarWidth,sidebarBottom-GRID_TOP,4,BedrockUi.PANEL);
        BedrockUi.outline(sidebarX-6,GRID_TOP,sidebarWidth,sidebarBottom-GRID_TOP,BedrockUi.EDGE);
        scissor(sidebarX-6,GRID_TOP+2,sidebarWidth,sidebarViewport());
        for(Object[] section:sectionLabels){
            String label=(String)section[0];
            int sx=(Integer)section[1],sy=(Integer)section[2];
            drawString(fontRendererObj,label,sx,sy+1,BedrockUi.MUTED);
            drawRect(sx,sy+12,sx+sidebarWidth-8,sy+13,BedrockUi.EDGE);
        }
        for(int[] box:chipBoxes)BedrockUi.chip(fontRendererObj,box[0],box[1],box[2],box[3],
            chipLabel(box[4],box[5]),chipActive(box[4],box[5]),BedrockUi.hit(mx,my,box[0],box[1],box[2],box[3]));
        endScissor();
        drawSidebarScrollbar();

        List<String> list=paths();
        int maxPage=pages(list.size());
        page=Math.min(page,maxPage-1);
        int start=page*grid.perPage();

        // draw maps
        for(int i=0;i<grid.perPage();i++){
            int idx=start+i;
            if(idx>=list.size()) break;
            int x=grid.x(i),y=grid.y(i),cellW=grid.cellWidth,cellH=grid.cellHeight,side=grid.image;

            String path=list.get(idx);
            ResourceLocation tex=MapPreview.galleryTexture(path);
            boolean hover=grid.indexAt(mx,my)==i;
            int cx=x+2,cy=y+2,cw=cellW-4,ch=cellH-4;

            // Lunar card: dark fill, 1px outline, blue ring on hover.
            BedrockUi.rounded(cx,cy,cw,ch,4,hover?BedrockTokens.STATE_HOVER:BedrockUi.SLOT);
            BedrockUi.outline(cx,cy,cw,ch,BedrockUi.EDGE);
            if(hover)BedrockUi.outline(cx,cy,cw,ch,BedrockTokens.STATE_SELECTED);
            MapPreview.star(x+cellW-16,y+5,UtilitySettings.mapFavorites.contains(UtilitySettings.favoriteKey(path))?0xFFFFD34F:BedrockUi.DIM);

            // draw square thumbnail (1:1 ratio) in a recessed frame
            int ix=x+(cellW-side)/2,iy=y+7;
            BedrockUi.rounded(ix-2,iy-2,side+4,side+4,2,BedrockUi.INSET);
            if(tex!=null){
                GlStateManager.enableTexture2D();
                GlStateManager.enableBlend();
                GlStateManager.color(1,1,1,1);
                mc.getTextureManager().bindTexture(tex);
                Gui.drawModalRectWithCustomSizedTexture(ix,iy,0,0,side,side,side,side);
            } else {
                drawRect(ix,iy,ix+side,iy+side,BedrockUi.PANEL);
            }

            // draw name below image
            String dir=path.substring(0,path.length()-8);
            String name=mapName(dir);
            drawString(fontRendererObj,fontRendererObj.trimStringToWidth(name,cellW-12),x+6,y+side+11,0xFFFFFFFF);
        }

        // pagination info
        drawCenteredString(fontRendererObj,"Page "+(page+1)+" / "+maxPage+"  ("+list.size()+" maps)",(width-sidebarWidth)/2,height-41,BedrockUi.MUTED);
        for(GuiButton b:buttonList){if(b.id==1)b.enabled=page>0;else if(b.id==3)b.enabled=page<maxPage-1;}
        super.drawScreen(mx,my,partial);
    }

    private void scissor(int x,int y,int w,int h){
        int sf=new ScaledResolution(mc).getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x*sf,mc.displayHeight-(y+h)*sf,w*sf,h*sf);
    }

    private void endScissor(){GL11.glDisable(GL11.GL_SCISSOR_TEST);}

    /** A thin track on the panel edge, so "there is more below" is visible without hunting. */
    private void drawSidebarScrollbar(){
        int[] bar=scrollbar();
        if(bar==null)return;
        int thumbY=bar[1]+(bar[3]-bar[2])*sidebarScroll/(bar[4]-bar[3]);
        drawRect(bar[0],bar[1],bar[0]+2,bar[1]+bar[3],BedrockUi.INSET);
        drawRect(bar[0],thumbY,bar[0]+2,thumbY+bar[2],BedrockUi.MUTED);
    }

    /**
     * Track geometry: {x, top, thumb height, viewport height, content height}, or null when the
     * whole column already fits. The thumb and the drag share one set of numbers.
     */
    private int[] scrollbar(){
        int content=sidebarHeight(),view=sidebarViewport();
        if(content<=view)return null;
        return new int[]{sidebarX+sidebarWidth-8,GRID_TOP+2,Math.max(14,view*view/content),view,content};
    }

    /** Put the thumb's top at {@code thumbY}, converting pixels of thumb travel to rows. */
    private void dragScrollTo(int thumbY){
        int[] bar=scrollbar();
        if(bar==null)return;
        sidebarScroll=scrollAt(thumbY,bar[1],bar[2],bar[3],bar[4]);
    }

    /** Scroll offset that puts the thumb's top at {@code thumbY}; the drag and the draw agree. */
    static int scrollAt(int thumbY,int top,int thumb,int view,int content){
        int travel=view-thumb,range=content-view;
        if(travel<=0||range<=0)return 0;
        return clampScroll((thumbY-top)*range/travel,content,view);
    }

    private String chipLabel(int id,int meta){
        if(id>=300){
            List<Integer> values=teamValuesCached();
            return meta<values.size()?teamLabel(values.get(meta)):"All";
        }
        if(id>=200){
            List<String> values=variantValues();
            return meta<values.size()?filterLabel(values.get(meta)):"All";
        }
        if(id>=100){
            List<String> values=modeValues();
            return meta==0||meta>=values.size()?"All":filterLabel(values.get(meta));
        }
        if(id==6)return "All maps";
        if(id==7)return "Community";
        if(id==8)return "Public";
        if(id==10)return "★ Favorites";
        return "Bundled";
    }

    private boolean chipActive(int id,int meta){
        if(id>=300)return teamsFilter==meta;
        if(id>=200)return variantFilter==meta;
        if(id>=100)return mode==meta;
        if(id==6)return source==0;
        if(id==7)return source==1;
        if(id==8)return source==2;
        if(id==10)return favoritesOnly;
        return bundledOnly;
    }
}

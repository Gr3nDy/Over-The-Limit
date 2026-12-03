package otl.client;

import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;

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
    private List<Integer> teamCache;
    private boolean teamCacheReady;
    private int sidebarX,sidebarWidth,sidebarTop,sidebarBottom,gameScroll,variantScroll,variantTop,teamScroll,teamTop;
    private final List<int[]> chipBoxes=new ArrayList<>();
    private final List<Object[]> sectionLabels=new ArrayList<>();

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

    static int gameScroll(int scroll,int values,int visible){
        if(values<=visible)return 0;
        return Math.max(0,Math.min(scroll,values-visible));
    }

    private int[] sectionRows(){
        int fixed=SIDEBAR_SECTION*5+SIDEBAR_STEP*5+24;
        int rows=Math.max(6,(sidebarBottom-sidebarTop-fixed)/SIDEBAR_STEP);
        int games=Math.max(2,rows*4/9),variants=Math.max(2,rows*3/9);
        int teams=rows-games-variants;
        while(teams<2&&variants>2){variants--;teams++;}
        while(teams<2&&games>2){games--;teams++;}
        return new int[]{games,variants,teams};
    }

    private int visibleGames(){
        return Math.max(1,Math.min(modeValues().size(),sectionRows()[0]));
    }

    private int visibleVariants(){
        return Math.max(1,Math.min(variantValues().size(),sectionRows()[1]));
    }

    private int visibleTeams(){
        return Math.max(1,Math.min(teamValuesCached().size(),sectionRows()[2]));
    }

    private void layoutSidebar(){
        chipBoxes.clear();sectionLabels.clear();
        sidebarWidth=sidebarWidth();
        sidebarX=width-sidebarWidth-12;
        sidebarTop=GRID_TOP+6;
        sidebarBottom=height-48;
        List<String> values=modeValues();
        if(mode>=values.size())mode=0;
        int visible=visibleGames();
        gameScroll=gameScroll(gameScroll,values.size(),visible);
        int y=sidebarTop;
        section("Repository",y);
        y+=SIDEBAR_SECTION;
        for(int id=6;id<=8;id++){row(y,id,0);y+=SIDEBAR_STEP;}
        y+=6;
        section("Games",y);
        y+=SIDEBAR_SECTION;
        for(int i=gameScroll;i<Math.min(values.size(),gameScroll+visible);i++){row(y,i+100,i);y+=SIDEBAR_STEP;}
        y+=6;
        section("Variants",y);
        y+=SIDEBAR_SECTION;
        List<String> variants=variantValues();
        if(variantFilter>=variants.size())variantFilter=0;
        int shownVariants=visibleVariants();
        variantScroll=gameScroll(variantScroll,variants.size(),shownVariants);
        variantTop=y;
        for(int i=variantScroll;i<Math.min(variants.size(),variantScroll+shownVariants);i++){row(y,200+i,i);y+=SIDEBAR_STEP;}
        y+=6;
        section("Teams",y);
        y+=SIDEBAR_SECTION;
        List<Integer> teams=teamValuesCached();
        if(teamsFilter>=teams.size())teamsFilter=0;
        int shownTeams=visibleTeams();
        teamScroll=gameScroll(teamScroll,teams.size(),shownTeams);
        teamTop=y;
        for(int i=teamScroll;i<Math.min(teams.size(),teamScroll+shownTeams);i++){row(y,300+i,i);y+=SIDEBAR_STEP;}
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
            if(!selected.isEmpty()&&!modeOf(dir).equals(selected))continue;
            if(!variantFilterMatches(variantOf(dir),variant))continue;
            if(!teamFilterMatches(MapPreview.teams(dir),teams))continue;
            if(bundledOnly&&!MapPreview.bundled(dir))continue;
            if(favoritesOnly&&!UtilitySettings.mapFavorites.contains(UtilitySettings.favoriteKey(p)))continue;
            String bundled=MapPreview.bundledDir(dir);
            if(bundled!=null&&!emitted.add(bundled))continue;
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

    /** All gamemode folders, with "All" first, from bundled maps and the loaded catalog. */
    static List<String> modeValues(List<String> catalog){
        Set<String> values=new TreeSet<>();
        values.add("");
        for(String p:MapPreviewIndex.PATHS){
            String mode=modeOf(p);
            if(!mode.isEmpty())values.add(mode);
        }
        if(catalog!=null)for(String dir:catalog){
            String mode=modeOf(dir);
            if(!mode.isEmpty())values.add(mode);
        }
        return new ArrayList<>(values);
    }

    private static String modeOf(String path){
        String dir=path;
        if(dir.endsWith("/map.png")||dir.endsWith("/map.xml"))dir=dir.substring(0,dir.length()-8);
        for(String prefix:MapRemote.SOURCES)if(dir.startsWith(prefix+"/")){dir=dir.substring(prefix.length()+1);break;}
        int slash=dir.indexOf('/');
        return (slash<0?dir:dir.substring(0,slash)).toLowerCase(Locale.ROOT);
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

    /** All, then base maps, then every seasonal variant present in the bundle or the catalog. */
    static List<String> variantValues(List<String> catalog){
        Set<String> values=new TreeSet<>();
        for(String p:MapPreviewIndex.PATHS){String v=variantOf(p);if(!v.isEmpty())values.add(v);}
        if(catalog!=null)for(String dir:catalog){String v=variantOf(dir);if(!v.isEmpty())values.add(v);}
        List<String> out=new ArrayList<>();
        out.add("");out.add("default");out.addAll(values);
        return out;
    }

    private List<String> variantValues(){
        if(variantsVersion!=MapRemote.catalog||catalogVariants==null){
            catalogVariants=variantValues(MapRemote.catalog);
            variantsVersion=MapRemote.catalog;
            if(variantFilter>=catalogVariants.size())variantFilter=0;
        }
        return catalogVariants;
    }

    static String filterLabel(String value){
        if(value.isEmpty())return "All";
        if("default".equals(value))return "Base map";
        return value.replace('_',' ').toUpperCase(Locale.ROOT);
    }

    /** -1 any, 0 free-for-all, otherwise the exact team count. Unknown maps never match a team filter. */
    static boolean teamFilterMatches(int teams,int filter){
        return filter<0||teams==filter;
    }

    /** Any, free-for-all, then every team count present in the bundle, most common first. */
    static List<Integer> teamValues(){
        Map<Integer,Integer> counts=new HashMap<>();
        for(String p:MapPreviewIndex.PATHS){
            if(!p.endsWith("/map.png"))continue;
            int n=MapPreview.teams(p);
            if(n>=0)counts.put(n,counts.getOrDefault(n,0)+1);
        }
        List<Integer> sizes=new ArrayList<>(counts.keySet());
        sizes.remove(Integer.valueOf(0));
        Collections.sort(sizes,(a,b)->counts.get(b).equals(counts.get(a))?a-b:counts.get(b)-counts.get(a));
        List<Integer> out=new ArrayList<>();
        out.add(-1);
        out.add(0);
        out.addAll(sizes);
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
            int wheelStep=(wheel>0?-1:1);
            if(teamTop>0&&my>=teamTop){
                teamScroll=gameScroll(teamScroll+wheelStep,teamValuesCached().size(),visibleTeams());
            }else if(variantTop>0&&my>=variantTop){
                variantScroll=gameScroll(variantScroll+wheelStep,variantValues().size(),visibleVariants());
            }else{
                gameScroll=gameScroll(gameScroll+wheelStep,modeValues().size(),visibleGames());
            }
            return;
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
        for(int[] box:chipBoxes)if(BedrockUi.hit(mx,my,box[0],box[1],box[2],box[3])){applyChip(box[4]);return;}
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
        for(Object[] section:sectionLabels){
            String label=(String)section[0];
            int sx=(Integer)section[1],sy=(Integer)section[2];
            drawString(fontRendererObj,label,sx,sy+1,BedrockUi.MUTED);
            drawRect(sx,sy+12,sx+sidebarWidth-8,sy+13,BedrockUi.EDGE);
        }
        for(int[] box:chipBoxes)BedrockUi.chip(fontRendererObj,box[0],box[1],box[2],box[3],
            chipLabel(box[4],box[5]),chipActive(box[4],box[5]),BedrockUi.hit(mx,my,box[0],box[1],box[2],box[3]));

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

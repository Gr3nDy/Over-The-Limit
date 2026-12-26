package otl.client;

import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/**
 * /stats [player]: the player's full body on the left, their oc.tc overall stats on the right.
 * The fetch runs on a daemon thread; the screen just polls the volatile result while drawing.
 */
final class PlayerStatsScreen extends GuiScreen {
    private static final ResourceLocation STEVE=new ResourceLocation("textures/entity/steve.png");
    private final String queried;
    private final net.minecraft.client.gui.GuiScreen parent;
    private int[] backBox;
    private volatile PlayerStats.Stats stats;
    private volatile PlayerStats.Skin skinData;
    private volatile java.util.List<PlayerStats.Skin> history=Collections.emptyList();
    private volatile java.util.List<PlayerStats.NameEntry> nameHistory=Collections.emptyList();
    private volatile boolean nameHistoryLoaded;
    private volatile java.util.List<PlayerStats.MatchEntry> matchHistory=Collections.emptyList();
    private volatile boolean matchesLoaded;
    private ResourceLocation blackSkin;
    private volatile String error;
    private boolean started;
    private GuiTextField search;
    private int serviceIdx,seriesIdx,formatIdx;
    private int openMenu=-1,menuScroll,filterRequest;
    private final int[][] selBoxes=new int[3][4];
    private final java.util.List<int[]> menuRows=new java.util.ArrayList<>();
    private final List<Object[]> suggestionBoxes=new ArrayList<>();
    private final List<Object[]> historyBoxes=new ArrayList<>();
    private final List<Object[]> friendBoxes=new ArrayList<>();
    private final List<Object[]> historyGridBoxes=new ArrayList<>();
    private final List<Object[]> friendGridBoxes=new ArrayList<>();
    private final List<int[]> nameBoxes=new ArrayList<>();
    private int namePage;
    private int[] namePrevBox,nameNextBox;
    private int friendPage;
    private int[] friendPrevBox,friendNextBox;
    private final List<Object[]> trophyTileBoxes=new ArrayList<>();
    private final List<Object[]> matchOverlayBoxes=new ArrayList<>();
    private int[] rankCardBox,trophyCardBox,matchStripBox,matchMoreBox;
    private int trophyPage,matchPage,matchesPage;
    private int[] trophyPrevBox,trophyNextBox,matchPrevBox,matchNextBox,matchesPrevBox,matchesNextBox;
    private static final int OVERLAY_MATCHES=5;
    private volatile java.util.Map<String,PlayerStats.Skin> friendSkins=new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<PlayerStats.Skin,ResourceLocation> skinTextures=new java.util.IdentityHashMap<>();
    private final java.util.Map<String,ResourceLocation> imageTextures=new java.util.HashMap<>();
    private static final java.util.Map<String,java.awt.image.BufferedImage> IMAGE_CACHE=
        new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Set<String> IMAGE_TRIED=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private int selectedSkinIndex,textureCounter;
    private boolean historyOpen,friendsOpen,namesOpen,rankOpen,trophiesOpen,matchesOpen,rotatingModel;
    private int rotX,rotY;
    private float modelYaw=20,modelPitch=-8;
    private long downloadUntil;
    private String downloadMessage="",downloadPath="";
    private EntityPlayer preview;
    private boolean realPreview;
    private static final int LEFT_W=132;
    private static final int OPAQUE_PANEL=(BedrockTokens.SURFACE_PANEL&0xFFFFFF)|0xFF000000;

    /** 8x8 pixel icons drawn straight to screen, matching the site's stat and trophy glyphs. */
    private static final java.util.Map<String,String[]> ICONS=new java.util.HashMap<>();
    private static void icon(String name,String... rows){ICONS.put(name,rows);}
    static{
        icon("star","...##...","...##...","########",".######.","..####..",".##..##.","##....##","........");
        icon("trophy","########","#.####.#","#.####.#",".######.","..####..","...##...","...##...","..####..");
        icon("calendar","########","#......#","########","#.#..#.#","#.#..#.#","#......#","########","........");
        icon("gamepad","........",".######.","########","##.##.##","########",".##..##.","........","........");
        icon("numbers","..##.##.","..##.##.","########","..##.##.","########","..##.##.","..##.##.","........");
        icon("military_tech","..####..",".#....#.",".#....#.","..####..","...##...","..####..",".##..##.",".#....#.");
        icon("videogame_asset_off",".######.","#.#.#..#","########","#..#.#.#","########",".######.","........","........");
        icon("equalizer","......##","......##","...##.##","...##.##","##.##.##","##.##.##","##.##.##","........");
        icon("balance","...#....","..###...",".#####..","#..#..#.","...#....","...#....","..###...","........");
        icon("apps","###..###","###..###","###..###","........","###..###","###..###","###..###","........");
        icon("cube","..####..",".#....#.","#......#","#......#","#......#",".#....#.","..####..","........");
        icon("hand","..##....","..##....","..##....","..###...",".####...","####....",".###....","........");
        icon("flag","##......","######..","#######.","######..","##......","##......","##......","........");
        icon("volcano","#..#..#.",".#.#.#..","..###...","..###...",".#####..","#######.","##.#.##.","........");
        icon("grid_view","########","#..##..#","#..##..#","########","#..##..#","#..##..#","########","........");
        icon("kabaddi","#......#",".#....#.","..#..#..","...##...","...##...","..#..#..",".#....#.","#......#");
        icon("sword",".......#","......##",".....##.","....##..","..###...",".###....","##......","#.......");
        icon("person_off","..####..",".#....#.","#..##..#","#.####.#",".#....#.","..####..","........","........");
        icon("person","..####..","..####..","..####..","........",".######.","########","########","........");
        icon("people",".##..##.",".##..##.","........","###..###","########","########","........","........");
        icon("bar_chart","#.......","#....##.","#....##.","#.##.##.","#.##.##.","#.##.##.","########","........");
        icon("heart",".##..##.","########","########","########",".######.","..####..","...##...","........");
        icon("heart_outline",".##..##.","#..##..#","#.####.#","#.####.#",".#....#.","..#..#..","...##...","........");
        icon("heart_broken",".##..##.","########","###..###","###..###",".##..##.","..#..#..","..#.#...","...#....");
        icon("heart_broken_outline",".##..##.","#..##..#","#.#..#.#","#.#..#.#",".#....#.","..#..#..","..#.#...","...#....");
        icon("arrow","........","...#....","....#...","#######.","#######.","....#...","...#....","........");
        icon("target","...##...","..####..",".##..##.","##.##.##","##.##.##",".##..##.","..####..","...##...");
        icon("percent","##....#.","##...#..","....#...","...#....","..#.....",".#....##","#.....##","........");
        icon("water_drop","...##...","...##...","..####..",".######.",".######.","##.##.##",".######.","..####..");
        icon("drops","..#..#..",".###.##.","#####.##","#####.##",".###.##.","..#..#..","........","........");
        icon("chevron_left","....#...","...#....","..#.....",".#......",".#......","..#.....","...#....","....#...");
        icon("chevron_right","...#....","....#...",".....#..","......#.","......#.",".....#..","....#...","...#....");
        icon("chevron_down","........","........",".######.","..####..","...##...","........","........","........");
        icon("chevron_up","........","........","...##...","..####..",".######.","........","........","........");
        icon("info","..####..",".#....#.","#..#...#","#..#...#","#..#...#","#..##..#",".#....#.","..####..");
        icon("list","........","##.#####","##.#####","........","##.#####","##.#####","........","........");
    }

    PlayerStatsScreen(String queried){this(queried,null);}
    PlayerStatsScreen(String queried,net.minecraft.client.gui.GuiScreen parent){this.queried=queried;this.parent=parent;}

    /** Returns to the screen this stats page was opened from; absent on the first page. */
    private void back(){
        if(parent!=null)mc.displayGuiScreen(parent);
    }

    private int panelW(){return Math.min(width-16,480);}
    private int panelH(){return Math.min(height-8,260);}
    private int panelX(){return (width-panelW())/2;}
    private int panelY(){return (height-panelH())/2;}
    private int topY(){return panelY()+24;}
    private int feetLimit(){return historyY()-44;}
    private int historyY(){return panelY()+panelH()-46;}
    private int downloadX(){return panelX()+5;}
    private int downloadY(){return topY();}
    private static final int DOWNLOAD_SIZE=14;

    public void initGui(){
        int px=panelX(),pw=panelW(),py=panelY();
        String text=search==null?"":search.getText();
        search=new GuiTextField(0,fontRendererObj,px+pw-120,py+4,112,14);
        search.setMaxStringLength(16);
        search.setText(text);
        if(started)return;
        started=true;
        Thread worker=new Thread(()->{
            try{
                PlayerStats.Stats loaded=PlayerStats.fetch(queried);
                stats=loaded;
                PlayerStats.Skin skin=null;
                if(loaded!=null&&loaded.uuid!=null)skin=PlayerStats.fetchSkin(loaded.uuid,loaded.name!=null?loaded.name:queried);
                skinData=skin;
                if(loaded!=null){
                    String owner=loaded.uuid!=null?loaded.uuid.toString():(loaded.name!=null?loaded.name:queried);
                    java.util.List<PlayerStats.Skin> local=PlayerStats.rememberSkin(owner,skin);
                    history=PlayerStats.mergeSkinHistory(skin,Collections.<PlayerStats.Skin>emptyList(),local);
                    startFriendSkins(loaded);
                    startRankImages(loaded);
                    startMatchHistory(loaded);
                    java.util.List<PlayerStats.Skin> remote=PlayerStats.fetchSkinHistory(loaded.uuid,loaded.name!=null?loaded.name:queried);
                    if(!remote.isEmpty())history=PlayerStats.mergeSkinHistory(skin,remote,local);
                    nameHistory=PlayerStats.fetchNameHistory(loaded.uuid,loaded.name!=null?loaded.name:queried);
                    nameHistoryLoaded=true;
                }
            }
            catch(Exception e){error=e.getMessage()!=null?e.getMessage():"Could not load stats";}
        },"OTL Player Stats");
        worker.setDaemon(true);
        worker.start();
    }

    private void startFriendSkins(PlayerStats.Stats loaded){
        final java.util.List<PlayerStats.Friend> friends=new ArrayList<>(loaded.friends);
        Thread worker=new Thread(()->{
            for(PlayerStats.Friend friend:friends){
                if(friend.uuid==null)continue;
                String key=friend.name.toLowerCase(Locale.ROOT);
                if(friendSkins.containsKey(key))continue;
                PlayerStats.Skin skin=PlayerStats.fetchSkin(friend.uuid,friend.name);
                if(skin!=null)friendSkins.put(key,skin);
            }
        },"OTL Friend Skins");
        worker.setDaemon(true);
        worker.start();
    }

    private void startMatchHistory(PlayerStats.Stats loaded){
        final String query=loaded.name!=null?loaded.name:queried;
        Thread worker=new Thread(()->{
            matchHistory=PlayerStats.fetchMatches(query);
            matchesLoaded=true;
            prefetchMatchImages(matchHistory);
        },"OTL Match History");
        worker.setDaemon(true);
        worker.start();
    }

    private static String rankOf(PlayerStats.Stats source,int seriesId){
        if(source!=null)for(PlayerStats.RankEntry entry:source.rankings)
            if(entry.seriesId==seriesId)return entry.rank==null?"unranked":entry.rank;
        return "unranked";
    }

    private void startRankImages(final PlayerStats.Stats loaded){
        Thread worker=new Thread(()->{
            java.util.Set<String> urls=new java.util.LinkedHashSet<>();
            urls.add(PlayerStats.rankImageUrl("unranked"));
            for(PlayerStats.SeriesOption option:loaded.seriesList){
                if(!option.active||option.service==null||!"RANKED".equalsIgnoreCase(option.service))continue;
                if(option.formats.isEmpty())urls.add(PlayerStats.rankImageUrl(rankOf(loaded,option.id)));
                else for(String format:option.formats){
                    int id=option.formatIds.containsKey(format)?option.formatIds.get(format):option.id;
                    urls.add(PlayerStats.rankImageUrl(rankOf(loaded,id)));
                }
            }
            for(String url:urls)loadImage(url);
        },"OTL Rank Images");
        worker.setDaemon(true);
        worker.start();
    }

    static void loadImage(String url){
        if(url==null||!IMAGE_TRIED.add(url))return;
        java.awt.image.BufferedImage image=PlayerStats.fetchImage(url);
        if(image!=null)IMAGE_CACHE.put(url,image);
        else IMAGE_TRIED.remove(url);
    }

    static boolean hasImage(String url){return url!=null&&IMAGE_CACHE.containsKey(url);}

    /** Full map banners for the match page; thumbnails only for the first few cards. */
    private static void prefetchMatchImages(java.util.List<PlayerStats.MatchEntry> matches){
        if(matches==null)return;
        for(int i=0;i<Math.min(10,matches.size());i++){
            PlayerStats.MatchEntry match=matches.get(i);
            String thumb=match.thumbnailUrl();
            if(thumb!=null){
                loadImage(thumb);
                if(!IMAGE_CACHE.containsKey(thumb))loadImage(match.imageUrl());
            }else loadImage(match.imageUrl());
        }
    }

    /** Fetches the current card's thumbnail in the background when the player scrolls past the prefetch. */
    private void ensureMatchThumb(){
        List<PlayerStats.MatchEntry> list=matchHistory;
        if(list==null||list.isEmpty())return;
        PlayerStats.MatchEntry match=list.get(Math.max(0,Math.min(matchPage,list.size()-1)));
        String url=match.thumbnailUrl();
        if(url==null||IMAGE_CACHE.containsKey(url)||IMAGE_TRIED.contains(url))return;
        Thread worker=new Thread(()->{loadImage(url);if(!IMAGE_CACHE.containsKey(url))loadImage(match.imageUrl());},"OTL Match Image");
        worker.setDaemon(true);
        worker.start();
    }

    private PlayerStats.Skin selectedSkin(){
        java.util.List<PlayerStats.Skin> list=history;
        if(list!=null&&!list.isEmpty())
            return list.get(Math.max(0,Math.min(list.size()-1,selectedSkinIndex)));
        return skinData;
    }

    @Override public boolean doesGuiPauseGame(){return false;}

    public void drawScreen(int mx,int my,float f){
        nameBoxes.clear();
        rankCardBox=null;trophyCardBox=null;trophyTileBoxes.clear();
        matchStripBox=null;matchPrevBox=null;matchNextBox=null;
        if(rotatingModel){
            if(Mouse.isButtonDown(0)){
                modelYaw+=(mx-rotX)*2f;
                modelPitch=Math.max(-45f,Math.min(45f,modelPitch+(my-rotY)*2f));
                rotX=mx;rotY=my;
            }else rotatingModel=false;
        }
        drawRect(0,0,width,height,0x80101010);
        int pw=panelW(),ph=panelH(),px=panelX(),py=panelY();
        BedrockUi.rounded(px,py,pw,ph,4,BedrockUi.PANEL);
        BedrockUi.outline(px,py,pw,ph,BedrockUi.EDGE);
        String title=stats!=null&&stats.name!=null?stats.name:queried;
        PlayerStats.Skin shownSkin=selectedSkin();
        backBox=null;
        int headX=px+8;
        if(parent!=null){
            backBox=new int[]{px+6,py+3,14,14};
            boolean backHot=BedrockUi.hit(mx,my,backBox[0],backBox[1],backBox[2],backBox[3]);
            BedrockUi.rounded(backBox[0],backBox[1],14,14,3,backHot?0xFF2C3444:BedrockUi.SLOT);
            BedrockUi.outline(backBox[0],backBox[1],14,14,backHot?BedrockUi.ACCENT:BedrockUi.EDGE);
            drawIcon("chevron_left",backBox[0]+3,backBox[1]+3,backHot?BedrockUi.ACCENT:BedrockUi.TEXT);
            headX=px+24;
        }
        if(shownSkin!=null&&shownSkin.image!=null)drawSkinHead(shownSkin.image,headX,py+3);
        else KillFeed.head(title,headX,py+3,1f);
        drawClickableName(title,headX+18,py+7,mx,my,false);
        if(stats!=null){
            int badgeX=headX+18+fontRendererObj.getStringWidth(title)+6;
            int limit=search==null?px+pw-8:search.xPosition-4;
            for(PlayerStats.RankBadge badge:stats.badges){
                int w=fontRendererObj.getStringWidth(badge.label)+8;
                if(badgeX+w>limit)break;
                BedrockUi.rounded(badgeX,py+4,w,11,3,badge.background);
                drawString(fontRendererObj,badge.label,badgeX+4,py+5,badge.text);
                badgeX+=w+4;
            }
        }
        drawRect(px+8,py+20,px+pw-8,py+21,BedrockUi.EDGE);
        if(stats!=null&&stats.online){
            int cxp=headX+14,cyp=py+17;
            for(int dy=-4;dy<=4;dy++)for(int dx=-4;dx<=4;dx++){
                int d=dx*dx+dy*dy;
                if(d<=9)drawRect(cxp+dx,cyp+dy,cxp+dx+1,cyp+dy+1,0xFF43B02A);
                else if(d<=16)drawRect(cxp+dx,cyp+dy,cxp+dx+1,cyp+dy+1,0xFFE8E8E8);
            }
        }

        int leftW=LEFT_W;
        int topY=topY();
        int stackAreaTop=topY+DOWNLOAD_SIZE+4;
        int available=Math.max(60,historyY()-2-stackAreaTop);
        int scale=Math.max(20,Math.min(62,(available-64)*5/9));
        // Model, name, level and account dates sit as one vertically centred stack below the download icon.
        int modelH=scale*9/5;
        int stackH=modelH+42;
        int stackTop=stackAreaTop+Math.max(0,(available-stackH)/2);
        int feetY=stackTop+modelH;
        EntityPlayer model=model();
        if(model!=null)drawModel(model,px+leftW/2,feetY,scale);
        drawClickableName(trim(title,leftW-6),px+leftW/2,feetY+4,mx,my,true);
        if(stats!=null&&stats.level>0)
            drawCenteredString(fontRendererObj,"\u00a77Level \u00a7f"+stats.level,px+leftW/2,feetY+14,BedrockUi.MUTED);
        else if(stats!=null)
            drawCenteredString(fontRendererObj,stats.online?"\u00a7aOnline":"\u00a77Offline",px+leftW/2,feetY+14,BedrockUi.MUTED);
        if(stats!=null){
            if(stats.created!=null)
                drawFitted(fontRendererObj,"First join: "+stats.created,px+leftW/2,feetY+24,leftW-8,BedrockUi.MUTED,true);
            String last=stats.online?"Now on "+stats.server
                :stats.lastSeen!=null?"Last seen: "+stats.lastSeen:"Offline";
            drawFitted(fontRendererObj,last,px+leftW/2,feetY+34,leftW-8,BedrockUi.MUTED,true);
        }
        drawHistory(px,mx,my);
        drawDownload(mx,my);

        int rx=px+leftW+8,rw=pw-leftW-16,ry=py+24;
        if(error!=null){
            drawString(fontRendererObj,"\u00a7c"+error,rx,ry+8,BedrockUi.TEXT);
            drawString(fontRendererObj,"\u00a77Press Esc to close.",rx,ry+20,BedrockUi.MUTED);
        }else if(stats==null){
            drawString(fontRendererObj,"Loading stats from oc.tc...",rx,ry+8,BedrockUi.MUTED);
        }else{
            drawSelectors(rx,ry,rw,mx,my);
            drawCards(mx,my,rx,ry+16,rw);
            // Website-style full-width grid: three cells per row, groups stacked as on the site.
            int y=drawStatGroup(rx,ry+51,rw,"gamepad","Matches",
                new String[]{"gamepad","numbers","military_tech","videogame_asset_off","equalizer","balance"},
                "Played",num(stats.matches),"Streak",num(stats.winstreak),"Wins",num(stats.wins),
                "Losses",num(stats.losses()),"W/L",ratio(stats.wins,stats.losses()),"Ties",num(stats.ties));
            y=drawStatGroup(rx,y,rw,"apps","Objectives",
                new String[]{"cube","hand","flag","flag","volcano","grid_view"},
                "Wools",num(stats.wools),"Touched",num(stats.woolsTouched),"Flags",num(stats.flags),
                "Picked",num(stats.flagsPicked),"Cores",num(stats.cores),"Monuments",num(stats.monuments));
            y=drawStatGroup(rx,y,rw,"kabaddi","PvP",
                new String[]{"sword","person_off","bar_chart","heart","heart_outline","heart_broken","heart_broken_outline",
                    "arrow","target","percent"},
                "Kills",num(stats.kills),"Deaths",num(stats.deaths),"K/D",ratio(stats.kills,stats.deaths),
                "Avg Dmg",oneDecimal(stats.damageDealt),"Bow Dmg",oneDecimal(stats.damageDealtBow),
                "Avg Recv",oneDecimal(stats.damageReceived),"Bow Recv",oneDecimal(stats.damageReceivedBow),
                "Shots",num(stats.arrowsShot),"Hits",num(stats.arrowsHit),"Accuracy",accuracy());
            y=drawStatGroup(rx,y,rw,"water_drop","Raindrops",
                new String[]{"water_drop","drops"},
                "Season",num(stats.raindropsSeason),"Total",num(stats.raindropsLifetime));
            drawMatchStrip(mx,my,rx,ry+187,rw);
            drawFriendsRow(mx,my,rx,py+ph-20,rw);
        }
        if(search!=null){
            search.drawTextBox();
            if(search.getText().isEmpty()&&!search.isFocused())drawSearchHint();
            drawSuggestions(mx,my);
            drawMenu(mx,my);
        }
        if(historyOpen)drawHistoryOverlay(mx,my);
        if(friendsOpen)drawFriendsOverlay(mx,my);
        if(namesOpen)drawNameHistoryOverlay(mx,my);
        if(rankOpen)drawRankOverlay();
        if(trophiesOpen)drawTrophiesOverlay(mx,my);
        if(matchesOpen)drawMatchesOverlay(mx,my);
        List<String> tip=null;
        if(historyOpen){
            Object[] hit=hitBox(historyGridBoxes,mx,my);
            if(hit!=null)tip=Collections.singletonList("Click to preview this skin");
        }else if(friendsOpen){
            Object[] hit=hitBox(friendGridBoxes,mx,my);
            if(hit!=null)tip=Collections.singletonList("Open "+hit[4]+"'s stats");
        }else if(matchesOpen){
            Object[] hit=hitBox(matchOverlayBoxes,mx,my);
            if(hit!=null)tip=Collections.singletonList("Click to view match details");
        }else if(!namesOpen&&!rankOpen&&!trophiesOpen){
            Object[] hit=hitBox(historyBoxes,mx,my);
            Object[] trophyHit=hitBox(trophyTileBoxes,mx,my);
            if(backBox!=null&&BedrockUi.hit(mx,my,backBox[0],backBox[1],backBox[2],backBox[3])){
                tip=Collections.singletonList("Back");
            }else if(nameHovered(mx,my)){
                tip=Collections.singletonList("Click to view name history");
            }else if(trophyHit!=null&&stats!=null){
                int index=(Integer)trophyHit[4];
                if(index<0)tip=Collections.singletonList("Show all "+stats.trophies.size()+" trophies");
                else{
                    PlayerStats.Trophy trophy=stats.trophies.get(index);
                    List<String> lines=new ArrayList<>();
                    lines.add(trophy.title+(trophy.count>1?" x"+trophy.count:""));
                    if(trophy.description!=null&&!trophy.description.isEmpty())lines.add(trophy.description);
                    lines.add("Click to open trophies");
                    tip=lines;
                }
            }else if(rankCardBox!=null&&BedrockUi.hit(mx,my,rankCardBox[0],rankCardBox[1],rankCardBox[2],rankCardBox[3])){
                tip=Collections.singletonList("Click to view active rank");
            }else if(trophyCardBox!=null&&BedrockUi.hit(mx,my,trophyCardBox[0],trophyCardBox[1],trophyCardBox[2],trophyCardBox[3])){
                tip=Collections.singletonList("Click to view trophies");
            }else if(matchMoreBox!=null&&BedrockUi.hit(mx,my,matchMoreBox[0],matchMoreBox[1],matchMoreBox[2],matchMoreBox[3])){
                tip=Collections.singletonList("Show all matches");
            }else if(matchPrevBox!=null&&BedrockUi.hit(mx,my,matchPrevBox[0],matchPrevBox[1],matchPrevBox[2],matchPrevBox[3])){
                tip=Collections.singletonList("Previous match");
            }else if(matchNextBox!=null&&BedrockUi.hit(mx,my,matchNextBox[0],matchNextBox[1],matchNextBox[2],matchNextBox[3])){
                tip=Collections.singletonList("Next match");
            }else if(matchStripBox!=null&&BedrockUi.hit(mx,my,matchStripBox[0],matchStripBox[1],matchStripBox[2],matchStripBox[3])){
                tip=new ArrayList<>();
                tip.add("Match History "+(matchPage+1)+" / "+matchHistory.size());
                if(!matchHistory.isEmpty())tip.add("Click to view match details");
            }else if(hit!=null){
                int index=(Integer)hit[4];
                tip=Collections.singletonList(index<0?"Show all "+(history.size()-3)+" skins":"Click to preview this skin");
            }else if(BedrockUi.hit(mx,my,downloadX(),downloadY(),DOWNLOAD_SIZE,DOWNLOAD_SIZE)){
                tip=Collections.singletonList(System.currentTimeMillis()<downloadUntil&&!downloadPath.isEmpty()?"Last saved to "+downloadPath:"Download this skin");
            }else{
                Object[] friend=hitBox(friendBoxes,mx,my);
                if(friend!=null)tip=Collections.singletonList(friend[4] instanceof Integer?"Show all friends":"Open "+friend[4]+"'s stats");
            }
        }
        super.drawScreen(mx,my,f);
        if(tip!=null)drawHoveringText(tip,mx,my);
    }

    private void drawHistory(int px,int mx,int my){
        historyBoxes.clear();
        java.util.List<PlayerStats.Skin> list=history;
        if(list==null||list.isEmpty())return;
        int shown=Math.min(3,list.size());
        boolean more=list.size()>3;
        int total=shown+(more?1:0),size=16,gap=4;
        int startX=px+(LEFT_W-(total*size+(total-1)*gap))/2,y=historyY();
        int selected=Math.max(0,Math.min(list.size()-1,selectedSkinIndex));
        for(int i=0;i<shown;i++){
            int x=startX+i*(size+gap);
            drawSkinHead(list.get(i).image,x,y);
            if(i==selected)BedrockUi.outline(x-1,y-1,size+2,size+2,BedrockUi.ACCENT);
            else if(BedrockUi.hit(mx,my,x,y,size,size))BedrockUi.outline(x-1,y-1,size+2,size+2,BedrockUi.EDGE);
            historyBoxes.add(new Object[]{x,y,size,size,i});
        }
        if(more){
            int x=startX+shown*(size+gap);
            drawRect(x,y,x+size,y+size,0xFF000000);
            drawCenteredString(fontRendererObj,String.valueOf(list.size()-3),x+size/2,y+4,0xFFFFFFFF);
            if(BedrockUi.hit(mx,my,x,y,size,size))BedrockUi.outline(x-1,y-1,size+2,size+2,BedrockUi.ACCENT);
            historyBoxes.add(new Object[]{x,y,size,size,-1});
        }
    }

    /** Both player-name labels open the name history; hover highlights the text. */
    private void drawClickableName(String text,int x,int y,int mx,int my,boolean centered){
        int w=fontRendererObj.getStringWidth(text);
        int left=centered?x-w/2:x;
        boolean hot=stats!=null&&BedrockUi.hit(mx,my,left,y,w,8);
        drawString(fontRendererObj,text,left,y,hot?BedrockUi.ACCENT:BedrockUi.TEXT);
        if(stats!=null)nameBoxes.add(new int[]{left,y,w,8});
    }

    private boolean nameHovered(int mx,int my){
        for(int[] box:nameBoxes)if(BedrockUi.hit(mx,my,box[0],box[1],box[2],box[3]))return true;
        return false;
    }

    private static String nameDate(PlayerStats.NameEntry entry){
        return entry.changedAt!=null&&entry.changedAt.length()>=10?entry.changedAt.substring(0,10):"Original";
    }

    private void drawNameHistoryOverlay(int mx,int my){
        namePrevBox=null;
        nameNextBox=null;
        java.util.List<PlayerStats.NameEntry> list=nameHistory;
        if(list.isEmpty()){
            int w=176,h=50,x=(width-w)/2,y=(height-h)/2;
            BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
            BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
            drawString(fontRendererObj,"Name history",x+8,y+6,BedrockUi.TEXT);
            drawString(fontRendererObj,nameHistoryLoaded?"No previous names found.":"Loading name history...",x+8,y+22,BedrockUi.MUTED);
            return;
        }
        int perPage=8,pages=(list.size()+perPage-1)/perPage;
        namePage=Math.max(0,Math.min(namePage,pages-1));
        int rows=Math.min(perPage,list.size());
        int cellW=Math.min(width-40,250),w=cellW+16;
        int footer=pages>1?18:0,h=30+rows*14+footer+6;
        int x=(width-w)/2,y=(height-h)/2;
        BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        drawString(fontRendererObj,"Name history",x+8,y+6,BedrockUi.TEXT);
        int start=namePage*perPage;
        for(int i=start;i<Math.min(list.size(),start+perPage);i++){
            PlayerStats.NameEntry entry=list.get(i);
            int cy=y+22+(i-start)*14;
            String date=nameDate(entry);
            int dateW=fontRendererObj.getStringWidth(date);
            drawString(fontRendererObj,trim(entry.name,Math.max(16,cellW-dateW-6)),x+8,cy,BedrockUi.TEXT);
            drawString(fontRendererObj,date,x+8+cellW-dateW,cy,BedrockUi.MUTED);
        }
        if(pages>1){
            int fy=y+h-17,bw=42,bh=12;
            drawCenteredString(fontRendererObj,"Page "+(namePage+1)+" / "+pages,x+w/2,fy+2,BedrockUi.MUTED);
            drawPageButton("Prev",x+8,fy,bw,bh,namePage>0,mx,my);
            if(namePage>0)namePrevBox=new int[]{x+8,fy,bw,bh};
            drawPageButton("Next",x+w-8-bw,fy,bw,bh,namePage<pages-1,mx,my);
            if(namePage<pages-1)nameNextBox=new int[]{x+w-8-bw,fy,bw,bh};
        }
    }

    private void drawPageButton(String label,int x,int y,int w,int h,boolean enabled,int mx,int my){
        boolean hot=enabled&&BedrockUi.hit(mx,my,x,y,w,h);
        BedrockUi.rounded(x,y,w,h,2,hot?BedrockUi.SLOT:BedrockUi.PANEL);
        BedrockUi.outline(x,y,w,h,hot?BedrockUi.ACCENT:BedrockUi.EDGE);
        drawCenteredString(fontRendererObj,label,x+w/2,y+(h-8)/2,enabled?(hot?BedrockUi.ACCENT:BedrockUi.TEXT):BedrockUi.DIM);
    }

    /** Small download icon at the top-left of the left column, with a brief Saved!/Failed label. */
    private void drawDownload(int mx,int my){
        PlayerStats.Skin skin=selectedSkin();
        boolean ready=skin!=null&&skin.image!=null;
        int x=downloadX(),y=downloadY();
        boolean hot=ready&&BedrockUi.hit(mx,my,x,y,DOWNLOAD_SIZE,DOWNLOAD_SIZE);
        if(hot)BedrockUi.rounded(x,y,DOWNLOAD_SIZE,DOWNLOAD_SIZE,3,BedrockUi.SLOT);
        BedrockUi.outline(x,y,DOWNLOAD_SIZE,DOWNLOAD_SIZE,hot?BedrockUi.ACCENT:BedrockUi.EDGE);
        long now=System.currentTimeMillis();
        boolean justSaved=now<downloadUntil&&"Saved!".equals(downloadMessage);
        boolean justFailed=now<downloadUntil&&"Failed".equals(downloadMessage);
        int col=ready?(justSaved?0xFF62D26F:justFailed?0xFFFF5555:hot?BedrockUi.ACCENT:BedrockUi.TEXT):BedrockUi.DIM;
        int cx=x+DOWNLOAD_SIZE/2;
        drawRect(cx-1,y+3,cx+1,y+7,col);
        drawRect(cx-3,y+6,cx-2,y+7,col);drawRect(cx+2,y+6,cx+3,y+7,col);
        drawRect(cx-2,y+7,cx-1,y+8,col);drawRect(cx+1,y+7,cx+2,y+8,col);
        drawRect(cx,y+8,cx+1,y+10,col);
        drawRect(x+3,y+11,x+11,y+12,col);
        drawRect(x+3,y+10,x+4,y+11,col);drawRect(x+10,y+10,x+11,y+11,col);
    }

    private void drawFriendsRow(int mx,int my,int rx,int y,int rw){
        friendBoxes.clear();
        java.util.List<PlayerStats.Friend> friends=stats==null?null:stats.friends;
        if(friends==null||friends.isEmpty())return;
        int gap=2,size=16;
        int cap=5;
        boolean extra=friends.size()>cap;
        int shown=extra?cap:friends.size();
        int labelW=fontRendererObj.getStringWidth("Friends");
        int cells=shown+(extra?1:0);
        int totalW=labelW+6+cells*size+(cells-1)*gap;
        int startX=rx+Math.max(0,(rw-totalW)/2);
        drawString(fontRendererObj,"\u00a77Friends",startX,y+4,BedrockUi.MUTED);
        int headsX=startX+labelW+6;
        for(int i=0;i<shown;i++){
            PlayerStats.Friend friend=friends.get(i);
            int x=headsX+i*(size+gap);
            drawFriendHead(friend,x,y);
            if(BedrockUi.hit(mx,my,x,y,size,size))BedrockUi.outline(x-1,y-1,size+2,size+2,BedrockUi.ACCENT);
            friendBoxes.add(new Object[]{x,y,size,size,friend.name});
        }
        if(extra){
            int x=headsX+shown*(size+gap);
            drawRect(x,y,x+size,y+size,0xFF000000);
            drawCenteredString(fontRendererObj,String.valueOf(friends.size()-shown),x+size/2,y+4,0xFFFFFFFF);
            if(BedrockUi.hit(mx,my,x,y,size,size))BedrockUi.outline(x-1,y-1,size+2,size+2,BedrockUi.ACCENT);
            friendBoxes.add(new Object[]{x,y,size,size,-1});
        }
    }

    private void drawFriendHead(PlayerStats.Friend friend,int x,int y){
        PlayerStats.Skin skin=friendSkins.get(friend.name.toLowerCase(Locale.ROOT));
        if(skin!=null&&skin.image!=null)drawSkinHead(skin.image,x,y);
        else drawRect(x,y,x+16,y+16,0xFF3A3A3A);
    }

    private void drawHistoryOverlay(int mx,int my){
        historyGridBoxes.clear();
        java.util.List<PlayerStats.Skin> list=history;
        if(list==null||list.isEmpty())return;
        int cols=6,rows=(list.size()+cols-1)/cols;
        int w=Math.min(width-24,cols*24+16),h=30+rows*24;
        int x=(width-w)/2,y=(height-h)/2;
        BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        drawString(fontRendererObj,"Skin history",x+8,y+6,BedrockUi.TEXT);
        int selected=Math.max(0,Math.min(list.size()-1,selectedSkinIndex));
        for(int i=0;i<list.size();i++){
            int gx=x+8+(i%cols)*24,gy=y+22+(i/cols)*24;
            drawSkinHead(list.get(i).image,gx,gy);
            if(i==selected)BedrockUi.outline(gx-1,gy-1,18,18,BedrockUi.ACCENT);
            else if(BedrockUi.hit(mx,my,gx,gy,16,16))BedrockUi.outline(gx-1,gy-1,18,18,BedrockUi.EDGE);
            historyGridBoxes.add(new Object[]{gx,gy,16,16,i});
        }
    }

    private void drawFriendsOverlay(int mx,int my){
        friendGridBoxes.clear();
        friendPrevBox=null;
        friendNextBox=null;
        if(stats==null)return;
        java.util.List<PlayerStats.Friend> friends=stats.friends;
        if(friends.isEmpty())return;
        int cols=3,perPage=12,cellH=20;
        int pages=(friends.size()+perPage-1)/perPage;
        friendPage=Math.max(0,Math.min(friendPage,pages-1));
        int rows=Math.min(4,(friends.size()+cols-1)/cols);
        int w=Math.min(width-24,cols*100+12);
        int footer=pages>1?18:0;
        int h=24+rows*cellH+footer+4;
        int x=(width-w)/2,y=(height-h)/2;
        BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        drawString(fontRendererObj,"Friends",x+8,y+6,BedrockUi.TEXT);
        String hint="Click a player to open stats";
        drawString(fontRendererObj,hint,x+w-8-fontRendererObj.getStringWidth(hint),y+6,BedrockUi.MUTED);
        int cellW=(w-12)/cols,start=friendPage*perPage,end=Math.min(friends.size(),start+perPage);
        for(int i=start;i<end;i++){
            PlayerStats.Friend friend=friends.get(i);
            int slot=i-start;
            int cx=x+6+(slot%cols)*cellW,cy=y+20+(slot/cols)*cellH;
            boolean hot=BedrockUi.hit(mx,my,cx,cy,cellW-4,cellH-2);
            if(hot)BedrockUi.rounded(cx,cy,cellW-4,cellH-2,2,BedrockUi.SLOT);
            drawFriendHead(friend,cx+2,cy+2);
            drawString(fontRendererObj,trim(friend.name,cellW-24),cx+22,cy+6,BedrockUi.TEXT);
            friendGridBoxes.add(new Object[]{cx,cy,cellW-4,cellH-2,friend.name});
        }
        if(pages>1){
            int fy=y+h-17,bw=42,bh=12;
            drawCenteredString(fontRendererObj,"Page "+(friendPage+1)+" / "+pages,x+w/2,fy+2,BedrockUi.MUTED);
            drawPageButton("Prev",x+8,fy,bw,bh,friendPage>0,mx,my);
            if(friendPage>0)friendPrevBox=new int[]{x+8,fy,bw,bh};
            drawPageButton("Next",x+w-8-bw,fy,bw,bh,friendPage<pages-1,mx,my);
            if(friendPage<pages-1)friendNextBox=new int[]{x+w-8-bw,fy,bw,bh};
        }
    }

    private static Object[] hitBox(List<Object[]> boxes,int mx,int my){
        for(int i=boxes.size()-1;i>=0;i--){
            Object[] b=boxes.get(i);
            int x=(Integer)b[0],y=(Integer)b[1],w=(Integer)b[2],h=(Integer)b[3];
            if(mx>=x&&mx<x+w&&my>=y&&my<y+h)return b;
        }
        return null;
    }

    /** Service / Series / Format selectors like the website; click cycles, right-click goes back. */
    private void drawSelectors(int rx,int ry,int rw,int mx,int my){
        int boxW=(rw-8)/3;
        String[] labels={
            selectedService()==null?"Global":titleCase(selectedService()),
            selectedSeries()==null?"Any Series":selectedSeries().name,
            selectedFormat()==null?"Any Format":selectedFormat()};
        for(int i=0;i<3;i++){
            int x=rx+i*(boxW+4);
            selBoxes[i]=new int[]{x,ry,boxW,14};
            boolean open=openMenu==i,hot=BedrockUi.hit(mx,my,x,ry,boxW,14);
            BedrockUi.rounded(x,ry,boxW,14,3,open?0xFF2C3444:BedrockUi.SLOT);
            BedrockUi.outline(x,ry,boxW,14,open||hot?BedrockUi.ACCENT:BedrockUi.EDGE);
            drawFitted(fontRendererObj,labels[i],x+(boxW-8)/2,ry+3,boxW-18,open||hot?0xFFFFFFFF:BedrockUi.TEXT,true);
            drawIcon("chevron_down",x+boxW-11,ry+3,open||hot?BedrockUi.ACCENT:BedrockUi.MUTED);
        }
    }

    private static String titleCase(String s){
        return s.isEmpty()?s:Character.toUpperCase(s.charAt(0))+s.substring(1).toLowerCase(Locale.ROOT);
    }

    private String selectedService(){
        return stats==null||serviceIdx<1||serviceIdx>stats.services.size()?null:stats.services.get(serviceIdx-1);
    }

    private java.util.List<PlayerStats.SeriesOption> seriesChoices(){
        java.util.List<PlayerStats.SeriesOption> out=new ArrayList<>();
        if(stats==null)return out;
        String service=selectedService();
        for(PlayerStats.SeriesOption option:stats.seriesList)
            if(service==null||service.equalsIgnoreCase(option.service))out.add(option);
        return out;
    }

    private PlayerStats.SeriesOption selectedSeries(){
        java.util.List<PlayerStats.SeriesOption> choices=seriesChoices();
        return seriesIdx>=1&&seriesIdx<=choices.size()?choices.get(seriesIdx-1):null;
    }

    private String selectedFormat(){
        PlayerStats.SeriesOption option=selectedSeries();
        return option!=null&&formatIdx>=1&&formatIdx<=option.formats.size()?option.formats.get(formatIdx-1):null;
    }

    private int boxAt(List<int[]> boxes,int mx,int my){
        for(int i=boxes.size()-1;i>=0;i--){
            int[] b=boxes.get(i);
            if(BedrockUi.hit(mx,my,b[0],b[1],b[2],b[3]))return i;
        }
        return -1;
    }

    /** Top cards: Active Rank emblem on the left, coloured trophy tiles on the right. */
    private void drawCards(int mx,int my,int rx,int y,int rw){
        int w=(rw-4)/2,tw=rw-w-4;
        rankCardBox=new int[]{rx,y,w,32};
        drawRankCard(mx,my,rx,y,w);
        trophyCardBox=new int[]{rx+w+4,y,tw,32};
        drawTrophyCard(mx,my,rx+w+4,y,tw);
    }

    private void drawRankCard(int mx,int my,int x,int y,int w){
        boolean hot=BedrockUi.hit(mx,my,x,y,w,32);
        BedrockUi.rounded(x,y,w,32,2,BedrockUi.SLOT);
        BedrockUi.outline(x,y,w,32,hot?BedrockUi.ACCENT:BedrockUi.EDGE);
        drawIcon("star",x+5,y+3,hot?BedrockUi.ACCENT:BedrockUi.MUTED);
        drawString(fontRendererObj,"Active Rank",x+16,y+3,BedrockUi.MUTED);
        String[] chosen=activeRankChoice();
        if(chosen==null){
            drawString(fontRendererObj,"No active ranked season",x+5,y+16,BedrockUi.DIM);
            return;
        }
        // Emblem sits in its own left gutter; both text lines start right of it so nothing overlaps.
        int textX=x+5;
        if(drawImage(PlayerStats.rankImageUrl(chosen[2]),x+4,y+14,16,16))textX=x+23;
        String value=chosen[1],label=value,rating="";
        int paren=value.indexOf(" (");
        if(paren>=0){label=value.substring(0,paren);rating=value.substring(paren+2).replace(")","");}
        int ratingW=fontRendererObj.getStringWidth(rating);
        if(ratingW>0)drawString(fontRendererObj,rating,x+w-5-ratingW,y+14,chosen[1].startsWith("Unranked")?BedrockUi.MUTED:0xFFF2C94C);
        drawFitted(fontRendererObj,label,textX,y+14,Math.max(20,x+w-5-textX-ratingW-(ratingW>0?4:0)),
            chosen[1].startsWith("Unranked")?BedrockUi.MUTED:BedrockUi.TEXT,false);
        drawFitted(fontRendererObj,chosen[0],textX,y+23,Math.max(20,x+w-5-textX),BedrockUi.MUTED,false);
    }

    private void drawTrophyCard(int mx,int my,int x,int y,int w){
        boolean hot=BedrockUi.hit(mx,my,x,y,w,32);
        BedrockUi.rounded(x,y,w,32,2,BedrockUi.SLOT);
        BedrockUi.outline(x,y,w,32,hot?BedrockUi.ACCENT:BedrockUi.EDGE);
        drawIcon("trophy",x+5,y+3,hot?BedrockUi.ACCENT:BedrockUi.MUTED);
        drawString(fontRendererObj,"Trophies",x+16,y+3,BedrockUi.MUTED);
        List<PlayerStats.Trophy> list=stats==null?Collections.<PlayerStats.Trophy>emptyList():stats.trophies;
        if(list.isEmpty()){
            drawString(fontRendererObj,"None yet",x+5,y+16,BedrockUi.DIM);
            return;
        }
        int maxTiles=Math.max(1,(w-10+3)/19),shown=Math.min(4,Math.min(list.size(),maxTiles));
        for(int i=0;i<shown;i++){
            PlayerStats.Trophy trophy=list.get(i);
            int tx=x+5+i*19,ty=y+13;
            boolean tileHot=BedrockUi.hit(mx,my,tx,ty,16,16);
            BedrockUi.rounded(tx,ty,16,16,2,BedrockUi.INSET);
            BedrockUi.outline(tx,ty,16,16,tileHot?0xFFFFFFFF:(trophy.color&0xFFFFFF)|0x80000000);
            int iconCol=tileHot?0xFFFFFFFF:trophy.color;
            drawIcon(iconFor(trophy.iconName),tx+4,ty+2,iconCol);
            if(trophy.count>1){
                String count=String.valueOf(trophy.count);
                int cw=fontRendererObj.getStringWidth(count);
                drawString(fontRendererObj,count,tx+16-cw,ty+8,iconCol);
            }
            trophyTileBoxes.add(new Object[]{tx,ty,16,16,i});
        }
        if(list.size()>shown){
            String more="+"+(list.size()-shown);
            drawString(fontRendererObj,trim(more,x+w-(x+5+shown*19)-2),x+5+shown*19+1,y+17,BedrockUi.MUTED);
        }
    }

    /** Website icons mapped to the local 8x8 pixel set; unknown names fall back to a star. */
    private static String iconFor(String materialName){
        if(materialName==null||materialName.isEmpty())return "trophy";
        switch(materialName){
            case "calendar_view_month":return "calendar";
            case "emoji_events":return "trophy";
            case "sports_esports":return "gamepad";
            case "view_in_ar":return "cube";
            case "touch_app":return "hand";
            case "grid_view":return "grid_view";
            case "military_tech":return "military_tech";
            case "videogame_asset_off":return "videogame_asset_off";
            case "bar_chart":return "bar_chart";
            case "favorite":return "heart";
            case "favorite_border":return "heart_outline";
            case "heart_broken":return "heart_broken";
            case "person_off":return "person_off";
            case "arrow_forward":return "arrow";
            case "crisis_alert":return "target";
            default:return "star";
        }
    }

    /** One titled group: three icon + label/value cells per row; labels shrink instead of clipping. */
    private int drawStatGroup(int x,int y,int w,String headingIcon,String title,String[] icons,String... cells){
        drawIcon(headingIcon,x,y+1,BedrockUi.ACCENT);
        drawString(fontRendererObj,title,x+10,y,BedrockUi.ACCENT);
        y+=10;
        int gap=4,cols=3,cw=(w-gap*(cols-1))/cols,pairs=Math.min(icons.length,cells.length/2);
        for(int p=0;p<pairs;p++){
            int cx=x+(p%cols)*(cw+gap),cy=y+(p/cols)*9;
            drawIcon(icons[p],cx,cy+1,BedrockUi.MUTED);
            String value=cells[p*2+1];
            int valueW=fontRendererObj.getStringWidth(value);
            drawString(fontRendererObj,value,cx+cw-valueW,cy,BedrockUi.TEXT);
            int room=Math.max(8,cw-10-valueW-3);
            drawFitted(fontRendererObj,cells[p*2],cx+10,cy,room,BedrockUi.MUTED,false);
        }
        int rows=(pairs+cols-1)/cols;
        return y+rows*9+4; // breathing room before the next category
    }

    /** One match at a time: tinted win/loss card, map art, Victory/Defeat with score, relative time, More. */
    private void drawMatchStrip(int mx,int my,int x,int y,int w){
        int h=26,moreW=14,moreH=14,moreY=y+(h-moreH)/2,sw=Math.max(80,w-moreW-4);
        int moreX=x+w-moreW;
        matchStripBox=new int[]{x,y,sw,h};
        List<PlayerStats.MatchEntry> list=matchHistory;
        int size=list==null?0:list.size();
        PlayerStats.MatchEntry current=size==0?null:list.get(Math.max(0,Math.min(matchPage,size-1)));
        int fill=BedrockUi.SLOT,border=BedrockUi.EDGE;
        if(current!=null){
            if("WIN".equals(current.result)){fill=0x4059B36B;border=0xAA59B36B;}
            else if("LOSS".equals(current.result)){fill=0x40E05A5A;border=0xAAE05A5A;}
            else if("TIE".equals(current.result)){fill=0x40D4C35A;border=0xAAD4C35A;}
        }
        BedrockUi.rounded(x,y,sw,h,2,fill);
        BedrockUi.outline(x,y,sw,h,border);
        boolean moreHot=BedrockUi.hit(mx,my,moreX,moreY,moreW,moreH);
        BedrockUi.rounded(moreX,moreY,moreW,moreH,2,moreHot?0xFF2C3444:BedrockUi.SLOT);
        BedrockUi.outline(moreX,moreY,moreW,moreH,moreHot?BedrockUi.ACCENT:BedrockUi.EDGE);
        drawIcon("list",moreX+3,moreY+3,moreHot?BedrockUi.ACCENT:BedrockUi.TEXT);
        matchMoreBox=new int[]{moreX,moreY,moreW,moreH};
        int leftX=x+3,rightX=x+sw-13;
        boolean canPrev=size>0&&matchPage>0,canNext=size>0&&matchPage<size-1;
        if(canPrev){
            boolean hot=BedrockUi.hit(mx,my,leftX,y+4,10,18);
            drawIcon("chevron_left",leftX+1,y+9,hot?BedrockUi.ACCENT:BedrockUi.TEXT);
            matchPrevBox=new int[]{leftX,y+4,10,18};
        }else drawIcon("chevron_left",leftX+1,y+9,BedrockUi.DIM);
        if(canNext){
            boolean hot=BedrockUi.hit(mx,my,rightX,y+4,10,18);
            drawIcon("chevron_right",rightX+1,y+9,hot?BedrockUi.ACCENT:BedrockUi.TEXT);
            matchNextBox=new int[]{rightX,y+4,10,18};
        }else drawIcon("chevron_right",rightX+1,y+9,BedrockUi.DIM);
        if(current==null){
            String msg=matchesLoaded?"No recent matches found.":"Loading match history...";
            drawFitted(fontRendererObj,msg,x+18,y+9,Math.max(8,sw-22),BedrockUi.MUTED,false);
            return;
        }
        matchPage=Math.max(0,Math.min(matchPage,size-1));
        PlayerStats.MatchEntry match=current;
        int mapX=x+14,mapY=y+1,mapW=42,mapH=24;
        drawMatchThumb(match,mapX,mapY,mapW,mapH);
        int tx=x+60;
        String resultLabel=match.resultLabel();
        int resultColor="WIN".equals(match.result)?0xFF7ED88F:"LOSS".equals(match.result)?0xFFFF7B7B
            :"TIE".equals(match.result)?0xFFE3D275:BedrockUi.MUTED;
        // Victory/Defeat and the score sit centred in the card; map name fills the left slot.
        int centerX=x+sw/2;
        int resultW=fontRendererObj.getStringWidth(resultLabel);
        drawCenteredString(fontRendererObj,resultLabel,centerX,y+4,resultColor);
        int mapRoom=Math.max(8,centerX-resultW/2-5-tx);
        drawFitted(fontRendererObj,match.map,tx,y+4,mapRoom,BedrockUi.TEXT,false);
        String score=match.scoreText();
        drawCenteredString(fontRendererObj,score,centerX,y+14,BedrockUi.MUTED);
        String relative=match.relativeTime();
        if(relative!=null&&!relative.isEmpty()){
            int relW=fontRendererObj.getStringWidth(relative);
            drawString(fontRendererObj,relative,x+sw-8-relW,y+14,BedrockUi.MUTED);
        }
    }

    private void drawMatchThumb(PlayerStats.MatchEntry match,int mapX,int mapY,int mapW,int mapH){
        String url=match.thumbnailUrl();
        if(url==null||!drawImage(url,mapX,mapY,mapW,mapH)){
            String full=match.imageUrl();
            if(full==null||!drawImage(full,mapX,mapY,mapW,mapH)){
                BedrockUi.rounded(mapX,mapY,mapW,mapH,2,BedrockUi.INSET);
                drawIcon("gamepad",mapX+(mapW-8)/2,mapY+(mapH-8)/2,BedrockUi.DIM);
            }
        }
    }

    /** "More" match page: five matches per page, each tinted win/loss and clickable for details. */
    private void drawMatchesOverlay(int mx,int my){
        matchOverlayBoxes.clear();
        matchesPrevBox=null;matchesNextBox=null;
        List<PlayerStats.MatchEntry> list=matchHistory;
        int w=Math.min(width-24,300);
        if(list==null||list.isEmpty()){
            int h=46,x=(width-w)/2,y=(height-h)/2;
            BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
            BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
            drawString(fontRendererObj,"Match History",x+8,y+6,BedrockUi.TEXT);
            drawString(fontRendererObj,matchesLoaded?"No recent matches found.":"Loading match history...",x+8,y+22,BedrockUi.MUTED);
            return;
        }
        int perPage=OVERLAY_MATCHES,pages=(list.size()+perPage-1)/perPage;
        matchesPage=Math.max(0,Math.min(matchesPage,pages-1));
        int rows=Math.min(perPage,list.size()),rowH=32,gap=3,footer=pages>1?18:0;
        int h=24+rows*(rowH+gap)+footer+4;
        int x=(width-w)/2,y=(height-h)/2;
        BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        drawString(fontRendererObj,"Match History",x+8,y+6,BedrockUi.TEXT);
        String pageText=(matchesPage+1)+" / "+pages;
        drawString(fontRendererObj,pageText,x+w-8-fontRendererObj.getStringWidth(pageText),y+6,BedrockUi.MUTED);
        int start=matchesPage*perPage;
        for(int i=0;i<rows;i++){
            PlayerStats.MatchEntry match=list.get(start+i);
            int ry=y+22+i*(rowH+gap);
            int fill=BedrockUi.SLOT,border=BedrockUi.EDGE;
            if("WIN".equals(match.result)){fill=0x4059B36B;border=0xAA59B36B;}
            else if("LOSS".equals(match.result)){fill=0x40E05A5A;border=0xAAE05A5A;}
            else if("TIE".equals(match.result)){fill=0x40D4C35A;border=0xAAD4C35A;}
            boolean hot=BedrockUi.hit(mx,my,x+4,ry,w-8,rowH);
            BedrockUi.rounded(x+4,ry,w-8,rowH,2,fill);
            BedrockUi.outline(x+4,ry,w-8,rowH,hot?BedrockUi.ACCENT:border);
            drawMatchThumb(match,x+8,ry+6,36,20);
            int tx=x+50;
            String resultLabel=match.resultLabel();
            int resultColor="WIN".equals(match.result)?0xFF7ED88F:"LOSS".equals(match.result)?0xFFFF7B7B
                :"TIE".equals(match.result)?0xFFE3D275:BedrockUi.MUTED;
            drawString(fontRendererObj,resultLabel,tx,ry+5,resultColor);
            int scoreX=tx+fontRendererObj.getStringWidth(resultLabel)+5;
            drawString(fontRendererObj,match.scoreText(),scoreX,ry+5,BedrockUi.MUTED);
            String relative=match.relativeTime();
            if(relative!=null&&!relative.isEmpty()){
                int relW=fontRendererObj.getStringWidth(relative);
                drawString(fontRendererObj,relative,x+w-8-relW,ry+5,BedrockUi.MUTED);
            }
            drawFitted(fontRendererObj,match.map,tx,ry+17,Math.max(10,x+w-8-tx),BedrockUi.TEXT,false);
            matchOverlayBoxes.add(new Object[]{x+4,ry,w-8,rowH,start+i});
        }
        if(pages>1){
            int fy=y+h-17,bw=42,bh=12;
            drawCenteredString(fontRendererObj,"Page "+(matchesPage+1)+" / "+pages,x+w/2,fy+2,BedrockUi.MUTED);
            drawPageButton("Prev",x+8,fy,bw,bh,matchesPage>0,mx,my);
            if(matchesPage>0)matchesPrevBox=new int[]{x+8,fy,bw,bh};
            drawPageButton("Next",x+w-8-bw,fy,bw,bh,matchesPage<pages-1,mx,my);
            if(matchesPage<pages-1)matchesNextBox=new int[]{x+w-8-bw,fy,bw,bh};
        }
    }

    private void loadMatchThumbs(final int page){
        final List<PlayerStats.MatchEntry> list=matchHistory;
        if(list==null||list.isEmpty())return;
        final int from=Math.max(0,page*OVERLAY_MATCHES),to=Math.min(list.size(),from+OVERLAY_MATCHES);
        if(from>=to)return;
        Thread worker=new Thread(()->{
            for(int i=from;i<to;i++){
                PlayerStats.MatchEntry match=list.get(i);
                String thumb=match.thumbnailUrl();
                if(thumb!=null){
                    loadImage(thumb);
                    if(!IMAGE_CACHE.containsKey(thumb))loadImage(match.imageUrl());
                }else loadImage(match.imageUrl());
            }
        },"OTL Match Thumbs");
        worker.setDaemon(true);
        worker.start();
    }

    private boolean drawImage(String url,int x,int y,int w,int h){
        return drawCachedImage(mc,imageTextures,url,x,y,w,h);
    }

    /** Draws a prefetched PNG from the shared cache; creates its dynamic texture on first draw. */
    static boolean drawCachedImage(Minecraft mc,java.util.Map<String,ResourceLocation> textures,String url,int x,int y,int w,int h){
        if(url==null)return false;
        java.awt.image.BufferedImage image=IMAGE_CACHE.get(url);
        if(image==null)return false;
        ResourceLocation location=textures.get(url);
        if(location==null){
            location=mc.getTextureManager().getDynamicTextureLocation(
                "otl-stats-img-"+System.nanoTime(),new DynamicTexture(image));
            textures.put(url,location);
        }
        GlStateManager.color(1,1,1,1);
        GlStateManager.enableBlend();
        mc.getTextureManager().bindTexture(location);
        Gui.drawScaledCustomSizeModalRect(x,y,0,0,w,h,w,h,w,h);
        GlStateManager.color(1,1,1,1);
        return true;
    }

    /** Draws text at full size when it fits, otherwise shrinks it to maxW so labels are never cut. */
    static void drawFitted(net.minecraft.client.gui.FontRenderer font,String text,int x,int y,int maxW,int color,boolean centered){
        if(text==null||text.isEmpty()||maxW<=0)return;
        int textW=font.getStringWidth(text);
        if(textW<=0)return;
        float scale=textW>maxW?(float)maxW/textW:1f;
        GlStateManager.pushMatrix();
        GlStateManager.scale(scale,scale,1f);
        float drawX=centered?x-textW*0.5f:x;
        font.drawString(text,Math.round(drawX/scale),Math.round(y/scale),color,true);
        GlStateManager.popMatrix();
    }

    static void drawIcon(String name,int x,int y,int color){
        String[] rows=ICONS.get(name);
        if(rows==null)return;
        for(int r=0;r<rows.length;r++)for(int c=0;c<rows[r].length();c++)
            if(rows[r].charAt(c)=='#')drawRect(x+c,y+r,x+c+1,y+r+1,color);
    }

    private static String rankLabel(String raw){
        if(raw==null||raw.isEmpty())return "Unranked";
        StringBuilder out=new StringBuilder();
        for(String part:raw.split("_")){
            if(part.isEmpty())continue;
            if(out.length()>0)out.append(' ');
            out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1).toLowerCase(Locale.ROOT));
        }
        return out.length()==0?"Unranked":out.toString();
    }

    private String rankName(int seriesId){
        if(stats==null)return "Unranked";
        for(PlayerStats.RankEntry entry:stats.rankings)if(entry.seriesId==seriesId)return rankLabel(entry.rank);
        return "Unranked";
    }

    private String rankValue(int seriesId){
        if(stats==null)return "Unranked";
        for(PlayerStats.RankEntry entry:stats.rankings)if(entry.seriesId==seriesId)
            return rankLabel(entry.rank)+(entry.rating!=null?" ("+entry.rating+" SR)":"");
        return "Unranked";
    }

    /** Active ranked seasons flattened to one row per format, like the site's Active Ratings card. */
    private List<String[]> activeRankingRows(){
        List<String[]> out=new ArrayList<>();
        if(stats==null)return out;
        for(PlayerStats.SeriesOption option:stats.seriesList){
            if(!option.active||option.service==null||!"RANKED".equalsIgnoreCase(option.service))continue;
            if(!option.formats.isEmpty()){
                for(String format:option.formats){
                    int id=option.formatIds.containsKey(format)?option.formatIds.get(format):option.id;
                    out.add(new String[]{option.name+" - "+format,rankValue(id),rankOf(stats,id)});
                }
            }else out.add(new String[]{option.name,rankValue(option.id),rankOf(stats,option.id)});
        }
        return out;
    }

    /** First placed active ranked format, else the first active one; null when nothing is ranked. */
    private String[] activeRankChoice(){
        List<String[]> rows=activeRankingRows();
        if(rows.isEmpty())return null;
        for(String[] row:rows)if(!row[1].startsWith("Unranked"))return row;
        return rows.get(0);
    }

    private String[] selectedRankRow(){
        if(stats==null||selectedService()==null||!selectedService().equalsIgnoreCase("RANKED"))return null;
        PlayerStats.SeriesOption option=selectedSeries();
        if(option==null)return null;
        String format=selectedFormat();
        int variantId;
        if(format!=null)variantId=option.formatIds.containsKey(format)?option.formatIds.get(format):option.id;
        else if(!option.formats.isEmpty())return new String[]{"Selected: "+option.name,"Pick a format","unranked"};
        else variantId=option.id;
        return new String[]{"Selected: "+option.name+(format!=null?" - "+format:""),rankValue(variantId),rankOf(stats,variantId)};
    }

    private void drawRankOverlay(){
        List<String[]> rows=new ArrayList<>();
        String[] selected=selectedRankRow();
        if(selected!=null)rows.add(selected);
        rows.addAll(activeRankingRows());
        if(rows.isEmpty()){
            int w=220,h=46,x=(width-w)/2,y=(height-h)/2;
            BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
            BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
            drawString(fontRendererObj,"Active Rank",x+8,y+6,BedrockUi.TEXT);
            drawString(fontRendererObj,"No active ranked season.",x+8,y+22,BedrockUi.MUTED);
            return;
        }
        int maxLabel=0,maxValue=0;
        for(String[] row:rows){
            maxLabel=Math.max(maxLabel,fontRendererObj.getStringWidth(row[0]));
            maxValue=Math.max(maxValue,fontRendererObj.getStringWidth(row[1]));
        }
        int w=Math.min(width-24,Math.max(236,maxLabel+maxValue+46)),h=28+rows.size()*12+6;
        int x=(width-w)/2,y=(height-h)/2;
        BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        drawString(fontRendererObj,"Active Rank",x+8,y+6,BedrockUi.TEXT);
        drawString(fontRendererObj,"Click outside or Esc to close",x+w-8-fontRendererObj.getStringWidth("Click outside or Esc to close"),y+6,BedrockUi.MUTED);
        for(int i=0;i<rows.size();i++){
            String[] row=rows.get(i);
            int ry=y+22+i*12;
            String raw=row.length>2?row[2]:"unranked";
            if(!drawImage(PlayerStats.rankImageUrl(raw),x+8,ry-2,12,12))drawIcon("star",x+10,ry+2,BedrockUi.MUTED);
            int valueW=fontRendererObj.getStringWidth(row[1]);
            drawString(fontRendererObj,trim(row[0],Math.max(30,w-36-valueW-8)),x+23,ry,BedrockUi.MUTED);
            drawString(fontRendererObj,row[1],x+w-8-valueW,ry,row[1].startsWith("Unranked")?BedrockUi.MUTED:0xFFF2C94C);
        }
    }

    private void drawTrophiesOverlay(int mx,int my){
        trophyPrevBox=null;
        trophyNextBox=null;
        List<PlayerStats.Trophy> list=stats==null?Collections.<PlayerStats.Trophy>emptyList():stats.trophies;
        if(list.isEmpty()){
            int w=220,h=46,x=(width-w)/2,y=(height-h)/2;
            BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
            BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
            drawString(fontRendererObj,"Trophies",x+8,y+6,BedrockUi.TEXT);
            drawString(fontRendererObj,"No trophies yet.",x+8,y+22,BedrockUi.MUTED);
            return;
        }
        int perPage=6,pages=(list.size()+perPage-1)/perPage;
        trophyPage=Math.max(0,Math.min(trophyPage,pages-1));
        int start=trophyPage*perPage,shown=Math.min(perPage,list.size()-start);
        int w=Math.min(width-24,300),h=32+shown*20+(pages>1?16:0);
        int x=(width-w)/2,y=(height-h)/2;
        BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        drawString(fontRendererObj,"Trophies",x+8,y+6,BedrockUi.TEXT);
        if(pages>1)drawString(fontRendererObj,(trophyPage+1)+" / "+pages,x+w-8-fontRendererObj.getStringWidth((trophyPage+1)+" / "+pages),y+6,BedrockUi.MUTED);
        for(int i=0;i<shown;i++){
            PlayerStats.Trophy trophy=list.get(start+i);
            int ry=y+22+i*20;
            BedrockUi.rounded(x+8,ry-1,14,14,2,BedrockUi.INSET);
            drawIcon(iconFor(trophy.iconName),x+11,ry+2,trophy.color);
            String count=trophy.count>1?"x"+trophy.count:"";
            int countW=fontRendererObj.getStringWidth(count);
            drawString(fontRendererObj,trim(trophy.title,Math.max(40,w-44-countW-6)),x+28,ry,BedrockUi.TEXT);
            if(countW>0)drawString(fontRendererObj,count,x+w-8-countW,ry,0xFFF2C94C);
            String desc=trophy.description==null?"":trophy.description;
            drawString(fontRendererObj,trim(desc,w-36),x+28,ry+10,BedrockUi.MUTED);
        }
        if(pages>1){
            int fy=y+h-17,bw=42,bh=12;
            drawPageButton("Prev",x+8,fy,bw,bh,trophyPage>0,mx,my);
            if(trophyPage>0)trophyPrevBox=new int[]{x+8,fy,bw,bh};
            drawPageButton("Next",x+w-8-bw,fy,bw,bh,trophyPage<pages-1,mx,my);
            if(trophyPage<pages-1)trophyNextBox=new int[]{x+w-8-bw,fy,bw,bh};
        }
    }

    private void openOverlay(int which){
        historyOpen=friendsOpen=namesOpen=rankOpen=trophiesOpen=matchesOpen=false;
        openMenu=-1;if(search!=null)search.setFocused(false);
        if(which==0)rankOpen=true;
        else{trophiesOpen=true;trophyPage=0;}
    }

    /** Option labels for one selector menu; index 0 is always the "any" choice. */
    private java.util.List<String> menuOptions(int which){
        java.util.List<String> out=new ArrayList<>();
        if(stats==null)return out;
        if(which==0){
            out.add("Global");
            for(String service:stats.services)out.add(titleCase(service));
        }else if(which==1){
            out.add("Any Series");
            for(PlayerStats.SeriesOption option:seriesChoices())out.add(option.name);
        }else{
            out.add("Any Format");
            PlayerStats.SeriesOption option=selectedSeries();
            if(option!=null)out.addAll(option.formats);
        }
        return out;
    }

    private int menuSelected(int which){return which==0?serviceIdx:which==1?seriesIdx:formatIdx;}

    private void selectOption(int which,int index){
        if(which==0){serviceIdx=index;seriesIdx=0;formatIdx=0;}
        else if(which==1){seriesIdx=index;formatIdx=0;}
        else formatIdx=index;
        openMenu=-1;
        refresh();
    }

    private static final String[] MAGNIFIER={
        ".###....",
        "#...#...",
        "#...#...",
        "#...#...",
        ".###....",
        "...##...",
        "....##..",
        ".....##."};

    /** Magnifying glass and hint shown while the search box is empty and unfocused. */
    private void drawSearchHint(){
        int x=search.xPosition+3,y=search.yPosition+3;
        for(int row=0;row<MAGNIFIER.length;row++)for(int col=0;col<MAGNIFIER[row].length();col++)
            if(MAGNIFIER[row].charAt(col)=='#')drawRect(x+col,y+row,x+col+1,y+row+1,0xFF9AA0A6);
        drawString(fontRendererObj,"Search Player...",search.xPosition+15,search.yPosition+3,BedrockUi.MUTED);
    }

    /** The open selector dropdown, drawn over the stats; at most eight rows with wheel scrolling. */
    private void drawMenu(int mx,int my){
        menuRows.clear();
        if(openMenu<0||openMenu>2)return;
        java.util.List<String> options=menuOptions(openMenu);
        if(options.isEmpty())return;
        int[] box=selBoxes[openMenu];
        int maxRows=8;
        menuScroll=Math.max(0,Math.min(menuScroll,Math.max(0,options.size()-maxRows)));
        int visible=Math.min(maxRows,options.size()-menuScroll);
        int x=box[0],y=box[1]+box[3]+2,w=Math.max(box[2],84),h=visible*12+2;
        if(x+w>search.xPosition+search.width&&search!=null)x=search.xPosition+search.width-w;
        BedrockUi.rounded(x,y,w,h,3,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        int selected=menuSelected(openMenu);
        for(int i=0;i<visible;i++){
            int index=menuScroll+i,rowY=y+1+i*12;
            boolean hot=mx>=x&&mx<x+w&&my>=rowY&&my<rowY+12,sel=index==selected;
            if(hot)drawRect(x+1,rowY,x+w-1,rowY+12,0xFF2C3444);
            else if(sel)drawRect(x+1,rowY,x+w-1,rowY+12,0xFF202632);
            if(sel||hot)drawRect(x+1,rowY,x+3,rowY+12,BedrockUi.ACCENT);
            if(hot)BedrockUi.outline(x+1,rowY,w-2,12,BedrockUi.ACCENT);
            drawString(fontRendererObj,trim(options.get(index),w-14),x+7,rowY+2,
                sel?BedrockUi.ACCENT:hot?0xFFFFFFFF:BedrockUi.TEXT);
            menuRows.add(new int[]{x,rowY,w,index});
        }
        GlStateManager.color(1,1,1,1);
    }

    /** Refetches the numbers for the current selection from the v2 API, like the website. */
    private void refresh(){
        if(stats==null)return;
        final PlayerStats.Stats target=PlayerStats.filteredCopy(stats);
        final String service=selectedService();
        final int seriesId=selectedSeries()==null?0:selectedSeries().id;
        final String format=selectedFormat();
        final int request=++filterRequest;
        Thread worker=new Thread(()->{
            try{
                PlayerStats.fetchFiltered(target,service,seriesId,format);
                Minecraft mc=MinecraftAccess.get();
                // Only the newest filter wins; an older response landing late is dropped.
                mc.addScheduledTask(()->{if(request==filterRequest&&mc.currentScreen==this)stats=target;});
            }
            catch(Exception e){System.err.println("OTL: filtered stats failed: "+e);}
        },"OTL Player Stats Filter");
        worker.setDaemon(true);
        worker.start();
    }

    private String trim(String text,int w){
        return fontRendererObj.getStringWidth(ChatRules.plain(text))<=w?text:fontRendererObj.trimStringToWidth(ChatRules.plain(text),w);
    }

    private String accuracy(){
        return stats.arrowsShot==0?"0.0%":String.format(Locale.US,"%.1f%%",100.0*stats.arrowsHit/stats.arrowsShot);
    }
    private static String num(long value){return String.format(Locale.US,"%,d",value);}
    private static String ratio(long top,long bottom){return String.format(Locale.US,"%.2f",(double)top/Math.max(1,bottom));}
    private static String oneDecimal(double value){return String.format(Locale.US,"%.1f",value);}

    /** One search suggestion: an online player (info set) or the typed name itself (info null). */
    private static final class Suggestion {
        final String name;final NetworkPlayerInfo info;
        Suggestion(String name,NetworkPlayerInfo info){this.name=name;this.info=info;}
    }

    /** Up to three matches: online players by prefix (fake | players excluded), plus the typed
     *  name as a "?" entry when it is not already listed, so offline players stay reachable. */
    private List<Suggestion> suggestions(){
        List<Suggestion> out=new ArrayList<>();
        String text=search==null?"":search.getText().trim();
        if(text.isEmpty())return out;
        String prefix=text.toLowerCase(Locale.ROOT);
        boolean exact=false;
        Minecraft mc=MinecraftAccess.get();
        if(mc.getNetHandler()!=null)for(NetworkPlayerInfo info:mc.getNetHandler().getPlayerInfoMap()){
            String name=info.getGameProfile().getName();
            if(name.startsWith("|"))continue;
            if(name.equalsIgnoreCase(text))exact=true;
            if(name.toLowerCase(Locale.ROOT).startsWith(prefix))out.add(new Suggestion(name,info));
        }
        out.sort(Comparator.comparingInt((Suggestion s)->s.name.length()).thenComparing(s->s.name.toLowerCase(Locale.ROOT)));
        if(out.size()>3)out=new ArrayList<>(out.subList(0,3));
        if(!exact&&PlayerStats.validName(text)&&out.size()<3)out.add(new Suggestion(text,null));
        return out;
    }

    private void drawSuggestions(int mx,int my){
        suggestionBoxes.clear();
        if(search==null||!search.isFocused())return;
        List<Suggestion> list=suggestions();
        if(list.isEmpty())return;
        int x=search.xPosition,y=search.yPosition+search.height+2,w=search.width,h=list.size()*16+2;
        BedrockUi.rounded(x,y,w,h,3,BedrockUi.PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        for(int i=0;i<list.size();i++){
            Suggestion s=list.get(i);
            int rowY=y+1+i*16;
            if(mx>=x&&mx<x+w&&my>=rowY&&my<rowY+16)drawRect(x+1,rowY,x+w-1,rowY+16,BedrockUi.SLOT);
            if(s.info!=null){
                KillFeed.head(s.name,x+1,rowY,1f);
            }else{
                drawRect(x+1,rowY,x+17,rowY+16,0xFF555555);
                drawCenteredString(fontRendererObj,"?",x+9,rowY+4,0xFFFFFFFF);
            }
            drawString(fontRendererObj,s.name,x+20,rowY+4,BedrockUi.TEXT);
            suggestionBoxes.add(new Object[]{x,rowY,w,s.name});
        }
        GlStateManager.color(1,1,1,1);
    }

    private void openPlayer(String name){mc.displayGuiScreen(new PlayerStatsScreen(name,this));}

    private void downloadSkin(){
        PlayerStats.Skin skin=selectedSkin();
        if(skin==null||skin.image==null)return;
        try{
            java.io.File dir=new java.io.File(System.getProperty("user.home",""),"Downloads");
            if(!dir.isDirectory())dir=mc.mcDataDir;
            String base=(stats!=null&&stats.name!=null?stats.name:queried).replaceAll("[^A-Za-z0-9_-]","_");
            java.io.File target=new java.io.File(dir,base+"-skin.png");
            for(int n=2;target.exists();n++)target=new java.io.File(dir,base+"-skin-"+n+".png");
            if(!javax.imageio.ImageIO.write(skin.image,"png",target))throw new java.io.IOException("no PNG writer");
            downloadPath=target.getAbsolutePath();downloadMessage="Saved!";
        }catch(Exception e){
            downloadPath="";downloadMessage="Failed";
            System.err.println("OTL: skin download failed: "+e.getMessage());
        }
        downloadUntil=System.currentTimeMillis()+3000;
    }

    @Override protected void keyTyped(char typed,int key)throws java.io.IOException{
        if(key==Keyboard.KEY_ESCAPE&&historyOpen){historyOpen=false;return;}
        if(key==Keyboard.KEY_ESCAPE&&friendsOpen){friendsOpen=false;return;}
        if(key==Keyboard.KEY_ESCAPE&&namesOpen){namesOpen=false;return;}
        if(key==Keyboard.KEY_ESCAPE&&rankOpen){rankOpen=false;return;}
        if(key==Keyboard.KEY_ESCAPE&&trophiesOpen){trophiesOpen=false;return;}
        if(key==Keyboard.KEY_ESCAPE&&matchesOpen){matchesOpen=false;return;}
        if(key==Keyboard.KEY_ESCAPE&&openMenu>=0){openMenu=-1;return;}
        if(search!=null&&search.isFocused()){
            if(key==Keyboard.KEY_ESCAPE){search.setFocused(false);return;}
            if(key==Keyboard.KEY_RETURN||key==Keyboard.KEY_NUMPADENTER){
                String text=search.getText().trim();
                if(PlayerStats.validName(text))openPlayer(text);
                return;
            }
            if(search.textboxKeyTyped(typed,key))return;
        }
        if(key==Keyboard.KEY_ESCAPE&&parent!=null){back();return;}
        super.keyTyped(typed,key);
    }

    @Override public void mouseClicked(int mx,int my,int button)throws java.io.IOException{
        if(rankOpen){rankOpen=false;return;}
        if(trophiesOpen){
            if(button==0){
                if(trophyPrevBox!=null&&BedrockUi.hit(mx,my,trophyPrevBox[0],trophyPrevBox[1],trophyPrevBox[2],trophyPrevBox[3])){trophyPage--;return;}
                if(trophyNextBox!=null&&BedrockUi.hit(mx,my,trophyNextBox[0],trophyNextBox[1],trophyNextBox[2],trophyNextBox[3])){trophyPage++;return;}
            }
            trophiesOpen=false;return;
        }
        if(namesOpen){
            if(button==0){
                if(namePrevBox!=null&&BedrockUi.hit(mx,my,namePrevBox[0],namePrevBox[1],namePrevBox[2],namePrevBox[3])){namePage--;return;}
                if(nameNextBox!=null&&BedrockUi.hit(mx,my,nameNextBox[0],nameNextBox[1],nameNextBox[2],nameNextBox[3])){namePage++;return;}
            }
            namesOpen=false;return;
        }
        if(historyOpen){
            if(button==0){Object[] hit=hitBox(historyGridBoxes,mx,my);if(hit!=null)selectedSkinIndex=(Integer)hit[4];}
            historyOpen=false;return;
        }
        if(friendsOpen){
            if(button==0){
                if(friendPrevBox!=null&&BedrockUi.hit(mx,my,friendPrevBox[0],friendPrevBox[1],friendPrevBox[2],friendPrevBox[3])){friendPage--;return;}
                if(friendNextBox!=null&&BedrockUi.hit(mx,my,friendNextBox[0],friendNextBox[1],friendNextBox[2],friendNextBox[3])){friendPage++;return;}
                Object[] hit=hitBox(friendGridBoxes,mx,my);
                if(hit!=null){openPlayer((String)hit[4]);return;}
            }
            friendsOpen=false;return;
        }
        if(matchesOpen){
            if(button==0){
                if(matchesPrevBox!=null&&BedrockUi.hit(mx,my,matchesPrevBox[0],matchesPrevBox[1],matchesPrevBox[2],matchesPrevBox[3])){
                    matchesPage--;loadMatchThumbs(matchesPage);return;
                }
                if(matchesNextBox!=null&&BedrockUi.hit(mx,my,matchesNextBox[0],matchesNextBox[1],matchesNextBox[2],matchesNextBox[3])){
                    matchesPage++;loadMatchThumbs(matchesPage);return;
                }
                Object[] hit=hitBox(matchOverlayBoxes,mx,my);
                if(hit!=null&&!matchHistory.isEmpty()){
                    int index=Math.max(0,Math.min((Integer)hit[4],matchHistory.size()-1));
                    PlayerStats.MatchEntry match=matchHistory.get(index);
                    matchesOpen=false;matchPage=index;ensureMatchThumb();
                    mc.displayGuiScreen(new PlayerStatsMatchScreen(match,this));
                    return;
                }
            }
            matchesOpen=false;return;
        }
        if(button==0&&backBox!=null&&BedrockUi.hit(mx,my,backBox[0],backBox[1],backBox[2],backBox[3])){back();return;}
        if(button==0)for(Object[] box:suggestionBoxes){
            int x=(Integer)box[0],y=(Integer)box[1],w=(Integer)box[2];
            if(mx>=x&&mx<x+w&&my>=y&&my<y+16){openPlayer((String)box[3]);return;}
        }
        if(button==0&&openMenu>=0)for(int[] row:menuRows)
            if(mx>=row[0]&&mx<row[0]+row[2]&&my>=row[1]&&my<row[1]+12){selectOption(openMenu,row[3]);return;}
        if(button==0){
            if(rankCardBox!=null&&BedrockUi.hit(mx,my,rankCardBox[0],rankCardBox[1],rankCardBox[2],rankCardBox[3])){openOverlay(0);return;}
            if(hitBox(trophyTileBoxes,mx,my)!=null||trophyCardBox!=null&&BedrockUi.hit(mx,my,trophyCardBox[0],trophyCardBox[1],trophyCardBox[2],trophyCardBox[3])){openOverlay(1);return;}
            if(matchMoreBox!=null&&BedrockUi.hit(mx,my,matchMoreBox[0],matchMoreBox[1],matchMoreBox[2],matchMoreBox[3])){
                matchesOpen=true;historyOpen=friendsOpen=namesOpen=rankOpen=trophiesOpen=false;
                int size=matchHistory.size();
                matchesPage=size==0?0:Math.max(0,Math.min(matchPage,size-1))/OVERLAY_MATCHES;
                if(search!=null)search.setFocused(false);
                loadMatchThumbs(matchesPage);
                return;
            }
            if(matchPrevBox!=null&&BedrockUi.hit(mx,my,matchPrevBox[0],matchPrevBox[1],matchPrevBox[2],matchPrevBox[3])){matchPage--;ensureMatchThumb();return;}
            if(matchNextBox!=null&&BedrockUi.hit(mx,my,matchNextBox[0],matchNextBox[1],matchNextBox[2],matchNextBox[3])){matchPage++;ensureMatchThumb();return;}
            if(matchStripBox!=null&&BedrockUi.hit(mx,my,matchStripBox[0],matchStripBox[1],matchStripBox[2],matchStripBox[3])){
                if(!matchHistory.isEmpty()){
                    PlayerStats.MatchEntry m=matchHistory.get(Math.max(0,Math.min(matchPage,matchHistory.size()-1)));
                    mc.displayGuiScreen(new PlayerStatsMatchScreen(m,this));
                }
                return;
            }
            if(nameHovered(mx,my)){
                namesOpen=true;namePage=0;historyOpen=friendsOpen=rankOpen=trophiesOpen=false;openMenu=-1;if(search!=null)search.setFocused(false);
                return;
            }
            Object[] historyHit=hitBox(historyBoxes,mx,my);
            if(historyHit!=null){
                int index=(Integer)historyHit[4];
                if(index<0){historyOpen=true;friendsOpen=namesOpen=rankOpen=trophiesOpen=false;openMenu=-1;if(search!=null)search.setFocused(false);}
                else selectedSkinIndex=index;
                return;
            }
            if(BedrockUi.hit(mx,my,downloadX(),downloadY(),DOWNLOAD_SIZE,DOWNLOAD_SIZE)){downloadSkin();return;}
            Object[] friendHit=hitBox(friendBoxes,mx,my);
            if(friendHit!=null){
                if(friendHit[4] instanceof Integer){
                    friendsOpen=true;friendPage=0;historyOpen=namesOpen=rankOpen=trophiesOpen=false;openMenu=-1;if(search!=null)search.setFocused(false);
                }else openPlayer((String)friendHit[4]);
                return;
            }
        }
        if(button==0)for(int i=0;i<3;i++){
            int[] box=selBoxes[i];
            if(box[2]>0&&mx>=box[0]&&mx<box[0]+box[2]&&my>=box[1]&&my<box[1]+box[3]){
                openMenu=openMenu==i?-1:i;
                int selected=menuSelected(i);
                menuScroll=selected>=8?selected-7:0;
                if(search!=null)search.setFocused(false);
                return;
            }
        }
        if(button==0&&BedrockUi.hit(mx,my,panelX(),topY(),LEFT_W,feetLimit()-topY())){
            rotatingModel=true;rotX=mx;rotY=my;
            if(search!=null)search.setFocused(false);
            return;
        }
        openMenu=-1;
        search.mouseClicked(mx,my,button);
        if(search.isFocused())return;
        super.mouseClicked(mx,my,button);
    }

    @Override protected void mouseReleased(int mx,int my,int state){
        rotatingModel=false;
        super.mouseReleased(mx,my,state);
    }

    @Override public void handleMouseInput()throws java.io.IOException{
        if(openMenu>=0){
            int wheel=Mouse.getEventDWheel();
            if(wheel!=0){
                menuScroll=Math.max(0,menuScroll+(wheel>0?-1:1));
                Mouse.next();
                return;
            }
        }
        super.handleMouseInput();
    }

    private ModelPlayer classicModel,slimModel;

    /**
     * Full-body preview on its own vanilla model, FaceDoll-style fully lit. The shared ingame
     * model (AnimatedModelPlayer) hides the outer-layer shells and re-bakes the skin through the
     * skate flattening, which made previews dark and layerless; a plain ModelPlayer shows the
     * real skin as-is, online or not.
     */
    private void drawModel(EntityPlayer entity,int cx,int feetY,int scale){
        AbstractClientPlayer player=(AbstractClientPlayer)entity;
        boolean slim="slim".equals(player.getSkinType());
        ModelPlayer model=slim?slimModel:classicModel;
        if(model==null){
            model=new ModelPlayer(0f,slim);
            if(slim)slimModel=model;else classicModel=model;
        }
        model.setRotationAngles(0,0,0,0,0,0.0625F,player);
        model.bipedHead.rotateAngleZ=0;model.bipedBody.rotateAngleX=0;model.bipedBody.rotateAngleZ=0;
        model.bipedHeadwear.showModel=model.bipedBodyWear.showModel=true;
        model.bipedRightArmwear.showModel=model.bipedLeftArmwear.showModel=true;
        model.bipedRightLegwear.showModel=model.bipedLeftLegwear.showModel=true;
        int modelH=scale*9/5;
        float k=modelH/2F;
        float lx=OpenGlHelper.lastBrightnessX,ly=OpenGlHelper.lastBrightnessY;
        boolean lighting=GL11.glIsEnabled(GL11.GL_LIGHTING),depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        GlStateManager.pushMatrix();
        try{
            // Rotate about the model's own centre so dragging never shifts it from its spot.
            GlStateManager.translate(cx,feetY-modelH*0.5F,100);
            GlStateManager.scale(k,k,-k);
            GlStateManager.rotate(modelYaw,0,1,0);GlStateManager.rotate(modelPitch,1,0,0);
            GlStateManager.translate(0f,-0.5F,0f);
            RenderHelper.enableStandardItemLighting();GlStateManager.enableRescaleNormal();GlStateManager.color(1,1,1,1);
            GlStateManager.enableDepth();
            mc.entityRenderer.enableLightmap();OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
            mc.getTextureManager().bindTexture(player.getLocationSkin());
            model.bipedHead.render(0.0625F);model.bipedHeadwear.render(0.0625F);
            model.bipedBody.render(0.0625F);model.bipedBodyWear.render(0.0625F);
            model.bipedRightArm.render(0.0625F);model.bipedRightArmwear.render(0.0625F);
            model.bipedLeftArm.render(0.0625F);model.bipedLeftArmwear.render(0.0625F);
            model.bipedRightLeg.render(0.0625F);model.bipedRightLegwear.render(0.0625F);
            model.bipedLeftLeg.render(0.0625F);model.bipedLeftLegwear.render(0.0625F);
        }finally{
            RenderHelper.disableStandardItemLighting();if(lighting)GlStateManager.enableLighting();else GlStateManager.disableLighting();
            GlStateManager.disableRescaleNormal();
            if(depth)GlStateManager.enableDepth();else GlStateManager.disableDepth();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,lx,ly);
            GlStateManager.color(1,1,1,1);GlStateManager.popMatrix();
            // Later GUI layers (history/friends popups, text) must cover the model, not lose to its depth.
            boolean mask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
            GL11.glDepthMask(true);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glDepthMask(mask);
        }
    }

    /** A proper player head from the downloaded skin image: face texels with the hat layer over. */
    private void drawSkinHead(java.awt.image.BufferedImage image,int x,int y){
        drawFace(image,x,y,16);
    }

    /** Face-only head drawn at any pixel size from the skin's 8x8 face; used for match player rows. */
    static void drawFace(java.awt.image.BufferedImage image,int x,int y,int size){
        if(image==null){drawRect(x,y,x+size,y+size,0xFF3A3A3A);return;}
        float factor=image.getWidth()/64f;
        boolean hat=image.getHeight()>=64;
        float step=size/8f;
        for(int row=0;row<8;row++)for(int col=0;col<8;col++){
            int pixel=image.getRGB(Math.min(image.getWidth()-1,(int)((8+col)*factor+factor/2)),
                Math.min(image.getHeight()-1,(int)((8+row)*factor+factor/2)));
            if(hat){
                int hatPixel=image.getRGB(Math.min(image.getWidth()-1,(int)((40+col)*factor+factor/2)),
                    Math.min(image.getHeight()-1,(int)((8+row)*factor+factor/2)));
                if((hatPixel>>>24)>=16)pixel=hatPixel;
            }
            if((pixel>>>24)<16)continue;
            int x0=x+Math.round(col*step),x1=x+Math.round((col+1)*step);
            int y0=y+Math.round(row*step),y1=y+Math.round((row+1)*step);
            drawRect(x0,y0,x1,y1,pixel|0xFF000000);
        }
    }

    /** Solid black shown while the real skin is still downloading. */
    private ResourceLocation blackSkin(){
        if(blackSkin==null){
            java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(16,16,java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D graphics=image.createGraphics();
            try{graphics.setColor(java.awt.Color.BLACK);graphics.fillRect(0,0,16,16);}
            finally{graphics.dispose();}
            blackSkin=mc.getTextureManager().getDynamicTextureLocation("otl-stats-black",new DynamicTexture(image));
        }
        return blackSkin;
    }

    /** Dynamic texture for one skin image, created on the render thread that draws the preview. */
    private ResourceLocation skinLocation(PlayerStats.Skin skin){
        if(skin==null||skin.image==null)return blackSkin();
        ResourceLocation location=skinTextures.get(skin);
        if(location==null){
            location=mc.getTextureManager().getDynamicTextureLocation(
                "otl-stats-"+queried.toLowerCase(Locale.ROOT)+"-"+(++textureCounter),new DynamicTexture(skin.image));
            skinTextures.put(skin,location);
        }
        return location;
    }

    /** Fabricated preview entity in the player's real skin once the page gave us their UUID. */
    private EntityPlayer model(){
        if(mc.theWorld==null)return null;
        if(stats!=null&&stats.uuid!=null){
            if(preview==null||preview.worldObj!=mc.theWorld||!realPreview){
                final GameProfile profile=new GameProfile(stats.uuid,stats.name!=null?stats.name:queried);
                preview=new EntityOtherPlayerMP(mc.theWorld,profile){
                    @Override public ResourceLocation getLocationSkin(){
                        return skinLocation(selectedSkin());
                    }
                    @Override public String getSkinType(){
                        PlayerStats.Skin skin=selectedSkin();
                        return skin!=null&&skin.slim?"slim":"default";
                    }
                    @Override public int getBrightnessForRender(float partialTicks){return 15728880;}
                };
                preview.setAlwaysRenderNameTag(false);
                realPreview=true;
            }
            return preview;
        }
        if(preview==null||preview.worldObj!=mc.theWorld){
            GameProfile profile=new GameProfile(UUID.nameUUIDFromBytes("otl-stats-loading".getBytes(StandardCharsets.UTF_8)),"Loading...");
            preview=new EntityOtherPlayerMP(mc.theWorld,profile){
                @Override public ResourceLocation getLocationSkin(){return blackSkin();}
                @Override public int getBrightnessForRender(float partialTicks){return 15728880;}
            };
            preview.setAlwaysRenderNameTag(false);
            realPreview=false;
        }
        return preview;
    }
}

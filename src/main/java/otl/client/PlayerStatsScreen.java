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
    private volatile PlayerStats.Stats stats;
    private volatile PlayerStats.Skin skinData;
    private volatile java.util.List<PlayerStats.Skin> history=Collections.emptyList();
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
    private volatile java.util.Map<String,PlayerStats.Skin> friendSkins=new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<PlayerStats.Skin,ResourceLocation> skinTextures=new java.util.IdentityHashMap<>();
    private int selectedSkinIndex,textureCounter;
    private boolean historyOpen,friendsOpen,rotatingModel;
    private int rotX,rotY;
    private float modelYaw=20,modelPitch=-8;
    private long downloadUntil;
    private String downloadMessage="",downloadPath="";
    private EntityPlayer preview;
    private boolean realPreview;
    private static final int LEFT_W=104;
    private static final int OPAQUE_PANEL=(BedrockTokens.SURFACE_PANEL&0xFFFFFF)|0xFF000000;

    PlayerStatsScreen(String queried){this.queried=queried;}

    private int panelW(){return Math.min(width-16,430);}
    private int panelH(){return Math.min(height-16,224);}
    private int panelX(){return (width-panelW())/2;}
    private int panelY(){return (height-panelH())/2;}
    private int topY(){return panelY()+24;}
    private int feetLimit(){return panelY()+panelH()-72;}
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
                    java.util.List<PlayerStats.Skin> remote=PlayerStats.fetchSkinHistory(loaded.uuid,loaded.name!=null?loaded.name:queried);
                    if(!remote.isEmpty())history=PlayerStats.mergeSkinHistory(skin,remote,local);
                }
            }
            catch(Exception e){error=e.getMessage()!=null?e.getMessage():"Could not load stats";}
        },"OTL Player Stats");
        worker.setDaemon(true);
        worker.start();
    }

    private void startFriendSkins(PlayerStats.Stats loaded){
        final java.util.List<PlayerStats.Friend> friends=new ArrayList<>(loaded.friends.subList(0,Math.min(loaded.friends.size(),24)));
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

    private PlayerStats.Skin selectedSkin(){
        java.util.List<PlayerStats.Skin> list=history;
        if(list!=null&&!list.isEmpty())
            return list.get(Math.max(0,Math.min(list.size()-1,selectedSkinIndex)));
        return skinData;
    }

    @Override public boolean doesGuiPauseGame(){return false;}

    public void drawScreen(int mx,int my,float f){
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
        if(shownSkin!=null&&shownSkin.image!=null)drawSkinHead(shownSkin.image,px+8,py+3);
        else KillFeed.head(title,px+8,py+3,1f);
        drawString(fontRendererObj,title,px+26,py+7,BedrockUi.TEXT);
        if(stats!=null){
            int badgeX=px+26+fontRendererObj.getStringWidth(title)+6;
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
            int cxp=px+22,cyp=py+17;
            for(int dy=-4;dy<=4;dy++)for(int dx=-4;dx<=4;dx++){
                int d=dx*dx+dy*dy;
                if(d<=9)drawRect(cxp+dx,cyp+dy,cxp+dx+1,cyp+dy+1,0xFF43B02A);
                else if(d<=16)drawRect(cxp+dx,cyp+dy,cxp+dx+1,cyp+dy+1,0xFFE8E8E8);
            }
        }

        int leftW=LEFT_W;
        int topY=topY(),feetLimit=feetLimit();
        int scale=Math.max(24,Math.min(64,(feetLimit-topY)*5/9));
        // Centre the model (about scale*9/5 px tall, as in VoteScreen) in the space above the name.
        int feetY=topY+((feetLimit-topY)+scale*9/5)/2;
        EntityPlayer model=model();
        if(model!=null)drawModel(model,px+leftW/2,feetY,scale);
        drawCenteredString(fontRendererObj,trim(title,leftW-4),px+leftW/2,feetY+4,BedrockUi.TEXT);
        if(stats!=null&&stats.level>0)
            drawCenteredString(fontRendererObj,"\u00a77Level \u00a7f"+stats.level,px+leftW/2,feetY+14,BedrockUi.MUTED);
        else if(stats!=null)
            drawCenteredString(fontRendererObj,stats.online?"\u00a7aOnline":"\u00a77Offline",px+leftW/2,feetY+14,BedrockUi.MUTED);
        drawHistory(px,mx,my);
        drawDownload(mx,my);

        int rx=px+leftW+8,rw=pw-leftW-16,ry=py+24;
        if(error!=null){
            drawString(fontRendererObj,"\u00a7c"+error,rx,ry+8,BedrockUi.TEXT);
            drawString(fontRendererObj,"\u00a77Press Esc to close.",rx,ry+20,BedrockUi.MUTED);
        }else if(stats==null){
            drawString(fontRendererObj,"Loading stats from oc.tc...",rx,ry+8,BedrockUi.MUTED);
        }else{
            drawSelectors(rx,ry,rw);
            int rowsY=ry+32;
            String[][] rows={
                {"Matches",num(stats.matches)},{"Wins",num(stats.wins)},
                {"Losses",num(stats.losses())},{"Ties",num(stats.ties)},
                {"W/L",ratio(stats.wins,stats.losses())},{"Win Streak",num(stats.winstreak)},
                {"Kills",num(stats.kills)},{"Deaths",num(stats.deaths)},
                {"Assists",num(stats.assists)},{"K/D",ratio(stats.kills,stats.deaths)},
                {"Killstreak",num(stats.killstreak)},{"Arrows Shot",num(stats.arrowsShot)},
                {"Arrows Hit",num(stats.arrowsHit)},{"Accuracy",accuracy()},
                {"Avg Damage",oneDecimal(stats.damageDealt)},{"Avg Bow Dmg",oneDecimal(stats.damageDealtBow)},
                {"Wools",num(stats.wools)},{"Wools Touched",num(stats.woolsTouched)},
                {"Flags",num(stats.flags)},{"Flags Picked",num(stats.flagsPicked)},
                {"Cores",num(stats.cores)},{"Monuments",num(stats.monuments)},
                {"Raindrops",num(stats.raindropsLifetime)},{"Season Drops",num(stats.raindropsSeason)},
                {"Avg Received",oneDecimal(stats.damageReceived)},{"Avg Recv (Bow)",oneDecimal(stats.damageReceivedBow)},
            };
            int colW=rw/2;
            for(int i=0;i<rows.length;i+=2){
                int y=rowsY+(i/2)*10;
                pair(rows[i][0],rows[i][1],rx,y,colW-6);
                pair(rows[i+1][0],rows[i+1][1],rx+colW+2,y,colW-6);
            }
            int footY=rowsY+(rows.length/2)*10+4;
            String last=stats.online?"Last seen: now on "+stats.server
                :stats.lastSeen!=null?"Last seen: "+stats.lastSeen:"Offline";
            String detail=stats.created!=null?"First join: "+stats.created+" \u00b7 "+last:last;
            if(fontRendererObj.getStringWidth(detail)>rw)detail=last; // last seen is never the cut part
            drawString(fontRendererObj,trim("\u00a77"+detail,rw),rx,footY,BedrockUi.MUTED);
            drawFriendsRow(mx,my,rx,py+ph-19,rw);
        }
        if(search!=null){
            search.drawTextBox();
            if(search.getText().isEmpty()&&!search.isFocused())drawSearchHint();
            drawSuggestions(mx,my);
            drawMenu(mx,my);
        }
        if(historyOpen)drawHistoryOverlay(mx,my);
        if(friendsOpen)drawFriendsOverlay(mx,my);
        List<String> tip=null;
        if(historyOpen){
            Object[] hit=hitBox(historyGridBoxes,mx,my);
            if(hit!=null)tip=Collections.singletonList("Click to preview this skin");
        }else if(friendsOpen){
            Object[] hit=hitBox(friendGridBoxes,mx,my);
            if(hit!=null)tip=Collections.singletonList("Open "+hit[4]+"'s stats");
        }else{
            Object[] hit=hitBox(historyBoxes,mx,my);
            if(hit!=null){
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

    /** Small download icon at the top-left of the model, with a brief Saved!/Failed label. */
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
        drawString(fontRendererObj,"Click a skin to preview it",x+w-8-fontRendererObj.getStringWidth("Click a skin to preview it"),y+6,BedrockUi.MUTED);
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
        if(stats==null)return;
        java.util.List<PlayerStats.Friend> friends=stats.friends;
        if(friends.isEmpty())return;
        int limit=Math.min(friends.size(),24);
        int cols=3,rows=Math.min(8,(limit+cols-1)/cols);
        int extra=friends.size()>24?12:0;
        int w=Math.min(width-24,cols*100+12),h=26+rows*20+extra+4;
        int x=(width-w)/2,y=(height-h)/2;
        BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        drawString(fontRendererObj,"Friends",x+8,y+6,BedrockUi.TEXT);
        drawString(fontRendererObj,"Click a player to open stats",x+w-8-fontRendererObj.getStringWidth("Click a player to open stats"),y+6,BedrockUi.MUTED);
        int cellW=(w-12)/cols,cellH=20,show=Math.min(limit,cols*rows);
        for(int i=0;i<show;i++){
            PlayerStats.Friend friend=friends.get(i);
            int cx=x+6+(i%cols)*cellW,cy=y+20+(i/cols)*cellH;
            boolean hot=BedrockUi.hit(mx,my,cx,cy,cellW-4,cellH-2);
            if(hot)BedrockUi.rounded(cx,cy,cellW-4,cellH-2,2,BedrockUi.SLOT);
            drawFriendHead(friend,cx+2,cy+2);
            drawString(fontRendererObj,trim(friend.name,cellW-24),cx+22,cy+6,BedrockUi.TEXT);
            friendGridBoxes.add(new Object[]{cx,cy,cellW-4,cellH-2,friend.name});
        }
        if(friends.size()>24)drawString(fontRendererObj,"\u00a77And "+(friends.size()-24)+" more...",x+8,y+h-13,BedrockUi.MUTED);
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
    private void drawSelectors(int rx,int ry,int rw){
        int boxW=(rw-8)/3;
        String[] labels={
            selectedService()==null?"Global":titleCase(selectedService()),
            selectedSeries()==null?"Any Series":selectedSeries().name,
            selectedFormat()==null?"Any Format":selectedFormat()};
        for(int i=0;i<3;i++){
            int x=rx+i*(boxW+4);
            selBoxes[i]=new int[]{x,ry,boxW,14};
            BedrockUi.rounded(x,ry,boxW,14,3,BedrockUi.SLOT);
            BedrockUi.outline(x,ry,boxW,14,BedrockUi.EDGE);
            drawCenteredString(fontRendererObj,trim(labels[i],boxW-6),x+boxW/2,ry+3,BedrockUi.TEXT);
        }
        String ranked=rankedLine();
        if(ranked!=null)drawString(fontRendererObj,"\u00a76"+ranked,rx,ry+17,BedrockUi.TEXT);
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

    private String rankedLine(){
        if(stats==null||selectedService()==null||!selectedService().equalsIgnoreCase("RANKED"))return null;
        PlayerStats.SeriesOption option=selectedSeries();
        if(option==null)return "Ranked: pick a series";
        String format=selectedFormat();
        int variantId;
        if(format!=null)variantId=option.formatIds.getOrDefault(format,option.id);
        else if(!option.formats.isEmpty())return "Ranked: pick a format";
        else variantId=option.id;
        for(PlayerStats.RankEntry entry:stats.rankings)if(entry.seriesId==variantId){
            String rank=entry.rank==null||entry.rank.isEmpty()?"Unranked":titleCase(entry.rank);
            return "Ranked: "+rank+(entry.rating!=null?" \u00b7 "+entry.rating+" pts":"");
        }
        return "Ranked: Unranked";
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
        BedrockUi.rounded(x,y,w,h,3,BedrockUi.PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        int selected=menuSelected(openMenu);
        for(int i=0;i<visible;i++){
            int index=menuScroll+i,rowY=y+1+i*12;
            if(mx>=x&&mx<x+w&&my>=rowY&&my<rowY+12)drawRect(x+1,rowY,x+w-1,rowY+12,BedrockUi.SLOT);
            drawString(fontRendererObj,trim(options.get(index),w-10),x+5,rowY+2,
                index==selected?BedrockUi.ACCENT:BedrockUi.TEXT);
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

    private void pair(String label,String value,int x,int y,int w){
        int valueW=fontRendererObj.getStringWidth(value);
        String shown=label;
        while(fontRendererObj.getStringWidth(shown)+valueW+4>w&&shown.length()>1)shown=shown.substring(0,shown.length()-1);
        drawString(fontRendererObj,shown,x,y,BedrockUi.MUTED);
        drawString(fontRendererObj,value,x+w-valueW,y,BedrockUi.TEXT);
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

    private void openPlayer(String name){mc.displayGuiScreen(new PlayerStatsScreen(name));}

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
        super.keyTyped(typed,key);
    }

    @Override public void mouseClicked(int mx,int my,int button)throws java.io.IOException{
        if(historyOpen){
            if(button==0){Object[] hit=hitBox(historyGridBoxes,mx,my);if(hit!=null)selectedSkinIndex=(Integer)hit[4];}
            historyOpen=false;return;
        }
        if(friendsOpen){
            if(button==0){
                Object[] hit=hitBox(friendGridBoxes,mx,my);
                if(hit!=null){openPlayer((String)hit[4]);return;}
            }
            friendsOpen=false;return;
        }
        if(button==0)for(Object[] box:suggestionBoxes){
            int x=(Integer)box[0],y=(Integer)box[1],w=(Integer)box[2];
            if(mx>=x&&mx<x+w&&my>=y&&my<y+16){openPlayer((String)box[3]);return;}
        }
        if(button==0&&openMenu>=0)for(int[] row:menuRows)
            if(mx>=row[0]&&mx<row[0]+row[2]&&my>=row[1]&&my<row[1]+12){selectOption(openMenu,row[3]);return;}
        if(button==0){
            Object[] historyHit=hitBox(historyBoxes,mx,my);
            if(historyHit!=null){
                int index=(Integer)historyHit[4];
                if(index<0){historyOpen=true;friendsOpen=false;openMenu=-1;if(search!=null)search.setFocused(false);}
                else selectedSkinIndex=index;
                return;
            }
            if(BedrockUi.hit(mx,my,downloadX(),downloadY(),DOWNLOAD_SIZE,DOWNLOAD_SIZE)){downloadSkin();return;}
            Object[] friendHit=hitBox(friendBoxes,mx,my);
            if(friendHit!=null){
                if(friendHit[4] instanceof Integer){
                    friendsOpen=true;historyOpen=false;openMenu=-1;if(search!=null)search.setFocused(false);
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
        if(image==null){drawRect(x,y,x+16,y+16,0xFF8A8A8A);return;}
        float factor=image.getWidth()/64f;
        boolean hat=image.getHeight()>=64;
        for(int row=0;row<8;row++)for(int col=0;col<8;col++){
            int pixel=image.getRGB(Math.min(image.getWidth()-1,(int)((8+col)*factor+factor/2)),
                Math.min(image.getHeight()-1,(int)((8+row)*factor+factor/2)));
            if(hat){
                int hatPixel=image.getRGB(Math.min(image.getWidth()-1,(int)((40+col)*factor+factor/2)),
                    Math.min(image.getHeight()-1,(int)((8+row)*factor+factor/2)));
                if((hatPixel>>>24)>=16)pixel=hatPixel;
            }
            if((pixel>>>24)<16)continue;
            drawRect(x+col*2,y+row*2,x+col*2+2,y+row*2+2,pixel|0xFF000000);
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

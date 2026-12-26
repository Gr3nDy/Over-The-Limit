package otl.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;

/**
 * Separate match page opened from the /stats match strip: map banner, team scores, a Details
 * card with the top performers, a Damage Dealt bar chart and the oc.tc player stats table.
 * Back arrow returns to /stats; clicking a table header sorts it.
 */
final class PlayerStatsMatchScreen extends GuiScreen {
    private static final String[] HEADS={"Username","Kills","Deaths","Killstreak","Damage Dealt","Damage Received","Arrow Accuracy"};
    private static final String[] HEAD_ICONS={"person","sword","person_off","people","heart","heart_broken","percent"};
    private static final String[] DETAIL_LABELS={"Top Kills","Top Deaths","Top Damage Dealt","Top Damage Received","Top Arrows Shot"};
    private static final String[] DETAIL_ICONS={"sword","person_off","heart","heart_broken","arrow"};
    private static final String[] DETAIL_FIELDS={"kills","deaths","damageDealt","damageReceived","arrowsShot"};
    private static final int ROW_H=10,BAR_MAX=24,HEAD_SIZE=12,HEAD_HOVER=18;

    private final PlayerStats.MatchEntry entry;
    private final PlayerStatsScreen parent;
    private volatile PlayerStats.MatchDetail detail;
    private volatile boolean loaded;
    private boolean started;
    private final Map<String,ResourceLocation> imageTextures=new HashMap<>();
    private final List<int[]> headerBoxes=new ArrayList<>();
    private final List<Object[]> nameBoxes=new ArrayList<>();
    private final List<Object[]> chartHeadBoxes=new ArrayList<>();
    private String chartHoverName,pointerTip,frameHot,growKey;
    private int chartHoverSlot=-1;
    private long chartHoverSince,growSince,frameNow;
    private int[] backBox,prevBox,nextBox;
    private int[] titleBox,mapTitleBox,confirmCopyBox,confirmCancelBox,confirmOpenBox;
    private boolean confirmOpen;
    private static final int OPAQUE_PANEL=(BedrockTokens.SURFACE_PANEL&0xFFFFFF)|0xFF000000;
    private int page,rowsPerPage,sortCol=1;
    private boolean sortDesc=true;
    // Skins fetched per UUID, shared across match pages; tried guards duplicate fetches while one is running.
    private static final Map<UUID,PlayerStats.Skin> HEAD_CACHE=new java.util.concurrent.ConcurrentHashMap<>();
    private static final Set<UUID> HEAD_TRIED=java.util.concurrent.ConcurrentHashMap.newKeySet();

    PlayerStatsMatchScreen(PlayerStats.MatchEntry entry,PlayerStatsScreen parent){
        this.entry=entry;this.parent=parent;
    }

    private int panelW(){return Math.min(width-16,480);}
    private int panelH(){return Math.min(height-8,302);}
    private int panelX(){return (width-panelW())/2;}
    private int panelY(){return (height-panelH())/2;}

    @Override public boolean doesGuiPauseGame(){return false;}

    public void initGui(){
        if(started)return;
        started=true;
        if(entry==null||entry.matchId==null){loaded=true;return;}
        Thread worker=new Thread(()->{
            PlayerStats.MatchDetail fetched=PlayerStats.fetchMatch(entry.matchId);
            String image=fetched!=null?fetched.mapImage:entry.mapImage;
            String full=PlayerStats.mapImageUrl(image,false),thumb=PlayerStats.mapImageUrl(image,true);
            if(full!=null)PlayerStatsScreen.loadImage(full);
            if(thumb!=null&&!PlayerStatsScreen.hasImage(full))PlayerStatsScreen.loadImage(thumb);
            detail=fetched;
            loaded=true;
            if(fetched!=null)startHeads(fetched);
        },"OTL Match Details");
        worker.setDaemon(true);
        worker.start();
    }

    /** Fetches player heads on a daemon thread: top performers first, then the rest of the table. */
    private static void startHeads(PlayerStats.MatchDetail d){
        final Set<UUID> order=new LinkedHashSet<>();
        final Map<UUID,String> names=new HashMap<>();
        for(String field:new String[]{"kills","deaths","damageDealt","damageReceived","arrowsShot"}){
            PlayerStats.MatchPlayer best=topPlayer(d,field);
            if(best!=null&&best.uuid!=null&&order.add(best.uuid))names.put(best.uuid,best.username);
        }
        List<PlayerStats.MatchPlayer> rest=new ArrayList<>(d.players);
        rest.sort((a,b)->Long.compare(b.kills,a.kills));
        for(PlayerStats.MatchPlayer p:rest)if(p.uuid!=null&&order.add(p.uuid))names.put(p.uuid,p.username);
        if(order.isEmpty())return;
        Thread worker=new Thread(()->{
            for(UUID id:order){
                if(!HEAD_TRIED.add(id))continue;
                PlayerStats.Skin skin=PlayerStats.fetchSkin(id,names.get(id));
                if(skin!=null)HEAD_CACHE.put(id,skin);
                else HEAD_TRIED.remove(id);
            }
        },"OTL Match Heads");
        worker.setDaemon(true);
        worker.start();
    }

    private static PlayerStats.MatchPlayer topPlayer(PlayerStats.MatchDetail d,String field){
        PlayerStats.MatchPlayer best=null;
        double bestValue=-1;
        for(PlayerStats.MatchPlayer p:d.players){
            double value;
            switch(field){
                case "kills":value=p.kills;break;
                case "deaths":value=p.deaths;break;
                case "damageDealt":value=p.damageDealt;break;
                case "damageReceived":value=p.damageReceived;break;
                default:value=p.arrowsShot;break;
            }
            if(value>bestValue){bestValue=value;best=p;}
        }
        return best;
    }

    private static java.awt.image.BufferedImage headImage(PlayerStats.MatchPlayer p){
        if(p==null||p.uuid==null)return null;
        PlayerStats.Skin skin=HEAD_CACHE.get(p.uuid);
        return skin==null?null:skin.image;
    }

    private void back(){
        mc.displayGuiScreen(parent!=null?parent:new PlayerStatsScreen(mc.thePlayer==null?"":mc.thePlayer.getName()));
    }

    /** Public oc.tc match page URL; null when the id is missing or not URL-safe. */
    static String matchUrl(String id){
        if(id==null||!id.matches("[A-Za-z0-9_-]+"))return null;
        return "https://oc.tc/matches/"+id;
    }

    private String currentId(){
        PlayerStats.MatchDetail d=detail;
        return d!=null&&d.matchId!=null?d.matchId:(entry!=null?entry.matchId:null);
    }

    @Override public void drawScreen(int mx,int my,float f){
        backBox=null;prevBox=null;nextBox=null;titleBox=null;mapTitleBox=null;
        confirmCopyBox=null;confirmCancelBox=null;confirmOpenBox=null;
        nameBoxes.clear();chartHeadBoxes.clear();
        chartHoverName=null;pointerTip=null;frameHot=null;frameNow=System.currentTimeMillis();
        drawRect(0,0,width,height,0x80101010);
        int px=panelX(),py=panelY(),pw=panelW(),ph=panelH();
        BedrockUi.rounded(px,py,pw,ph,4,BedrockUi.PANEL);
        BedrockUi.outline(px,py,pw,ph,BedrockUi.EDGE);
        backBox=new int[]{px+8,py+6,14,14};
        boolean backHot=BedrockUi.hit(mx,my,backBox[0],backBox[1],backBox[2],backBox[3]);
        BedrockUi.rounded(backBox[0],backBox[1],14,14,3,backHot?0xFF2C3444:BedrockUi.SLOT);
        BedrockUi.outline(backBox[0],backBox[1],14,14,backHot?BedrockUi.ACCENT:BedrockUi.EDGE);
        PlayerStatsScreen.drawIcon("chevron_left",backBox[0]+3,backBox[1]+3,backHot?BedrockUi.ACCENT:BedrockUi.TEXT);
        PlayerStats.MatchDetail d=detail;
        String id=d!=null&&d.matchId!=null?d.matchId:(entry!=null&&entry.matchId!=null?entry.matchId:"?");
        String headerText="Match #"+id;
        int titleMax=Math.max(20,px+pw-10-(px+28));
        boolean linkable=matchUrl(currentId())!=null;
        boolean titleHot=linkable&&!confirmOpen&&BedrockUi.hit(mx,my,px+28,py+5,titleMax,14);
        drawGrown(headerText,px+28,py+13,titleMax,hoverGrow("title",titleHot),
            titleHot?BedrockUi.ACCENT:BedrockUi.TEXT);
        if(linkable)titleBox=new int[]{px+28,py+5,titleMax,14};
        if(titleHot)pointerTip="Open match in browser";
        drawRect(px+8,py+22,px+pw-8,py+23,BedrockUi.EDGE);
        if(d==null){
            String msg=loaded?"Could not load match details.":"Loading match details...";
            drawString(fontRendererObj,msg,px+12,py+34,loaded?0xFFFF7B7B:BedrockUi.MUTED);
            if(entry!=null){
                drawString(fontRendererObj,entry.resultLabel()+" - "+entry.map,px+12,py+46,BedrockUi.TEXT);
                drawString(fontRendererObj,entry.relativeTime(),px+12,py+58,BedrockUi.MUTED);
            }
            super.drawScreen(mx,my,f);
            if(confirmOpen)drawConfirm(mx,my);
            return;
        }
        drawMatch(d,px,py,pw,mx,my);
        if(frameHot==null)growKey=null;
        super.drawScreen(mx,my,f);
        if(chartHoverName!=null&&!confirmOpen)drawChartNameTag(chartHoverName,mx,my);
        if(pointerTip!=null&&!confirmOpen)drawTooltip(pointerTip,mx,my);
        if(confirmOpen)drawConfirm(mx,my);
    }

    /** Name tag above a hovered chart head; stays inside the match panel. */
    private void drawChartNameTag(String name,int mx,int my){
        int tw=fontRendererObj.getStringWidth(name);
        int w=tw+8,h=11;
        int x=Math.max(panelX()+2,Math.min(panelX()+panelW()-w-2,mx-w/2));
        int y=Math.max(panelY()+2,my-HEAD_HOVER/2-h-4);
        BedrockUi.rounded(x,y,w,h,2,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.ACCENT);
        drawString(fontRendererObj,name,x+4,y+2,BedrockUi.TEXT);
    }

    /** Small cursor tooltip for clickable links, kept inside the match panel. */
    private void drawTooltip(String text,int mx,int my){
        int tw=fontRendererObj.getStringWidth(text);
        int w=tw+8,h=11;
        int x=Math.max(panelX()+2,Math.min(panelX()+panelW()-w-2,mx-w/2));
        int y=my+12;
        if(y+h>panelY()+panelH()-2)y=my-14;
        BedrockUi.rounded(x,y,w,h,2,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.ACCENT);
        drawString(fontRendererObj,text,x+4,y+2,BedrockUi.TEXT);
    }

    /** 0..1 growth of the hovered element, eased over 140ms like the chart heads. */
    private float hoverGrow(String key,boolean hot){
        if(!hot)return 0f;
        frameHot=key;
        if(!key.equals(growKey)){growKey=key;growSince=frameNow;}
        return Math.min(1f,(frameNow-growSince)/140f);
    }

    /** Draws text left-aligned around yCenter, growing to 1.2x while hovered and staying inside maxW. */
    private void drawGrown(String text,int x,int yCenter,int maxW,float grow,int color){
        int tw=fontRendererObj.getStringWidth(text);
        if(tw<=0||maxW<=0)return;
        float scale=1f+0.2f*grow;
        if(tw*scale>maxW)scale=Math.max(1f,(float)maxW/tw);
        if(scale<=1.01f){
            PlayerStatsScreen.drawFitted(fontRendererObj,text,x,yCenter-4,maxW,color,false);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x,yCenter-4f*scale,0f);
        GlStateManager.scale(scale,scale,1f);
        fontRendererObj.drawString(text,0,0,color,true);
        GlStateManager.popMatrix();
        GlStateManager.color(1f,1f,1f,1f);
    }

    /** Modal asking whether to open the match page on oc.tc; includes Copy Link. */
    private void drawConfirm(int mx,int my){
        String url=matchUrl(currentId());
        if(url==null){confirmOpen=false;return;}
        drawRect(0,0,width,height,0x66000000);
        int w=Math.min(width-24,260),h=72;
        int x=(width-w)/2,y=(height-h)/2;
        BedrockUi.rounded(x,y,w,h,4,OPAQUE_PANEL);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        drawString(fontRendererObj,"Open match in browser?",x+10,y+8,BedrockUi.TEXT);
        PlayerStatsScreen.drawFitted(fontRendererObj,url,x+10,y+22,w-20,BedrockUi.MUTED,false);
        // Footer buttons in order: Open, Copy Link, Cancel.
        int gap=6,bw=(w-20-gap*2)/3,bh=14,by=y+h-22,bx=x+10;
        confirmOpenBox=new int[]{bx,by,bw,bh};
        boolean openHot=BedrockUi.hit(mx,my,bx,by,bw,bh);
        BedrockUi.rounded(bx,by,bw,bh,2,openHot?0x4059B36B:BedrockUi.SLOT);
        BedrockUi.outline(bx,by,bw,bh,openHot?BedrockUi.ACCENT:BedrockUi.EDGE);
        drawCenteredString(fontRendererObj,"Open",bx+bw/2,by+3,openHot?BedrockUi.ACCENT:BedrockUi.TEXT);
        int cx=bx+bw+gap;
        confirmCopyBox=new int[]{cx,by,bw,bh};
        boolean copyHot=BedrockUi.hit(mx,my,cx,by,bw,bh);
        BedrockUi.rounded(cx,by,bw,bh,2,copyHot?0xFF2C3444:BedrockUi.SLOT);
        BedrockUi.outline(cx,by,bw,bh,copyHot?BedrockUi.ACCENT:BedrockUi.EDGE);
        drawCenteredString(fontRendererObj,"Copy Link",cx+bw/2,by+3,copyHot?BedrockUi.ACCENT:BedrockUi.TEXT);
        int clx=cx+bw+gap;
        boolean closeHot=BedrockUi.hit(mx,my,clx,by,bw,bh);
        BedrockUi.rounded(clx,by,bw,bh,2,closeHot?0xFF2C3444:BedrockUi.SLOT);
        BedrockUi.outline(clx,by,bw,bh,closeHot?BedrockUi.ACCENT:BedrockUi.EDGE);
        drawCenteredString(fontRendererObj,"Cancel",clx+bw/2,by+3,closeHot?BedrockUi.ACCENT:BedrockUi.TEXT);
    }

    private void drawMatch(PlayerStats.MatchDetail d,int px,int py,int pw,int mx,int my){
        int x0=px+10,iw=pw-20,top=py+27,bw=140,bh=72;
        String image=d.mapImage!=null?d.mapImage:(entry!=null?entry.mapImage:null);
        String full=PlayerStats.mapImageUrl(image,false),thumb=PlayerStats.mapImageUrl(image,true);
        if(!PlayerStatsScreen.drawCachedImage(mc,imageTextures,full,x0,top,bw,bh)
            &&!PlayerStatsScreen.drawCachedImage(mc,imageTextures,thumb,x0,top,bw,bh)){
            BedrockUi.rounded(x0,top,bw,bh,3,BedrockUi.INSET);
            BedrockUi.outline(x0,top,bw,bh,BedrockUi.EDGE);
            PlayerStatsScreen.drawIcon("gamepad",x0+(bw-8)/2,top+(bh-8)/2,BedrockUi.DIM);
        }
        int ix=x0+bw+10,iw2=Math.max(80,x0+iw-ix);
        boolean linkable=matchUrl(currentId())!=null;
        boolean mapHot=linkable&&!confirmOpen&&BedrockUi.hit(mx,my,ix,top,iw2,10);
        drawGrown(d.map==null?"Unknown map":d.map,ix,top+5,iw2,hoverGrow("map",mapHot),
            mapHot?BedrockUi.ACCENT:BedrockUi.TEXT);
        if(linkable)mapTitleBox=new int[]{ix,top,iw2,10};
        if(mapHot)pointerTip="Open match in browser";
        StringBuilder meta=new StringBuilder();
        if(d.series!=null&&!d.series.isEmpty())meta.append(d.series);
        if(d.format!=null&&!d.format.isEmpty()&&(meta.length()==0||!meta.toString().endsWith(d.format)))meta.append(meta.length()>0?" - ":" ").append(d.format);
        if(d.service!=null&&!d.service.isEmpty())meta.append(meta.length()>0?" - ":"").append(titleCase(d.service));
        PlayerStatsScreen.drawFitted(fontRendererObj,meta.toString(),ix,top+13,iw2,BedrockUi.MUTED,false);
        String when="Played: "+d.whenText()+" - "+d.durationText();
        PlayerStatsScreen.drawFitted(fontRendererObj,when,ix,top+25,iw2,BedrockUi.MUTED,false);
        String winner=d.teams.isEmpty()
            ?(d.winnerUsername!=null?"Winner: "+d.winnerUsername:"FFA")
            :"Winner: "+d.winnerLabel();
        PlayerStatsScreen.drawFitted(fontRendererObj,winner,ix,top+37,iw2,BedrockUi.TEXT,false);
        // Team score chips or the FFA winner sit under the winner line, wrapping once.
        int chipY=top+50,rowsUsed=1;
        if(d.teams.isEmpty()){
            String ffa=d.winnerUsername!=null?"FFA - won by "+d.winnerUsername:"FFA";
            drawChip(ix,chipY,fontRendererObj.getStringWidth(ffa)+12,ffa,0xFF55B36B,true,mx,my);
        }else{
            int cx=ix;
            for(int i=0;i<d.teams.size();i++){
                PlayerStats.MatchTeam team=d.teams.get(i);
                String text=team.name+" "+team.shownScore(d.winnerTeamId);
                int chipW=fontRendererObj.getStringWidth(text)+12;
                if(cx>ix&&cx+chipW>ix+iw2){
                    if(rowsUsed>=2){drawString(fontRendererObj,"+"+(d.teams.size()-i)+" more",cx,chipY+1,BedrockUi.MUTED);break;}
                    cx=ix;chipY+=11;rowsUsed=2;
                }
                drawChip(cx,chipY,chipW,text,team.color,team.teamId==d.winnerTeamId,mx,my);
                cx+=chipW+4;
            }
        }
        // Details card on the left and Damage Dealt bar chart on the right, like the site.
        int midY=top+76,dw=(iw-8)/2;
        drawDetails(x0,midY,dw,d,mx,my);
        drawDamageChart(x0+dw+8,midY,iw-dw-8,d,mx,my);
        drawPlayers(d,x0,iw,midY+66,mx,my);
    }

    private void drawChip(int x,int y,int w,String text,int color,boolean winner,int mx,int my){
        boolean hot=BedrockUi.hit(mx,my,x,y,w,10);
        BedrockUi.rounded(x,y,w,10,2,winner?0x4059B36B:BedrockUi.SLOT);
        BedrockUi.outline(x,y,w,10,hot?BedrockUi.ACCENT:(color&0xFFFFFF)|0xFF000000);
        drawRect(x+2,y+2,x+4,y+8,color|0xFF000000);
        drawString(fontRendererObj,text,x+6,y+1,winner?BedrockUi.TEXT:BedrockUi.MUTED);
    }

    /** Details card: the site's five top-performer rows, each with an icon, label, head, name and value. */
    private void drawDetails(int x,int y,int w,PlayerStats.MatchDetail d,int mx,int my){
        int h=62;
        BedrockUi.rounded(x,y,w,h,2,BedrockUi.SLOT);
        BedrockUi.outline(x,y,w,h,BedrockUi.EDGE);
        PlayerStatsScreen.drawIcon("info",x+5,y+3,BedrockUi.ACCENT);
        drawString(fontRendererObj,"Details",x+16,y+2,BedrockUi.TEXT);
        for(int i=0;i<DETAIL_LABELS.length;i++){
            int rowY=y+12+i*10,right=x+w-4;
            BedrockUi.rounded(x+2,rowY,w-4,9,1,i%2==0?BedrockUi.INSET:0x661A1D24);
            PlayerStatsScreen.drawIcon(DETAIL_ICONS[i],x+6,rowY,BedrockUi.TEXT);
            String label=DETAIL_LABELS[i];
            drawString(fontRendererObj,label,x+17,rowY+1,BedrockUi.MUTED);
            PlayerStats.MatchPlayer best=topPlayer(d,DETAIL_FIELDS[i]);
            if(best==null)continue;
            String text=best.username+" - "+detailValue(best,DETAIL_FIELDS[i]);
            int tw=fontRendererObj.getStringWidth(text);
            int labelEnd=x+17+fontRendererObj.getStringWidth(label)+4;
            int maxW=Math.max(16,right-labelEnd-10);
            float scale=tw>maxW?(float)maxW/tw:1f;
            int drawnW=Math.round(tw*scale);
            int headX=right-drawnW-10;
            boolean hot=BedrockUi.hit(mx,my,headX,rowY,10+drawnW,9);
            if(hot)BedrockUi.outline(headX-1,rowY,12+drawnW,9,BedrockUi.ACCENT);
            PlayerStatsScreen.drawFace(headImage(best),headX,rowY,8);
            PlayerStatsScreen.drawFitted(fontRendererObj,text,headX+10,rowY+1,maxW,hot?BedrockUi.ACCENT:BedrockUi.TEXT,false);
            nameBoxes.add(new Object[]{headX,rowY,10+drawnW,9,best.username});
        }
    }

    private static String detailValue(PlayerStats.MatchPlayer p,String field){
        switch(field){
            case "kills":return String.valueOf(p.kills);
            case "deaths":return String.valueOf(p.deaths);
            case "damageDealt":return trimDecimal(p.damageDealt/2,2)+"\u2665";
            case "damageReceived":return trimDecimal(p.damageReceived/2,2)+"\u2665";
            default:return String.valueOf(p.arrowsShot);
        }
    }

    /** Bar chart of the top ten players by damage dealt: value, head and a team-coloured bar. */
    private void drawDamageChart(int x,int y,int w,PlayerStats.MatchDetail d,int mx,int my){
        PlayerStatsScreen.drawIcon("heart",x+1,y+3,BedrockUi.ACCENT);
        drawString(fontRendererObj,"Damage Dealt",x+12,y+2,BedrockUi.TEXT);
        if(d.players.isEmpty())return;
        List<PlayerStats.MatchPlayer> top=new ArrayList<>(d.players);
        top.sort((a,b)->Double.compare(b.damageDealt,a.damageDealt));
        if(top.size()>10)top=top.subList(0,10);
        double max=top.get(0).damageDealt;
        if(max<=0)max=1;
        int bottom=y+60,slotW=w/10,count=top.size();
        int[] centers=new int[count],tops=new int[count];
        for(int i=0;i<count;i++){
            PlayerStats.MatchPlayer p=top.get(i);
            int scx=x+i*slotW+slotW/2;
            int barH=(int)Math.round(p.damageDealt/max*BAR_MAX);
            barH=Math.max(2,Math.min(BAR_MAX,barH));
            int barTop=bottom-barH;
            centers[i]=scx;tops[i]=barTop;
            drawRect(scx-6,barTop,scx+6,bottom,teamColor(d,p));
            drawTinyCentered(trimDecimal(p.damageDealt/2,1),scx,barTop-18,0.5f,BedrockUi.TEXT);
        }
        int hover=-1;
        if(!confirmOpen){
            for(int i=count-1;i>=0;i--){
                if(BedrockUi.hit(mx,my,centers[i]-HEAD_HOVER/2,tops[i]-HEAD_HOVER+3,HEAD_HOVER,HEAD_HOVER)){
                    hover=i;break;
                }
            }
        }
        long now=System.currentTimeMillis();
        if(hover>=0&&hover!=chartHoverSlot){chartHoverSlot=hover;chartHoverSince=now;}
        float grow=hover<0?0f:Math.min(1f,(now-chartHoverSince)/140f);
        for(int i=0;i<count;i++){
            PlayerStats.MatchPlayer p=top.get(i);
            boolean hot=i==hover;
            int size=hot?Math.round(HEAD_SIZE+(HEAD_HOVER-HEAD_SIZE)*grow):HEAD_SIZE;
            int hx=centers[i]-size/2,hy=tops[i]-6-size/2;
            PlayerStatsScreen.drawFace(headImage(p),hx,hy,size);
            if(hot){
                BedrockUi.outline(hx-1,hy-1,size+2,size+2,BedrockUi.ACCENT);
                chartHoverName=p.username;
            }
            chartHeadBoxes.add(new Object[]{centers[i]-HEAD_HOVER/2,tops[i]-HEAD_HOVER+3,HEAD_HOVER,HEAD_HOVER,p});
        }
        if(hover<0)chartHoverSlot=-1;
    }

    private static int teamColor(PlayerStats.MatchDetail d,PlayerStats.MatchPlayer p){
        if(p.teamId!=null)for(PlayerStats.MatchTeam team:d.teams)if(team.teamId==p.teamId)return team.color|0xFF000000;
        if(d.winnerUsername!=null&&d.winnerUsername.equalsIgnoreCase(p.username))return 0xFF55B36B;
        return 0xFF3B82F6;
    }

    private void drawCell(String text,int cx,int colW,int y){
        int tw=fontRendererObj.getStringWidth(text);
        if(tw<=colW-4)drawString(fontRendererObj,text,cx+(colW-tw)/2,y,BedrockUi.TEXT);
        else PlayerStatsScreen.drawFitted(fontRendererObj,text,cx+colW/2,y,colW-4,BedrockUi.TEXT,true);
    }

    private static String accuracy(PlayerStats.MatchPlayer p){
        return String.format(Locale.US,"%.1f%%",p.arrowsShot==0?0.0:100.0*p.arrowsHit/p.arrowsShot);
    }

    private static double accuracyRate(PlayerStats.MatchPlayer p){
        return p.arrowsShot==0?0.0:(double)p.arrowsHit/p.arrowsShot;
    }

    private static int compareField(PlayerStats.MatchPlayer a,PlayerStats.MatchPlayer b,int col){
        switch(col){
            case 1:return Long.compare(a.kills,b.kills);
            case 2:return Long.compare(a.deaths,b.deaths);
            case 3:return Long.compare(a.killstreak,b.killstreak);
            case 4:return Double.compare(a.damageDealt,b.damageDealt);
            case 5:return Double.compare(a.damageReceived,b.damageReceived);
            case 6:return Double.compare(accuracyRate(a),accuracyRate(b));
            default:return a.username.compareToIgnoreCase(b.username);
        }
    }

    static List<PlayerStats.MatchPlayer> sortedPlayers(PlayerStats.MatchDetail d,int col,boolean desc){
        List<PlayerStats.MatchPlayer> list=new ArrayList<>(d.players);
        list.sort((a,b)->{
            int r=compareField(a,b,col);
            if(r==0)r=a.username.compareToIgnoreCase(b.username);
            return desc?-r:r;
        });
        return list;
    }

    /** Header widths from the measured labels with icons and arrows; shrinks evenly to fit the panel. */
    private int[] columnWidths(int iw){
        int n=HEADS.length;
        int[] desired=new int[n];
        desired[0]=118;
        int sum=0;
        for(int i=1;i<n;i++){
            desired[i]=8+2+fontRendererObj.getStringWidth(HEADS[i])+9+4;
            sum+=desired[i];
        }
        sum+=desired[0];
        int[] widths=new int[n];
        if(sum<=iw){
            System.arraycopy(desired,0,widths,0,n);
            widths[0]+=iw-sum;
        }else{
            float scale=iw/(float)sum;
            int used=0;
            for(int i=0;i<n;i++){widths[i]=(int)Math.floor(desired[i]*scale);used+=widths[i];}
            widths[n-1]+=iw-used;
        }
        return widths;
    }

    private void drawPlayers(PlayerStats.MatchDetail d,int x0,int iw,int headerY,int mx,int my){
        List<PlayerStats.MatchPlayer> list=sortedPlayers(d,sortCol,sortDesc);
        int[] widths=columnWidths(iw);
        headerBoxes.clear();
        int colX=x0;
        for(int i=0;i<HEADS.length;i++){
            int colW=widths[i];
            boolean sorted=sortCol==i;
            boolean hot=BedrockUi.hit(mx,my,colX,headerY,colW,10);
            if(hot)drawRect(colX,headerY-1,colX+colW,headerY+10,0x22FFFFFF);
            String label=HEADS[i];
            int tw=fontRendererObj.getStringWidth(label);
            int textMax=Math.max(8,colW-10-9);
            float scale=tw>textMax?(float)textMax/tw:1f;
            int shownW=Math.round(tw*scale);
            int contentW=10+shownW+(sorted?9:0);
            int gx=colX+Math.max(0,(colW-contentW)/2);
            int color=sorted||hot?BedrockUi.ACCENT:BedrockUi.MUTED;
            PlayerStatsScreen.drawIcon(HEAD_ICONS[i],gx,headerY+1,color);
            PlayerStatsScreen.drawFitted(fontRendererObj,label,gx+10,headerY,textMax,color,false);
            if(sorted)PlayerStatsScreen.drawIcon(sortDesc?"chevron_down":"chevron_up",gx+10+shownW+1,headerY+1,BedrockUi.ACCENT);
            headerBoxes.add(new int[]{i,colX,headerY,colW,10});
            colX+=colW;
        }
        drawRect(x0,headerY+10,x0+iw,headerY+11,BedrockUi.EDGE);
        int rowsY=headerY+10;
        if(list.isEmpty()){
            drawString(fontRendererObj,"No player statistics for this match.",x0+8,rowsY+4,BedrockUi.MUTED);
            return;
        }
        rowsPerPage=Math.max(1,(panelY()+panelH()-18-rowsY)/ROW_H);
        int pages=(list.size()+rowsPerPage-1)/rowsPerPage;
        page=Math.max(0,Math.min(page,pages-1));
        int start=page*rowsPerPage,end=Math.min(list.size(),start+rowsPerPage);
        for(int row=start;row<end;row++){
            PlayerStats.MatchPlayer p=list.get(row);
            int ry=rowsY+(row-start)*ROW_H;
            int teamColor=0,teamId=p.teamId==null?Integer.MIN_VALUE:p.teamId;
            for(PlayerStats.MatchTeam team:d.teams)if(team.teamId==teamId){teamColor=team.color;break;}
            if(BedrockUi.hit(mx,my,x0,ry-1,iw,ROW_H))drawRect(x0,ry-1,x0+iw,ry+ROW_H-1,0x22FFFFFF);
            int cx=x0;
            if(teamColor!=0)drawRect(cx+1,ry+1,cx+3,ry+9,teamColor|0xFF000000);
            int headX=teamColor!=0?cx+4:cx+2;
            boolean nameHot=BedrockUi.hit(mx,my,x0,ry-1,widths[0],ROW_H);
            PlayerStatsScreen.drawFace(headImage(p),headX,ry+1,8);
            drawGrown(p.username,headX+10,ry+4,widths[0]-(headX+10-x0)-2,
                hoverGrow("name:"+p.username,nameHot),nameHot?BedrockUi.ACCENT:BedrockUi.TEXT);
            nameBoxes.add(new Object[]{x0,ry-1,widths[0],ROW_H,p.username});
            cx+=widths[0];
            String[] values={String.valueOf(p.kills),String.valueOf(p.deaths),String.valueOf(p.killstreak),
                trimDecimal(p.damageDealt/2,1)+"\u2665",trimDecimal(p.damageReceived/2,1)+"\u2665",accuracy(p)};
            for(int i=0;i<values.length;i++){
                drawCell(values[i],cx,widths[i+1],ry);
                cx+=widths[i+1];
            }
        }
        if(pages>1){
            int fy=panelY()+panelH()-15,bw=42,bh=12;
            drawCenteredString(fontRendererObj,"Page "+(page+1)+" / "+pages,x0+iw/2,fy+2,BedrockUi.MUTED);
            boolean prev=page>0,next=page<pages-1;
            boolean prevHot=prev&&BedrockUi.hit(mx,my,x0,fy,bw,bh);
            boolean nextHot=next&&BedrockUi.hit(mx,my,x0+iw-bw,fy,bw,bh);
            BedrockUi.rounded(x0,fy,bw,bh,2,prevHot?0xFF2C3444:BedrockUi.PANEL);
            BedrockUi.outline(x0,fy,bw,bh,prevHot?BedrockUi.ACCENT:BedrockUi.EDGE);
            drawCenteredString(fontRendererObj,"Prev",x0+bw/2,fy+2,prev?(prevHot?BedrockUi.ACCENT:BedrockUi.TEXT):BedrockUi.DIM);
            if(prev)prevBox=new int[]{x0,fy,bw,bh};
            BedrockUi.rounded(x0+iw-bw,fy,bw,bh,2,nextHot?0xFF2C3444:BedrockUi.PANEL);
            BedrockUi.outline(x0+iw-bw,fy,bw,bh,nextHot?BedrockUi.ACCENT:BedrockUi.EDGE);
            drawCenteredString(fontRendererObj,"Next",x0+iw-bw/2,fy+2,next?(nextHot?BedrockUi.ACCENT:BedrockUi.TEXT):BedrockUi.DIM);
            if(next)nextBox=new int[]{x0+iw-bw,fy,bw,bh};
        }
    }

    private void selectSort(int col){
        if(sortCol==col)sortDesc=!sortDesc;
        else{sortCol=col;sortDesc=col!=0;}
        page=0;
    }

    /** Tiny scaled text centred on cx, for values above the chart bars. */
    private void drawTinyCentered(String text,int cx,int y,float scale,int color){
        if(text==null||text.isEmpty())return;
        int tw=fontRendererObj.getStringWidth(text);
        GlStateManager.pushMatrix();
        GlStateManager.scale(scale,scale,1f);
        fontRendererObj.drawString(text,Math.round((cx-tw*scale*0.5f)/scale),Math.round(y/scale),color,true);
        GlStateManager.popMatrix();
    }

    /** Rounds to the given places and drops trailing zeros, like the site's match numbers. */
    static String trimDecimal(double value,int places){
        double rounded=Math.round(value*Math.pow(10,places))/Math.pow(10,places);
        String s=String.format(Locale.US,"%."+places+"f",rounded);
        if(places>0&&s.indexOf('.')>=0){
            while(s.endsWith("0"))s=s.substring(0,s.length()-1);
            if(s.endsWith("."))s=s.substring(0,s.length()-1);
        }
        return s;
    }

    private static String titleCase(String s){
        return s==null||s.isEmpty()?s:Character.toUpperCase(s.charAt(0))+s.substring(1).toLowerCase(Locale.ROOT);
    }

    @Override protected void keyTyped(char typed,int key)throws java.io.IOException{
        if(key==Keyboard.KEY_ESCAPE&&confirmOpen){confirmOpen=false;return;}
        super.keyTyped(typed,key);
    }

    @Override public void mouseClicked(int mx,int my,int button)throws java.io.IOException{
        if(confirmOpen){
            if(button==0){
                String url=matchUrl(currentId());
                if(confirmCopyBox!=null&&BedrockUi.hit(mx,my,confirmCopyBox[0],confirmCopyBox[1],confirmCopyBox[2],confirmCopyBox[3])){
                    if(url!=null)setClipboardString(url);
                    confirmOpen=false;
                    return;
                }
                if(confirmOpenBox!=null&&BedrockUi.hit(mx,my,confirmOpenBox[0],confirmOpenBox[1],confirmOpenBox[2],confirmOpenBox[3])){
                    confirmOpen=false;
                    if(url!=null)VoteScreen.openURL(url);
                    return;
                }
            }
            confirmOpen=false;return;
        }
        if(button==0){
            boolean titleHit=(titleBox!=null&&BedrockUi.hit(mx,my,titleBox[0],titleBox[1],titleBox[2],titleBox[3]))
                ||(mapTitleBox!=null&&BedrockUi.hit(mx,my,mapTitleBox[0],mapTitleBox[1],mapTitleBox[2],mapTitleBox[3]));
            if(titleHit&&matchUrl(currentId())!=null){confirmOpen=true;return;}
            if(backBox!=null&&BedrockUi.hit(mx,my,backBox[0],backBox[1],backBox[2],backBox[3])){back();return;}
            if(prevBox!=null&&BedrockUi.hit(mx,my,prevBox[0],prevBox[1],prevBox[2],prevBox[3])){page--;return;}
            if(nextBox!=null&&BedrockUi.hit(mx,my,nextBox[0],nextBox[1],nextBox[2],nextBox[3])){page++;return;}
            for(Object[] ch:chartHeadBoxes){
                int cx=(Integer)ch[0],cy=(Integer)ch[1],cw=(Integer)ch[2],chh=(Integer)ch[3];
                PlayerStats.MatchPlayer player=(PlayerStats.MatchPlayer)ch[4];
                if(BedrockUi.hit(mx,my,cx,cy,cw,chh)&&PlayerStats.validName(player.username)){
                    mc.displayGuiScreen(new PlayerStatsScreen(player.username,this));
                    return;
                }
            }
            for(Object[] nb:nameBoxes){
                int nx=(Integer)nb[0],ny=(Integer)nb[1],nw=(Integer)nb[2],nh=(Integer)nb[3];
                String name=(String)nb[4];
                if(BedrockUi.hit(mx,my,nx,ny,nw,nh)&&PlayerStats.validName(name)){
                    mc.displayGuiScreen(new PlayerStatsScreen(name,this));
                    return;
                }
            }
            for(int[] hb:headerBoxes)if(BedrockUi.hit(mx,my,hb[1],hb[2],hb[3],hb[4])){selectSort(hb[0]);return;}
        }
        super.mouseClicked(mx,my,button);
    }
}

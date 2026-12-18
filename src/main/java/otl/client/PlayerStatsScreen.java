package otl.client;

import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

/**
 * /stats [player]: the player's full body on the left, their oc.tc overall stats on the right.
 * The fetch runs on a daemon thread; the screen just polls the volatile result while drawing.
 */
final class PlayerStatsScreen extends GuiScreen {
    private static final ResourceLocation STEVE=new ResourceLocation("textures/entity/steve.png");
    private final String queried;
    private volatile PlayerStats.Stats stats;
    private volatile String error;
    private boolean started;
    private EntityPlayer preview;
    private boolean realPreview;

    PlayerStatsScreen(String queried){this.queried=queried;}

    public void initGui(){
        if(started)return;
        started=true;
        Thread worker=new Thread(()->{
            try{stats=PlayerStats.fetch(queried);}
            catch(Exception e){error=e.getMessage()!=null?e.getMessage():"Could not load stats";}
        },"OTL Player Stats");
        worker.setDaemon(true);
        worker.start();
    }

    @Override public boolean doesGuiPauseGame(){return false;}

    public void drawScreen(int mx,int my,float f){
        drawRect(0,0,width,height,0x80101010);
        int pw=Math.min(width-16,364),ph=Math.min(height-16,224);
        int px=(width-pw)/2,py=(height-ph)/2;
        BedrockUi.rounded(px,py,pw,ph,4,BedrockUi.PANEL);
        BedrockUi.outline(px,py,pw,ph,BedrockUi.EDGE);
        String title=stats!=null&&stats.name!=null?stats.name:queried;
        drawCenteredString(fontRendererObj,title,width/2,py+6,BedrockUi.TEXT);
        drawRect(px+8,py+16,px+pw-8,py+17,BedrockUi.EDGE);

        int leftW=104;
        int topY=py+24,feetLimit=py+ph-36;
        int scale=Math.max(24,Math.min(64,(feetLimit-topY)*5/9));
        // Centre the model (about scale*9/5 px tall, as in VoteScreen) in the space above the name.
        int feetY=topY+((feetLimit-topY)+scale*9/5)/2;
        EntityPlayer model=model();
        if(model!=null)GuiInventory.drawEntityOnScreen(px+leftW/2,feetY,scale,0,0,model);
        drawCenteredString(fontRendererObj,trim(title,leftW-4),px+leftW/2,feetY+4,BedrockUi.TEXT);
        if(stats!=null&&stats.level>0)
            drawCenteredString(fontRendererObj,"\u00a77Level \u00a7f"+stats.level,px+leftW/2,feetY+14,BedrockUi.MUTED);
        else if(stats!=null)
            drawCenteredString(fontRendererObj,stats.online?"\u00a7aOnline":"\u00a77Offline",px+leftW/2,feetY+14,BedrockUi.MUTED);

        int rx=px+leftW+8,rw=pw-leftW-16,ry=py+24;
        if(error!=null){
            drawString(fontRendererObj,"\u00a7c"+error,rx,ry+8,BedrockUi.TEXT);
            drawString(fontRendererObj,"\u00a77Press Esc to close.",rx,ry+20,BedrockUi.MUTED);
        }else if(stats==null){
            drawString(fontRendererObj,"Loading stats from oc.tc...",rx,ry+8,BedrockUi.MUTED);
        }else{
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
                int y=ry+(i/2)*11;
                pair(rows[i][0],rows[i][1],rx,y,colW-6);
                pair(rows[i+1][0],rows[i+1][1],rx+colW+2,y,colW-6);
            }
            int footY=ry+(rows.length/2)*11+4;
            String detail=(stats.created!=null?"First join: "+stats.created+"   ":"")
                +(stats.online?"Online on "+stats.server:"Offline");
            drawString(fontRendererObj,trim("\u00a77"+detail,rw),rx,footY,BedrockUi.MUTED);
        }
        drawCenteredString(fontRendererObj,"\u00a77oc.tc/"+queried,px+pw/2,py+ph-10,BedrockUi.MUTED);
        super.drawScreen(mx,my,f);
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

    /** Fabricated preview entity in the player's real skin once the page gave us their UUID. */
    private EntityPlayer model(){
        if(mc.theWorld==null)return null;
        if(stats!=null&&stats.uuid!=null){
            if(preview==null||preview.worldObj!=mc.theWorld||!realPreview){
                final GameProfile profile=new GameProfile(stats.uuid,stats.name!=null?stats.name:queried);
                final NetworkPlayerInfo info=new NetworkPlayerInfo(profile);
                preview=new EntityOtherPlayerMP(mc.theWorld,profile){
                    @Override public ResourceLocation getLocationSkin(){
                        ResourceLocation skin=info.getLocationSkin();
                        return skin!=null?skin:STEVE;
                    }
                    @Override public String getSkinType(){return info.getSkinType();}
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
                @Override public ResourceLocation getLocationSkin(){return STEVE;}
                @Override public int getBrightnessForRender(float partialTicks){return 15728880;}
            };
            preview.setAlwaysRenderNameTag(false);
            realPreview=false;
        }
        return preview;
    }
}

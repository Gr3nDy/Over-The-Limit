package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

/**
 * One chat line on the first join of the session when GitHub has a newer release than this build.
 * The request runs on a daemon thread, so a slow or blocked network never delays the join, and a
 * failed check stays silent rather than telling the player anything went wrong.
 */
final class UpdateNotice {
    static final UpdateNotice INSTANCE=new UpdateNotice();
    private static final String LATEST="https://api.github.com/repos/Gr3nDy/Over-The-Limit/releases/latest";
    private static final String BASE="https://github.com/Gr3nDy/Over-The-Limit/releases";
    private static final String PAGE=BASE+"/latest";
    /** One automatic check per session; /otl can ask again for a release published mid-session. */
    private static volatile boolean asked;
    private static volatile long lastRequest,checkedAt;
    /** Cached answer: null until asked, empty when GitHub could not be reached. */
    private static volatile String latestTag;
    /** A newer release waiting for a world to be loaded; null when there is nothing to say. */
    private static volatile String pendingTag;

    private UpdateNotice(){}

    @SubscribeEvent public void connect(FMLNetworkEvent.ClientConnectedToServerEvent event){
        UtilitySettings.load();
        if(UtilitySettings.updateNotice)request();
    }

    /** Starts the check once at startup, so /otl has a cached answer and notices can stay off. */
    static void request(){
        if(asked)return;
        asked=true;
        lastRequest=System.currentTimeMillis();
        Thread worker=new Thread(UpdateNotice::check,"OTL Update Check");
        worker.setDaemon(true);
        worker.start();
    }

    /** A release can be published after launch, so /otl asks again instead of trusting old news. */
    static void refresh(){
        if(System.currentTimeMillis()-lastRequest<10000L)return;
        asked=false;
        request();
    }

    private static void check(){
        String tag;
        try{tag=tagOf(MapRemote.downloadText(LATEST));}
        catch(Exception offline){latestTag="";checkedAt=System.currentTimeMillis();return;}
        latestTag=tag==null?"":tag;
        checkedAt=System.currentTimeMillis();
        if(tag!=null&&newer(tag,Otl.VERSION))pendingTag=tag;
    }

    /** A check older than a minute must not be reported as "Up to date". */
    private static boolean stale(){
        return checkedAt>0&&System.currentTimeMillis()-checkedAt>60000L;
    }

    /** The exact release page for a tag, so the link lands on the version being reported. */
    static String releasePage(String tag){
        return tag==null||tag.isEmpty()?PAGE:BASE+"/tag/"+tag;
    }

    /** What /otl reports about updates, from the cached answer without blocking the game. */
    static String status(){
        String tag=latestTag;
        if(tag==null||stale())return "\u00a77Update: checking...";
        if(tag.isEmpty())return "\u00a77Update unavailable (offline)";
        if(newer(tag,Otl.VERSION)){
            pendingTag=null; // /otl already said it; the join notice must not repeat it
            return "\u00a7cUpdate "+tag+" available \u00a78"+releasePage(tag);
        }
        return "\u00a7aUp to date";
    }

    /** The same status as a clickable line, so /otl opens the release it names. */
    static IChatComponent statusComponent(){
        String text=status();
        ChatComponentText line=new ChatComponentText(text);
        String tag=latestTag;
        if(!stale()&&tag!=null&&!tag.isEmpty()&&newer(tag,Otl.VERSION)){
            link(line,releasePage(tag));
        }
        return line;
    }

    private static void link(ChatComponentText line,String url){
        line.getChatStyle().setChatClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL,url));
        line.getChatStyle().setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
            new ChatComponentText("\u00a77Open the release notes")));
    }

    /** The reply can arrive before the world does, so the line waits for a chat box to draw into. */
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){
        String tag=pendingTag;
        if(tag==null||event.phase!=TickEvent.Phase.END)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.thePlayer==null||mc.ingameGUI==null)return;
        pendingTag=null;
        IChatComponent line=new ChatComponentText("\u00a7bOTL \u00a7f"+tag+"\u00a77 is out \u00a78(you have "+Otl.VERSION+")\u00a7r ");
        ChatComponentText link=new ChatComponentText("\u00a7b\u00a7lDownload");
        link(link,releasePage(tag));
        ReliableChat.say(line.appendSibling(link));
    }

    /** The release's tag, or null when the response is not a release this mod can read. */
    static String tagOf(String json){
        try{
            com.google.gson.JsonObject release=new com.google.gson.JsonParser().parse(json).getAsJsonObject();
            com.google.gson.JsonElement tag=release.get("tag_name");
            return tag==null||tag.isJsonNull()?null:tag.getAsString();
        }catch(RuntimeException notJson){return null;}
    }

    /** True when latest is a strictly newer major.minor.patch than current. */
    static boolean newer(String latest,String current){
        int[] a=version(latest),b=version(current);
        if(a==null||b==null)return false;
        for(int i=0;i<3;i++)if(a[i]!=b[i])return a[i]>b[i];
        return false;
    }

    private static int[] version(String tag){
        if(tag==null)return null;
        String text=tag.trim();
        if(text.startsWith("v")||text.startsWith("V"))text=text.substring(1);
        String[] parts=text.split("\\.");
        if(parts.length<2)return null;
        int[] out=new int[3];
        try{
            for(int i=0;i<3&&i<parts.length;i++){
                String digits=parts[i].replaceAll("[^0-9].*$","");
                if(digits.isEmpty())return null;
                out[i]=Integer.parseInt(digits);
            }
        }catch(NumberFormatException bad){return null;}
        return out;
    }
}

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
    private static final String VERSION_URL="https://raw.githubusercontent.com/Gr3nDy/Over-The-Limit/beta/version.txt";
    private static final String BASE="https://github.com/Gr3nDy/Over-The-Limit/releases";
    private static final String PAGE=BASE+"/latest";
    /** One automatic check per session; /otl can ask again for a release published mid-session. */
    private static volatile boolean asked;
    private static volatile long checkedAt;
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
        Thread worker=new Thread(UpdateNotice::check,"OTL Update Check");
        worker.setDaemon(true);
        worker.start();
    }

    /** /otl reads the tiny raw file inline with a short timeout, so its answer is never stale. */
    static void refresh(){
        if(System.currentTimeMillis()-checkedAt<3000L)return;
        check();
    }

    private static void check(){
        String tag=null;
        try{tag=MapRemote.downloadText(VERSION_URL,1200).trim();}
        catch(Exception offline){}
        if(tag==null||tag.isEmpty()){
            if(latestTag==null)latestTag="";
        }else{
            latestTag=tag;
            pendingTag=newer(tag,Otl.VERSION)?tag:null;
        }
        checkedAt=System.currentTimeMillis();
    }

    /** The exact release page for a tag, so the link lands on the version being reported. */
    static String releasePage(String tag){
        return tag==null||tag.isEmpty()?PAGE:BASE+"/tag/"+tag;
    }

    /** What /otl reports about updates, from the cached answer without blocking the game. */
    static String status(){
        String tag=latestTag;
        if(tag==null)return "\u00a77Update: checking...";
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
        if(tag!=null&&!tag.isEmpty()&&newer(tag,Otl.VERSION)){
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

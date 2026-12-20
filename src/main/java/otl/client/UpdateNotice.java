package otl.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipFile;
import net.minecraft.client.Minecraft;
import net.minecraft.command.ICommandSender;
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
    private static final AtomicBoolean updating=new AtomicBoolean();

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

    private static final AtomicBoolean refreshing=new AtomicBoolean();

    /** /otl re-checks GitHub off the game thread and repeats the version line only if the answer changed. */
    static void refresh(ICommandSender sender,String shown){
        if(System.currentTimeMillis()-checkedAt<3000L||!refreshing.compareAndSet(false,true))return;
        Thread worker=new Thread(()->{
            try{
                check();
                if(("\u00a7aOver The Limit v"+Otl.VERSION+"\u00a7r  "+status()).equals(shown))return;
                Minecraft mc=MinecraftAccess.get();
                mc.addScheduledTask(()->{
                    if(mc.thePlayer!=null&&sender!=null)
                        sender.addChatMessage(new ChatComponentText("\u00a7aOver The Limit v"+Otl.VERSION+"\u00a7r  ").appendSibling(statusComponent()));
                });
            }finally{refreshing.set(false);}
        },"OTL Update Check");
        worker.setDaemon(true);
        worker.start();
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

    /** /otl update: check, download and verify the newest release, then swap it in on exit. */
    static void update(){
        if(!updating.compareAndSet(false,true)){
            say("\u00a77OTL update already in progress.");
            return;
        }
        Thread worker=new Thread(UpdateNotice::updateInBackground,"OTL Update");
        worker.setDaemon(true);
        worker.start();
    }

    private static void updateInBackground(){
        File tmp=null;
        try{
            check();
            String tag=latestTag;
            if(tag==null||tag.isEmpty()){say("\u00a7cOTL update check failed (offline?).");return;}
            if(!newer(tag,Otl.VERSION)){say("\u00a7aOTL is up to date ("+Otl.VERSION+").");return;}
            File self=ownJar();
            if(self==null||self.getParentFile()==null){say("\u00a7cOTL update: could not locate the running jar.");return;}
            say("\u00a7bUpdating OTL to "+tag+" ...");
            tmp=new File(self.getParentFile(),"OTL-update.tmp");
            download(BASE+"/download/"+tag+"/OTL.jar",tmp);
            String expected=expectedDigest(tag);
            if(expected==null||!expected.equalsIgnoreCase(sha256(tmp))||!verifies(tmp,tag)){
                say("\u00a7cOTL update failed verification; keeping "+Otl.VERSION+".");
                tmp.delete();
                return;
            }
            // .bak so Forge's mod scanner ignores the backup; a plain OTL-old.jar is a duplicate mod and crashes startup.
            File backup=new File(self.getParentFile(),"OTL-old.jar.bak");
            File script=new File(self.getParentFile(),"OTL-update.bat");
            try(OutputStream out=new FileOutputStream(script)){
                out.write(updaterScript(tmp,self,backup).getBytes("UTF-8"));
            }
            new ProcessBuilder("cmd","/c","start","\"\"","/min",script.getAbsolutePath()).start();
            tmp=null; // the batch file owns it now
            say("\u00a7aOTL "+tag+" downloaded. Restart the game to finish updating.");
        }catch(Exception e){
            say("\u00a7cOTL update failed: "+e.getMessage());
        }finally{
            if(tmp!=null)tmp.delete();
            updating.set(false);
        }
    }

    /**
     * The batch that waits for the game to release the jar, then swaps the new one in with two
     * instant renames: OTL.jar -> backup, then OTL-update.tmp -> OTL.jar. If the second rename
     * fails the first is rolled back and the wait retries; on success the backup and any legacy
     * OTL-old.jar (which Forge would load as a duplicate mod) are deleted.
     */
    static String updaterScript(File tmp,File target,File backup){
        String tmpPath=tmp.getAbsolutePath(),targetPath=target.getAbsolutePath(),backupPath=backup.getAbsolutePath();
        return "@echo off\r\n"
            +":wait\r\n"
            +"move /y \""+targetPath+"\" \""+backupPath+"\" >nul 2>&1\r\n"
            +"if errorlevel 1 goto retry\r\n"
            +"move /y \""+tmpPath+"\" \""+targetPath+"\" >nul 2>&1\r\n"
            +"if errorlevel 1 goto rollback\r\n"
            +"del /q \""+backupPath+"\" >nul 2>&1\r\n"
            +"del /q \"%~dp0OTL-old.jar\" >nul 2>&1\r\n"
            +"del \"%~f0\"\r\n"
            +"exit /b 0\r\n"
            +":rollback\r\n"
            +"move /y \""+backupPath+"\" \""+targetPath+"\" >nul 2>&1\r\n"
            +":retry\r\n"
            +"ping -n 2 127.0.0.1 >nul\r\n"
            +"goto wait\r\n";
    }

    private static File ownJar(){
        try{
            java.net.URL url=Otl.class.getProtectionDomain().getCodeSource().getLocation();
            if(url==null)return null;
            if("file".equals(url.getProtocol()))return new File(url.toURI());
            String text=url.toString();
            int bang=text.indexOf('!');
            return bang>0&&text.startsWith("jar:")?new File(new java.net.URI(text.substring(4,bang))):null;
        }catch(Exception unavailable){return null;}
    }

    private static void download(String url,File file)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent","OTL-Updater");
        try(InputStream in=connection.getInputStream();OutputStream out=new FileOutputStream(file)){
            byte[] buffer=new byte[65536];
            int read;
            while((read=in.read(buffer))>=0)out.write(buffer,0,read);
        }
    }

    /** The sha256 GitHub publishes for the release's OTL.jar asset, or null when unparseable. */
    private static String expectedDigest(String tag){
        try{
            return digestOf(MapRemote.downloadText("https://api.github.com/repos/Gr3nDy/Over-The-Limit/releases/tags/"+tag,10000),"OTL.jar");
        }catch(Exception unavailable){return null;}
    }

    static String digestOf(String json,String asset){
        if(json==null)return null;
        try{
            JsonElement root=new JsonParser().parse(json);
            if(!root.isJsonObject())return null;
            JsonElement assets=root.getAsJsonObject().get("assets");
            if(assets==null||!assets.isJsonArray())return null;
            for(JsonElement element:assets.getAsJsonArray()){
                if(!element.isJsonObject())continue;
                JsonObject entry=element.getAsJsonObject();
                JsonElement name=entry.get("name"),digest=entry.get("digest");
                if(asset.equals(name!=null&&name.isJsonPrimitive()?name.getAsString():null)){
                    if(digest==null||!digest.isJsonPrimitive())return null;
                    String text=digest.getAsString();
                    return text.startsWith("sha256:")?text.substring("sha256:".length()):null;
                }
            }
        }catch(Exception unparseable){}
        return null;
    }

    private static String sha256(File file)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(file)){
            byte[] buffer=new byte[65536];
            int read;
            while((read=in.read(buffer))>=0)digest.update(buffer,0,read);
        }
        StringBuilder out=new StringBuilder();
        for(byte b:digest.digest())out.append(String.format("%02x",b));
        return out.toString();
    }

    /** A downloaded jar only counts when it opens, holds the mod class, and names the target version. */
    static boolean verifies(File file,String tag){
        try(ZipFile zip=new ZipFile(file)){
            if(zip.getEntry("otl/client/Otl.class")==null)return false;
            java.util.zip.ZipEntry version=zip.getEntry("version.txt");
            if(version==null)return false;
            try(InputStream in=zip.getInputStream(version)){
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                byte[] buffer=new byte[4096];
                int read;
                while((read=in.read(buffer))>=0)out.write(buffer,0,read);
                return out.toString("UTF-8").trim().equals(tag);
            }
        }catch(Exception broken){return false;}
    }

    private static void say(String message){
        Minecraft mc=MinecraftAccess.get();
        if(mc==null)return;
        mc.addScheduledTask(()->{
            if(mc.thePlayer!=null)mc.thePlayer.addChatMessage(new ChatComponentText(message));
        });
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

package otl.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Local raindrop totals for the current game session and the one before it.
 *
 * PGM already prints lifetime totals, so the command sends its server command first and only adds
 * these two lines after that reply has been shown. Nothing here changes chat routing or packets.
 */
final class RainDrops {
    static final RainDrops INSTANCE=new RainDrops();
    private static final Pattern REWARD=Pattern.compile("^\\+([0-9]{1,6})\\s+raindrops\\b",Pattern.CASE_INSENSITIVE);
    private static final long REPLY_WAIT_NANOS=5_000_000_000L;

    static final CommandBase COMMAND=new CommandBase(){
        public String getCommandName(){return "raindrops";}
        public String getCommandUsage(ICommandSender sender){return "/raindrops";}
        public int getRequiredPermissionLevel(){return 0;}
        public void processCommand(ICommandSender sender,String[] args){if(Otl.requireEnabled(sender))INSTANCE.request(sender);}
    };

    static final class Stats {
        String date;
        long raindrops,matches;
        Stats(){}
        Stats(String date){this.date=date;}
        boolean empty(){return raindrops==0&&matches==0;}
        double average(){return matches==0?0d:(double)raindrops/matches;}
    }

    static final class Data {
        Stats current=new Stats(),last=new Stats();
    }

    private Data data=new Data();
    private boolean loaded,inMatch,pending;
    private long pendingAt;
    private ICommandSender pendingSender;

    private RainDrops(){}

    private void request(ICommandSender sender){
        ensureLoaded();
        net.minecraft.client.Minecraft mc=MinecraftAccess.get();
        if(mc==null||mc.thePlayer==null||mc.theWorld==null){
            sender.addChatMessage(new ChatComponentText("\u00a7eRaindrops\u00a7r  \u00a77Join a server first."));
            return;
        }
        // The client command handler consumes /raindrops locally, so send PGM's own command
        // explicitly and wait for its answer before printing anything of ours.
        pendingSender=sender;
        pendingAt=System.nanoTime();
        pending=true;
        mc.thePlayer.sendChatMessage("/raindrops");
    }

    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public void receive(ClientChatReceivedEvent event){
        if(event.type==2||event.message==null)return;
        ensureLoaded();
        String all=ChatRules.plain(event.message.getFormattedText());
        if(all.length()>4096)return;
        for(String line:all.split("[\\r\\n]+")){
            String text=line.trim();
            if(text.isEmpty())continue;
            long points=reward(text);
            if(points>0){
                data.current.raindrops+=points;
                save();
            }
            if(isMatchStart(text)){
                if(!inMatch){
                    data.current.matches++;
                    inMatch=true;
                    save();
                }
            }else if(MatchEnd.is(text))inMatch=false;
            if(pending&&reply(text))flush();
        }
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!pending)return;
        if(System.nanoTime()-pendingAt>=REPLY_WAIT_NANOS)flush();
    }

    @SubscribeEvent public void unload(WorldEvent.Unload event){
        if(event.world!=null&&event.world.isRemote){
            inMatch=false;
            pending=false;
            pendingSender=null;
        }
    }

    private void flush(){
        if(!pending||pendingSender==null)return;
        pending=false;
        ICommandSender sender=pendingSender;
        pendingSender=null;
        sender.addChatMessage(new ChatComponentText(summary("Current session",data.current)));
        sender.addChatMessage(new ChatComponentText(summary("Last session",data.last)));
    }

    static String summary(String label,Stats stats){
        boolean last=label.equalsIgnoreCase("last session");
        String title=last?"Raindrops Last Session":"Raindrops Current Session";
        String date=last&&stats.date!=null&&!stats.date.isEmpty()?" \u00a78("+stats.date+")\u00a7r":"";
        return "\u00a7e"+title+"\u00a7r\u00a77:"+date+"  "
            +"\u00a7b\u00a7l"+stats.raindrops+"\u00a7r\u00a77 raindrops  \u00a7f"+stats.matches+"\u00a77 matches  "
            +"\u00a7f"+String.format(Locale.ROOT,"%.2f",stats.average())+"\u00a77 avg";
    }

    static long reward(String text){
        if(text==null||text.length()>256)return 0;
        Matcher m=REWARD.matcher(ChatRules.plain(text).trim());
        return m.find()?Long.parseLong(m.group(1)):0;
    }

    static boolean reply(String text){
        if(text==null||text.length()>256)return false;
        String value=ChatRules.plain(text).trim();
        // Reward lines also mention raindrops; they are not the answer to /raindrops.
        return !value.isEmpty()&&!value.startsWith("+")&&value.toLowerCase(Locale.ROOT).contains("raindrop");
    }

    static boolean isMatchStart(String text){
        return MatchEnd.started(text)&&!MapPreview.INSTANCE.commandReplyPending(text);
    }

    private void ensureLoaded(){
        if(loaded)return;
        loaded=true;
        Data stored=read(path());
        Data rolled=rollover(stored,stamp());
        data=rolled;
        save();
    }

    private static String stamp(){return new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.ROOT).format(new Date());}

    private static Path path(){return ConfigDir.parts("raindrops.json").toPath();}

    /** A saved session becomes "last" on the next launch; an empty session never replaces it. */
    static Data rollover(Data stored,String date){
        Data data=new Data();
        data.last=stored!=null&&stored.current!=null&&!stored.current.empty()
            ?stored.current:stored==null||stored.last==null?new Stats():stored.last;
        data.current=new Stats(date);
        return data;
    }

    static Data read(Path file){
        Data data=new Data();
        try{
            if(!Files.isRegularFile(file))return data;
            JsonObject json=new JsonParser().parse(new String(Files.readAllBytes(file),StandardCharsets.UTF_8)).getAsJsonObject();
            data.current=stats(json.getAsJsonObject("current"));
            data.last=stats(json.getAsJsonObject("last"));
        }catch(Exception ignored){}
        return data;
    }

    private static Stats stats(JsonObject json){
        Stats stats=new Stats();
        if(json==null||json.isJsonNull())return stats;
        try{stats.date=json.get("date").getAsString();}catch(Exception ignored){}
        try{stats.raindrops=Math.max(0,Math.min(1_000_000_000L,json.get("raindrops").getAsLong()));}catch(Exception ignored){}
        try{stats.matches=Math.max(0,Math.min(1_000_000_000L,json.get("matches").getAsLong()));}catch(Exception ignored){}
        if(stats.date==null||stats.date.length()>32)stats.date="";
        return stats;
    }

    static void write(Path file,Data data)throws Exception{
        JsonObject json=new JsonObject();
        json.add("current",json(data.current));
        json.add("last",json(data.last));
        byte[] bytes=new GsonBuilder().setPrettyPrinting().create().toJson(json).getBytes(StandardCharsets.UTF_8);
        AtomicFiles.write(file,bytes);
    }

    private static JsonObject json(Stats stats){
        JsonObject json=new JsonObject();
        json.addProperty("date",stats.date==null?"":stats.date);
        json.addProperty("raindrops",stats.raindrops);
        json.addProperty("matches",stats.matches);
        return json;
    }

    private void save(){
        if(!loaded)return;
        try{write(path(),data);}catch(Exception e){System.err.println("OTL: could not save raindrop stats: "+e.getMessage());}
    }
}

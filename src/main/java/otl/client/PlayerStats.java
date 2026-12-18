package otl.client;

import com.google.gson.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * oc.tc player profiles: the page server-renders its stats as JSON (__NEXT_DATA__), so one GET
 * gives the overall numbers plus the UUID the skin manager needs. No account or API key involved.
 */
final class PlayerStats {
    private PlayerStats(){}

    static final class Stats {
        String name,created,server,lastSeen;
        UUID uuid;
        boolean online;
        int level;
        long matches,wins,ties,kills,deaths,assists,killstreak,winstreak;
        long wools,woolsTouched,flags,flagsPicked,cores,monuments;
        long arrowsHit,arrowsShot,raindropsSeason,raindropsLifetime;
        double damageDealt,damageDealtBow,damageReceived,damageReceivedBow;
        java.util.List<String> services=new java.util.ArrayList<>();
        java.util.List<SeriesOption> seriesList=new java.util.ArrayList<>();
        java.util.List<RankEntry> rankings=new java.util.ArrayList<>();
        long losses(){return Math.max(0,matches-wins-ties);}
    }

    /** One parent series (a season) with the formats its child variants declare. */
    static final class SeriesOption {
        final int id;final String name,service;
        final java.util.List<String> formats=new java.util.ArrayList<>();
        final java.util.Map<String,Integer> formatIds=new java.util.HashMap<>();
        SeriesOption(int id,String name,String service){this.id=id;this.name=name;this.service=service;}
    }

    /** One ranked variant's standing: rank label and rating points when placed. */
    static final class RankEntry {
        final int seriesId;final String rank;final Integer rating;
        RankEntry(int seriesId,String rank,Integer rating){this.seriesId=seriesId;this.rank=rank;this.rating=rating;}
    }

    static boolean validName(String name){
        return name!=null&&name.matches("[A-Za-z0-9_]{1,16}");
    }

    static final PlayerStats INSTANCE=new PlayerStats();
    /** Set by the command, opened on the next tick: GuiChat closes the chat screen right after
     *  sending, and addScheduledTask on the main thread runs inline, so both would open the GUI
     *  just for chat to shut it again in the same call. */
    private static volatile String pending;

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||pending==null)return;
        String name=pending;pending=null;
        Minecraft mc=MinecraftAccess.get();
        if(mc.theWorld!=null)mc.displayGuiScreen(new PlayerStatsScreen(name));
    }

    static final CommandBase COMMAND=new CommandBase(){
        public String getCommandName(){return "stats";}
        public String getCommandUsage(ICommandSender sender){return "/stats [player]";}
        public int getRequiredPermissionLevel(){return 0;}
        public void processCommand(ICommandSender sender,String[] args){
            Minecraft mc=MinecraftAccess.get();
            String name=args.length>0?args[0]:(mc.thePlayer==null?"":mc.thePlayer.getName());
            if(!validName(name)){
                sender.addChatMessage(new ChatComponentText("\u00a7cUsage: /stats [player]"));
                return;
            }
            pending=name;
        }
        public List<String> addTabCompletionOptions(ICommandSender sender,String[] args,BlockPos pos){
            List<String> names=new ArrayList<>();
            if(args.length!=1)return names;
            Minecraft mc=MinecraftAccess.get();
            if(mc.getNetHandler()==null)return names;
            String prefix=args[0].toLowerCase(Locale.ROOT);
            for(NetworkPlayerInfo info:mc.getNetHandler().getPlayerInfoMap()){
                String name=info.getGameProfile().getName();
                if(name.startsWith("|"))continue; // PGM fake players (|bb-…) are not real accounts.
                if(name.toLowerCase(Locale.ROOT).startsWith(prefix))names.add(name);
            }
            return names;
        }
    };

    /** The skin image and model kind fetched straight from Mojang by UUID. */
    static final class Skin {
        final java.awt.image.BufferedImage image;
        final boolean slim;
        Skin(java.awt.image.BufferedImage image,boolean slim){this.image=image;this.slim=slim;}
    }

    /**
     * Skin by UUID with an unsigned session fetch. The tab-list path (NetworkPlayerInfo) demands
     * a signed profile, which a fabricated one never has, so other players stayed skinless.
     */
    static Skin fetchSkin(UUID uuid,String name){
        Skin skin=fetchSkinMojang(uuid,name);
        return skin!=null?skin:fetchSkinByName(name);
    }

    private static Skin fetchSkinMojang(UUID uuid,String name){
        try{
            com.mojang.authlib.GameProfile profile=new com.mojang.authlib.GameProfile(uuid,name);
            java.util.Map<com.mojang.authlib.minecraft.MinecraftProfileTexture.Type,
                com.mojang.authlib.minecraft.MinecraftProfileTexture> textures=
                MinecraftAccess.get().getSessionService().getTextures(profile,false);
            com.mojang.authlib.minecraft.MinecraftProfileTexture texture=textures.get(
                com.mojang.authlib.minecraft.MinecraftProfileTexture.Type.SKIN);
            if(texture==null){
                System.err.println("OTL: no Mojang skin texture for "+name);
                return null;
            }
            HttpURLConnection connection=(HttpURLConnection)new URL(texture.getUrl()).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("User-Agent","OTL-Stats");
            try(java.io.InputStream in=connection.getInputStream()){
                java.awt.image.BufferedImage image=javax.imageio.ImageIO.read(in);
                return image==null?null:new Skin(image,"slim".equals(texture.getMetadata("model")));
            }
        }catch(Exception e){
            System.err.println("OTL: Mojang skin fetch failed for "+name+": "+e);
            return null;
        }
    }

    /** Username fallback (mc-heads mirrors the Mojang skin file) when the UUID fetch fails. */
    private static Skin fetchSkinByName(String name){
        try{
            HttpURLConnection connection=(HttpURLConnection)new URL("https://mc-heads.net/skin/"+name).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("User-Agent","OTL-Stats");
            if(connection.getResponseCode()!=200)return null;
            try(java.io.InputStream in=connection.getInputStream()){
                java.awt.image.BufferedImage image=javax.imageio.ImageIO.read(in);
                return image==null?null:new Skin(image,isSlim(image));
            }
        }catch(Exception e){
            System.err.println("OTL: skin fallback failed for "+name+": "+e);
            return null;
        }
    }

    /** Slim arms leave the 4th column of the arm faces transparent; classic arms are opaque there. */
    static boolean isSlim(java.awt.image.BufferedImage image){
        if(image==null||image.getWidth()<56||image.getHeight()<32)return false;
        java.util.function.ToIntFunction<Integer> alpha=p->(p>>24)&0xFF;
        return alpha.applyAsInt(image.getRGB(44,24))>0&&alpha.applyAsInt(image.getRGB(47,24))==0
            &&alpha.applyAsInt(image.getRGB(51,24))==0;
    }

    /** Fetch and parse one profile; the exception message is safe to show the player. */
    static Stats fetch(String name)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL("https://oc.tc/"+name).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent","OTL-Stats");
        connection.setRequestProperty("Accept","text/html");
        int code=connection.getResponseCode();
        if(code==404)throw new Exception("Player not found: "+name);
        if(code!=200)throw new Exception("oc.tc returned HTTP "+code);
        String html;
        try(InputStream in=connection.getInputStream()){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buffer=new byte[8192];int read,total=0;
            while((read=in.read(buffer))>=0){
                total+=read;
                if(total>4*1024*1024)throw new Exception("oc.tc response too large");
                out.write(buffer,0,read);
            }
            html=new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
        Stats stats=parse(html);
        if(stats==null)throw new Exception("No stats found for "+name);
        return stats;
    }

    /** The pageProps of the embedded Next.js data, or null when the page carries none. */
    static Stats parse(String html){
        if(html==null)return null;
        int marker=html.indexOf("__NEXT_DATA__");
        if(marker<0)return null;
        int start=html.indexOf('>',marker);
        int end=start<0?-1:html.indexOf("</script>",start);
        if(start<0||end<0)return null;
        JsonObject root;
        try{root=new JsonParser().parse(html.substring(start+1,end)).getAsJsonObject();}
        catch(Exception e){return null;}
        JsonObject props=child(child(root,"props"),"pageProps");
        JsonObject profile=child(props,"profile"),overall=child(props,"overallStats");
        JsonObject user=child(profile,"user");
        if(user==null||overall==null)return null;
        Stats stats=new Stats();
        stats.name=text(user,"username");
        try{stats.uuid=UUID.fromString(text(user,"userUuid"));}
        catch(Exception ignored){}
        String created=text(user,"createdAt");
        stats.created=created!=null&&created.length()>=10?created.substring(0,10):created;
        JsonObject battlepass=child(profile,"battlepass");
        stats.level=number(battlepass,"level");
        JsonObject raindrops=child(profile,"raindrops");
        stats.raindropsSeason=number(raindrops,"season");
        stats.raindropsLifetime=number(raindrops,"lifetime");
        JsonObject session=child(profile,"session");
        JsonElement endTime=session==null?null:session.get("endTime");
        stats.online=session!=null&&(endTime==null||endTime.isJsonNull());
        stats.server=stats.online?text(session,"serverName"):null;
        String ended=stats.online?null:text(session,"endTime");
        stats.lastSeen=!stats.online&&ended!=null&&ended.length()>=10?ended.substring(0,10):null;
        fill(stats,overall);
        parseSeries(profile,stats);
        return stats;
    }

    /** The numeric fields shared by the page's overallStats and the API's filtered stats. */
    static void fill(Stats stats,JsonObject overall){
        stats.matches=number(overall,"matches");stats.wins=number(overall,"wins");stats.ties=number(overall,"ties");
        stats.kills=number(overall,"kills");stats.deaths=number(overall,"deaths");stats.assists=number(overall,"assists");
        stats.killstreak=number(overall,"killstreak");stats.winstreak=number(overall,"winstreak");
        stats.wools=number(overall,"wools");stats.woolsTouched=number(overall,"woolsTouched");
        stats.flags=number(overall,"flags");stats.flagsPicked=number(overall,"flagsPicked");
        stats.cores=number(overall,"cores");stats.monuments=number(overall,"monuments");
        stats.arrowsHit=number(overall,"arrowsHit");stats.arrowsShot=number(overall,"arrowsShot");
        stats.damageDealt=decimal(overall,"damageDealt");stats.damageDealtBow=decimal(overall,"damageDealtBow");
        stats.damageReceived=decimal(overall,"damageReceived");stats.damageReceivedBow=decimal(overall,"damageReceivedBow");
    }

    /** Series (seasons) with their variant formats, plus this player's ranked standings. */
    private static void parseSeries(JsonObject profile,Stats stats){
        if(profile==null||!profile.has("series")||!profile.get("series").isJsonArray())return;
        for(JsonElement element:profile.getAsJsonArray("series")){
            if(!element.isJsonObject())continue;
            JsonObject series=element.getAsJsonObject();
            String service=text(series,"service");
            String name=text(series,"name");
            if(name==null||name.trim().isEmpty())name=text(series,"format");
            SeriesOption option=new SeriesOption(number(series,"seriesId"),name!=null?name.trim():"",service);
            JsonElement children=series.get("childrenSeries");
            if(children!=null&&children.isJsonArray())for(JsonElement childElement:children.getAsJsonArray()){
                if(!childElement.isJsonObject())continue;
                JsonObject child=childElement.getAsJsonObject();
                String format=text(child,"format");
                if(format!=null&&!format.isEmpty()){
                    if(!option.formats.contains(format))option.formats.add(format);
                    option.formatIds.put(format,number(child,"seriesId"));
                }
            }
            stats.seriesList.add(option);
            if(service!=null&&!stats.services.contains(service))stats.services.add(service);
        }
        JsonElement rankings=profile.get("rankings");
        if(rankings!=null&&rankings.isJsonArray())for(JsonElement element:rankings.getAsJsonArray()){
            if(!element.isJsonObject())continue;
            JsonObject ranking=element.getAsJsonObject();
            Integer rating=ranking.has("rating")&&!ranking.get("rating").isJsonNull()?number(ranking,"rating"):null;
            stats.rankings.add(new RankEntry(number(ranking,"seriesId"),text(ranking,"rank"),rating));
        }
    }

    /** The v2 API stats URL for one selection; "any" picks are omitted like the website does. */
    static String statsUrl(String name,String service,int seriesId,String format){
        StringBuilder url=new StringBuilder("https://api.oc.tc/api/v2/users/").append(name)
            .append("/stats?status=ENDED");
        if(service!=null&&!service.isEmpty()&&!service.equalsIgnoreCase("any"))url.append("&service=").append(service);
        if(seriesId>0)url.append("&seriesId=").append(seriesId);
        if(format!=null&&!format.isEmpty()&&!format.equalsIgnoreCase("any"))url.append("&format=")
            .append(format.replace(" ","%20"));
        return url.toString();
    }

    /** Filtered stats for one service/series/format selection, numbers only (identity fields kept). */
    static void fetchFiltered(Stats into,String service,int seriesId,String format)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL(statsUrl(into.name,service,seriesId,format)).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent","OTL-Stats");
        connection.setRequestProperty("Accept","application/json");
        if(connection.getResponseCode()!=200)throw new Exception("oc.tc API returned HTTP "+connection.getResponseCode());
        String body;
        try(InputStream in=connection.getInputStream()){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buffer=new byte[8192];int read;
            while((read=in.read(buffer))>=0)out.write(buffer,0,read);
            body=new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
        JsonObject json=new JsonParser().parse(body).getAsJsonObject();
        fill(into,json);
    }

    private static JsonObject child(JsonObject parent,String key){
        if(parent==null||!parent.has(key)||parent.get(key).isJsonNull())return null;
        JsonElement value=parent.get(key);
        return value.isJsonObject()?value.getAsJsonObject():null;
    }
    private static String text(JsonObject object,String key){
        if(object==null||!object.has(key)||object.get(key).isJsonNull())return null;
        return object.get(key).getAsString();
    }
    private static int number(JsonObject object,String key){return (int)longNumber(object,key);}
    private static long longNumber(JsonObject object,String key){
        if(object==null||!object.has(key)||object.get(key).isJsonNull())return 0;
        try{return object.get(key).getAsLong();}catch(Exception e){return 0;}
    }
    private static double decimal(JsonObject object,String key){
        if(object==null||!object.has(key)||object.get(key).isJsonNull())return 0;
        try{return object.get(key).getAsDouble();}catch(Exception e){return 0;}
    }
}

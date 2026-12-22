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
        java.util.List<RankBadge> badges=new java.util.ArrayList<>();
        java.util.List<Friend> friends=new java.util.ArrayList<>();
        long losses(){return Math.max(0,matches-wins-ties);}
    }

    /** A fresh Stats carrying the identity fields, safe to fill on a background thread. */
    static Stats filteredCopy(Stats base){
        Stats out=new Stats();
        out.name=base.name;out.created=base.created;out.server=base.server;out.lastSeen=base.lastSeen;
        out.uuid=base.uuid;out.online=base.online;out.level=base.level;
        out.raindropsSeason=base.raindropsSeason;out.raindropsLifetime=base.raindropsLifetime;
        out.services=new ArrayList<>(base.services);
        out.seriesList=new ArrayList<>(base.seriesList);
        out.rankings=new ArrayList<>(base.rankings);
        out.badges=new ArrayList<>(base.badges);
        out.friends=new ArrayList<>(base.friends);
        return out;
    }

    /** One friend entry from the profile page's friendships list. */
    static final class Friend {
        final UUID uuid;final String name;
        Friend(UUID uuid,String name){this.uuid=uuid;this.name=name;}
    }

    /** One parent series (a season) with the formats its child variants declare. */
    static final class SeriesOption {
        final int id;final String name,service;
        final java.util.List<String> formats=new java.util.ArrayList<>();
        final java.util.Map<String,Integer> formatIds=new java.util.HashMap<>();
        SeriesOption(int id,String name,String service){this.id=id;this.name=name;this.service=service;}
    }

    /** One rank badge from the site header: label plus its badge/text colours. */
    static final class RankBadge {
        final String label;final int background,text,badgePriority;
        RankBadge(String label,int background,int text,int priority){
            this.label=label;this.background=background;this.text=text;this.badgePriority=priority;
        }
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
            if(!Otl.requireEnabled(sender))return;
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
        final java.io.File file;
        Skin(java.awt.image.BufferedImage image,boolean slim){this(image,slim,null);}
        Skin(java.awt.image.BufferedImage image,boolean slim,java.io.File file){
            this.image=image;this.slim=slim;this.file=file;
        }
    }

    static final int SKIN_HISTORY_MAX=24;

    /** Newest-first skin history for one player, stored beside the other OTL config. */
    static java.util.List<Skin> rememberSkin(String owner,Skin current){
        String safe=(owner==null?"player":owner).replaceAll("[^A-Za-z0-9_-]","_");
        return rememberSkin(ConfigDir.parts("skins",safe).toPath(),current);
    }

    /** Adds the current skin to a player's saved history unless it is already saved. */
    static java.util.List<Skin> rememberSkin(java.nio.file.Path dir,Skin current){
        java.util.List<Skin> out=new java.util.ArrayList<>();
        try{
            java.nio.file.Files.createDirectories(dir);
            java.io.File[] files=dir.toFile().listFiles((d,n)->n.endsWith(".png"));
            long newestMtime=0;
            if(files!=null){
                java.util.Arrays.sort(files,(a,b)->{
                    int c=Long.compare(b.lastModified(),a.lastModified());
                    return c!=0?c:b.getName().compareTo(a.getName());
                });
                for(java.io.File f:files){
                    try{
                        java.awt.image.BufferedImage image=javax.imageio.ImageIO.read(f);
                        if(image==null)throw new java.io.IOException("unreadable");
                        image=normalizeSkin(image);
                        if(out.size()>=SKIN_HISTORY_MAX){f.delete();continue;}
                        newestMtime=Math.max(newestMtime,f.lastModified());
                        out.add(new Skin(image,isSlim(image),f));
                    }catch(Exception bad){
                        if(out.size()>=SKIN_HISTORY_MAX)f.delete();
                    }
                }
            }
            if(current!=null&&current.image!=null){
                java.awt.image.BufferedImage image=normalizeSkin(current.image);
                int match=-1;
                for(int i=0;i<out.size();i++)if(sameSkin(out.get(i).image,image)){match=i;break;}
                long stamp=Math.max(System.currentTimeMillis(),newestMtime+1);
                if(match==0){/* already the newest saved skin */}
                else if(match>0){
                    Skin seen=out.remove(match);
                    if(seen.file!=null)seen.file.setLastModified(stamp);
                    out.add(0,seen);
                }else{
                    java.io.File target=new java.io.File(dir.toFile(),stamp+".png");
                    for(int n=1;target.exists();n++)target=new java.io.File(dir.toFile(),stamp+"-"+n+".png");
                    if(javax.imageio.ImageIO.write(image,"png",target)){
                        target.setLastModified(stamp);
                        out.add(0,new Skin(image,isSlim(image),target));
                    }else out.add(0,new Skin(image,current.slim,null));
                }
            }
            while(out.size()>SKIN_HISTORY_MAX){
                Skin gone=out.remove(out.size()-1);
                if(gone.file!=null)gone.file.delete();
            }
        }catch(Exception e){System.err.println("OTL: could not read skin history: "+e.getMessage());}
        if(out.isEmpty()&&current!=null&&current.image!=null)out.add(current);
        return out;
    }

    private static boolean sameSkin(java.awt.image.BufferedImage a,java.awt.image.BufferedImage b){
        if(a==null||b==null||a.getWidth()!=b.getWidth()||a.getHeight()!=b.getHeight())return false;
        int w=a.getWidth(),h=a.getHeight();
        return java.util.Arrays.equals(a.getRGB(0,0,w,h,null,0,w),b.getRGB(0,0,w,h,null,0,w));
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
            // Direct unsigned session fetch: the client's session service returns an empty
            // texture map for fabricated profiles (it only ever decodes signed tab-list data).
            String profileUrl="https://sessionserver.mojang.com/session/minecraft/profile/"
                +uuid.toString().replace("-","")+"?unsigned=true";
            JsonObject profile=new JsonParser().parse(readString(profileUrl)).getAsJsonObject();
            String texturesValue=null;
            JsonElement properties=profile.get("properties");
            if(properties!=null&&properties.isJsonArray())for(JsonElement p:properties.getAsJsonArray())
                if(p.isJsonObject()&&"textures".equals(text(p.getAsJsonObject(),"name")))
                    texturesValue=text(p.getAsJsonObject(),"value");
            if(texturesValue==null)throw new Exception("no textures property");
            JsonObject textures=new JsonParser().parse(new String(
                java.util.Base64.getDecoder().decode(texturesValue),StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject skin=child(child(textures,"textures"),"SKIN");
            String url=skin==null?null:text(skin,"url");
            if(url==null)throw new Exception("no SKIN texture");
            JsonObject metadata=child(skin,"metadata");
            boolean slim=metadata!=null&&"slim".equals(text(metadata,"model"));
            java.awt.image.BufferedImage image=downloadImage(url);
            return image==null?null:new Skin(normalizeSkin(image),slim);
        }catch(Exception e){
            System.err.println("OTL: Mojang skin fetch failed for "+name+": "+e);
            return null;
        }
    }

    /** Public skin history from mcprofiles.me; empty when the archive or network is unavailable. */
    static List<Skin> fetchSkinHistory(UUID uuid,String name){
        List<Skin> out=new ArrayList<>();
        try{
            String query=uuid!=null?uuid.toString():name;
            if(query==null||query.isEmpty())return out;
            String json=readString("https://mcprofiles.me/api/player/"+query);
            for(String[] entry:parseSkinHistory(json)){
                try{
                    java.awt.image.BufferedImage image=downloadImage(entry[0]);
                    if(image==null)continue;
                    image=normalizeSkin(image);
                    boolean slim="slim".equalsIgnoreCase(entry[1])||isSlim(image);
                    out.add(new Skin(image,slim));
                }catch(Exception ignored){}
            }
        }catch(Exception e){
            System.err.println("OTL: skin history fetch failed: "+e.getMessage());
        }
        return out;
    }

    /** URL and model type pairs from mcprofiles.me's skinHistory array, newest first. */
    static List<String[]> parseSkinHistory(String json){
        List<String[]> out=new ArrayList<>();
        if(json==null||json.isEmpty())return out;
        try{
            JsonObject root=new JsonParser().parse(json).getAsJsonObject();
            JsonObject data=child(root,"data");
            if(data==null||!data.has("skinHistory")||!data.get("skinHistory").isJsonArray())return out;
            for(JsonElement element:data.getAsJsonArray("skinHistory")){
                if(!element.isJsonObject())continue;
                JsonObject item=element.getAsJsonObject();
                String url=text(item,"skinTextureUrl");
                if(url==null||url.isEmpty())continue;
                String model=text(item,"modelType");
                out.add(new String[]{url,model==null?"":model});
                if(out.size()>=SKIN_HISTORY_MAX)break;
            }
        }catch(Exception ignored){}
        return out;
    }

    /** Current skin first, then archived history, then local observations, without duplicates. */
    static List<Skin> mergeSkinHistory(Skin current,List<Skin> remote,List<Skin> local){
        List<Skin> out=new ArrayList<>();
        addSkin(out,current);
        if(remote!=null)for(Skin skin:remote)addSkin(out,skin);
        if(local!=null)for(Skin skin:local)addSkin(out,skin);
        while(out.size()>SKIN_HISTORY_MAX)out.remove(out.size()-1);
        return out;
    }

    private static void addSkin(List<Skin> out,Skin skin){
        if(skin==null||skin.image==null)return;
        for(Skin seen:out)if(sameSkin(seen.image,skin.image))return;
        out.add(skin);
    }

    /** Username fallback (mc-heads mirrors the Mojang skin file) when the UUID fetch fails. */
    private static Skin fetchSkinByName(String name){
        try{
            java.awt.image.BufferedImage image=downloadImage("https://mc-heads.net/skin/"+name);
            return image==null?null:new Skin(normalizeSkin(image),isSlim(image));
        }catch(Exception e){
            System.err.println("OTL: skin fallback failed for "+name+": "+e);
            return null;
        }
    }

    /** HD skins arrive at 128x128; the player model UVs assume 64x64, so scale those down. */
    static java.awt.image.BufferedImage normalizeSkin(java.awt.image.BufferedImage image){
        if(image.getWidth()==64&&image.getHeight()==64)return image;
        if(image.getWidth()!=128||image.getHeight()!=128)return image;
        java.awt.image.BufferedImage scaled=new java.awt.image.BufferedImage(64,64,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D graphics=scaled.createGraphics();
        try{graphics.drawImage(image,0,0,64,64,null);}finally{graphics.dispose();}
        return scaled;
    }

    private static String readString(String url)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL(url).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("User-Agent","OTL-Stats");
        int code=connection.getResponseCode();
        if(code!=200)throw new Exception("HTTP "+code+" for "+url);
        try(InputStream in=connection.getInputStream()){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buffer=new byte[8192];int read;
            while((read=in.read(buffer))>=0)out.write(buffer,0,read);
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }

    /** PNG download following redirects manually (HttpURLConnection will not cross protocols). */
    private static java.awt.image.BufferedImage downloadImage(String url)throws Exception{
        for(int hop=0;hop<5;hop++){
            HttpURLConnection connection=(HttpURLConnection)new URL(url).openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("User-Agent","OTL-Stats");
            int code=connection.getResponseCode();
            if(code>=300&&code<400){
                String location=connection.getHeaderField("Location");
                if(location==null)throw new Exception("HTTP "+code+" without Location for "+url);
                url=location;
                continue;
            }
            if(code!=200)throw new Exception("HTTP "+code+" for "+url);
            try(InputStream in=connection.getInputStream()){
                return javax.imageio.ImageIO.read(in);
            }
        }
        throw new Exception("too many redirects for "+url);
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
        parseGroups(profile,stats);
        parseFriends(profile,stats);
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
        JsonElement rankings=profile.get("rankings");        if(rankings!=null&&rankings.isJsonArray())for(JsonElement element:rankings.getAsJsonArray()){
            if(!element.isJsonObject())continue;
            JsonObject ranking=element.getAsJsonObject();
            Integer rating=ranking.has("rating")&&!ranking.get("rating").isJsonNull()?number(ranking,"rating"):null;
            stats.rankings.add(new RankEntry(number(ranking,"seriesId"),text(ranking,"rank"),rating));
        }
    }

    /** Rank badges from profile.groups, in the site's priority order; "#f55" expands per nibble. */
    private static void parseGroups(JsonObject profile,Stats stats){
        if(profile==null||!profile.has("groups")||!profile.get("groups").isJsonArray())return;
        for(JsonElement element:profile.getAsJsonArray("groups")){
            if(!element.isJsonObject())continue;
            JsonObject group=element.getAsJsonObject();
            String label=text(group,"displayName");
            if(label==null||label.isEmpty())continue;
            stats.badges.add(new RankBadge(label,
                cssColor(text(group,"badgeColor"),0xFF00AA00),cssColor(text(group,"badgeTextColor"),0xFFFFFFFF),
                number(group,"priority")));
        }
        stats.badges.sort(java.util.Comparator.comparingInt(b->b.badgePriority));
    }

    /** Friends from the profile page; the site lists up to 24 avatars and counts the rest. */
    private static void parseFriends(JsonObject profile,Stats stats){
        if(profile==null||!profile.has("friendships")||!profile.get("friendships").isJsonArray())return;
        for(JsonElement element:profile.getAsJsonArray("friendships")){
            if(!element.isJsonObject())continue;
            JsonObject friend=element.getAsJsonObject();
            String name=text(friend,"username");
            if(name==null||name.isEmpty())continue;
            UUID uuid=null;
            try{uuid=UUID.fromString(text(friend,"userUuid"));}catch(Exception ignored){}
            stats.friends.add(new Friend(uuid,name));
        }
    }

    private static int cssColor(String value,int fallback){
        if(value==null)return fallback;
        String hex=value.startsWith("#")?value.substring(1):value;
        try{
            if(hex.length()==3){
                int r=Integer.parseInt(hex.substring(0,1),16),g=Integer.parseInt(hex.substring(1,2),16),b=Integer.parseInt(hex.substring(2,3),16);
                return 0xFF000000|(r|(r<<4))<<16|(g|(g<<4))<<8|(b|(b<<4));
            }
            if(hex.length()==6)return 0xFF000000|Integer.parseInt(hex,16);
        }catch(Exception ignored){}
        return fallback;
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

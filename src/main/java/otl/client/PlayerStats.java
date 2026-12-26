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
        java.util.List<Trophy> trophies=new java.util.ArrayList<>();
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
        out.trophies=new ArrayList<>(base.trophies);
        return out;
    }

    /** One trophy card from the profile page; count includes the grouped child trophies. */
    static final class Trophy {
        final String title,description,iconName;final int color,count;
        Trophy(String title,String description,String iconName,int color,int count){
            this.title=title;this.description=description;this.iconName=iconName;this.color=color;this.count=count;
        }
    }

    /** One recent match from the v2 API: result, map, series, dates, teams and score summary. */
    static final class MatchEntry {
        final String result,map,series,date,matchId,mapImage,createdAt,score;
        MatchEntry(String result,String map,String series,String date,String matchId,String mapImage,String createdAt,String score){
            this.result=result;this.map=map;this.series=series;this.date=date;this.matchId=matchId;
            this.mapImage=mapImage;this.createdAt=createdAt;this.score=score;
        }
        String thumbnailUrl(){return mapImageUrl(mapImage,true);}
        String imageUrl(){return mapImageUrl(mapImage,false);}
        String scoreText(){return score==null||score.isEmpty()?"FFA":score;}
        String relativeTime(){return PlayerStats.relativeTime(createdAt!=null&&!createdAt.isEmpty()?createdAt:date);}
        /** Site wording for the match card: Victory, Defeat or Tie. */
        String resultLabel(){
            if("WIN".equals(result))return "Victory";
            if("LOSS".equals(result))return "Defeat";
            if("TIE".equals(result))return "Tie";
            return result==null||result.isEmpty()?"":Character.toUpperCase(result.charAt(0))+result.substring(1).toLowerCase(Locale.ROOT);
        }
    }

    /** One team in a match; null score falls back to 1 for the winner and 0 otherwise, like the site. */
    static final class MatchTeam {
        final int teamId,color;final String name;final Integer score;
        MatchTeam(int teamId,String name,Integer score,int color){
            this.teamId=teamId;this.name=name;this.score=score;this.color=color;
        }
        long shownScore(int winnerTeamId){return score!=null?score:(teamId==winnerTeamId?1:0);}
    }

    /** One participant's match statistics; damage values stay in half-hearts as the API sends them. */
    static final class MatchPlayer {
        final String username;final java.util.UUID uuid;final Integer teamId;
        final long kills,deaths,assists,killstreak,arrowsHit,arrowsShot,duration;
        final long wools,woolsTouched,flags,flagsPicked,cores,monuments;
        final double damageDealt,damageDealtBow,damageReceived,damageReceivedBow;
        MatchPlayer(String username,java.util.UUID uuid,Integer teamId,long kills,long deaths,long assists,long killstreak,
                long arrowsHit,long arrowsShot,double damageDealt,double damageDealtBow,double damageReceived,
                double damageReceivedBow,long wools,long woolsTouched,long flags,long flagsPicked,long cores,
                long monuments,long duration){
            this.username=username;this.uuid=uuid;this.teamId=teamId;this.kills=kills;this.deaths=deaths;this.assists=assists;
            this.killstreak=killstreak;this.arrowsHit=arrowsHit;this.arrowsShot=arrowsShot;
            this.damageDealt=damageDealt;this.damageDealtBow=damageDealtBow;this.damageReceived=damageReceived;
            this.damageReceivedBow=damageReceivedBow;this.wools=wools;this.woolsTouched=woolsTouched;
            this.flags=flags;this.flagsPicked=flagsPicked;this.cores=cores;this.monuments=monuments;this.duration=duration;
        }
    }

    /** Full match page data from the v2 match endpoint: teams, winner and every participant's stats. */
    static final class MatchDetail {
        final String matchId,map,mapImage,series,service,format,status,createdAt,startedAt,endedAt,winnerUsername;
        final int winnerTeamId;final long durationMillis;
        final java.util.List<MatchTeam> teams=new java.util.ArrayList<>();
        final java.util.List<MatchPlayer> players=new java.util.ArrayList<>();
        MatchDetail(String matchId,String map,String mapImage,String series,String service,String format,String status,
                String createdAt,String startedAt,String endedAt,String winnerUsername,int winnerTeamId,long durationMillis){
            this.matchId=matchId;this.map=map;this.mapImage=mapImage;this.series=series;this.service=service;
            this.format=format;this.status=status;this.createdAt=createdAt;this.startedAt=startedAt;
            this.endedAt=endedAt;this.winnerUsername=winnerUsername;this.winnerTeamId=winnerTeamId;
            this.durationMillis=durationMillis;
        }
        String scoreText(String result){
            if(teams.isEmpty())return "FFA";
            java.util.List<Long> scores=new java.util.ArrayList<>();
            for(MatchTeam team:teams)scores.add(team.shownScore(winnerTeamId));
            scores.sort((a,b)->"WIN".equals(result)?Long.compare(b,a):Long.compare(a,b));
            StringBuilder out=new StringBuilder();
            for(Long score:scores){if(out.length()>0)out.append(" - ");out.append(score);}
            return out.toString();
        }
        String winnerLabel(){
            if(teams.isEmpty())return winnerUsername==null?"FFA":"FFA - "+winnerUsername;
            for(MatchTeam team:teams)if(team.teamId==winnerTeamId)return team.name;
            return winnerUsername==null?"":winnerUsername;
        }
        /** Elapsed match time in the compact form used by the site, e.g. "2m 14s". */
        String durationText(){
            if(durationMillis<=0)return "-";
            long secs=durationMillis/1000,hours=secs/3600,mins=(secs%3600)/60,rest=secs%60;
            if(hours>0)return hours+"h "+mins+"m";
            if(mins>0)return mins+"m "+rest+"s";
            return rest+"s";
        }
        /** Start time in UTC, or an empty string when the API omitted it. */
        String whenText(){
            String iso=startedAt!=null&&!startedAt.isEmpty()?startedAt:createdAt;
            long millis=instantMillis(iso);
            if(millis<0)return iso==null?"":iso;
            return java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(java.time.ZoneOffset.UTC)
                .format(java.time.Instant.ofEpochMilli(millis))+" UTC";
        }
    }

    /** One friend entry from the profile page's friendships list. */
    static final class Friend {
        final UUID uuid;final String name;
        Friend(UUID uuid,String name){this.uuid=uuid;this.name=name;}
    }

    /** One parent series (a season) with the formats its child variants declare. */
    static final class SeriesOption {
        final int id;final String name,service;
        final boolean active;
        final java.util.List<String> formats=new java.util.ArrayList<>();
        final java.util.Map<String,Integer> formatIds=new java.util.HashMap<>();
        SeriesOption(int id,String name,String service,boolean active){
            this.id=id;this.name=name;this.service=service;this.active=active;
        }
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

    /** One username this account has used; changedAt is null for the original name. */
    static final class NameEntry {
        final String name,changedAt;
        NameEntry(String name,String changedAt){this.name=name;this.changedAt=changedAt;}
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
                        if(out.size()>=SKIN_HISTORY_MAX){f.delete();deleteModel(f);continue;}
                        newestMtime=Math.max(newestMtime,f.lastModified());
                        out.add(new Skin(image,readModel(f,image),f));
                    }catch(Exception bad){
                        if(out.size()>=SKIN_HISTORY_MAX){f.delete();deleteModel(f);}
                    }
                }
            }
            if(current!=null&&current.image!=null){
                java.awt.image.BufferedImage image=normalizeSkin(current.image);
                int match=-1;
                for(int i=0;i<out.size();i++)if(sameSkin(out.get(i).image,image)){match=i;break;}
                long stamp=Math.max(System.currentTimeMillis(),newestMtime+1);
                if(match==0){
                    Skin newest=out.get(0);
                    if(current.slim&&!newest.slim){
                        writeModel(newest.file,true);
                        out.set(0,new Skin(newest.image,true,newest.file));
                    }
                }else if(match>0){
                    Skin seen=out.remove(match);
                    boolean slim=seen.slim||current.slim;
                    if(slim&&!seen.slim)writeModel(seen.file,true);
                    if(seen.file!=null)seen.file.setLastModified(stamp);
                    out.add(0,new Skin(seen.image,slim,seen.file));
                }else{
                    java.io.File target=new java.io.File(dir.toFile(),stamp+".png");
                    for(int n=1;target.exists();n++)target=new java.io.File(dir.toFile(),stamp+"-"+n+".png");
                    if(javax.imageio.ImageIO.write(image,"png",target)){
                        target.setLastModified(stamp);
                        writeModel(target,current.slim);
                        out.add(0,new Skin(image,current.slim,target));
                    }else out.add(0,new Skin(image,current.slim,null));
                }
            }
            while(out.size()>SKIN_HISTORY_MAX){
                Skin gone=out.remove(out.size()-1);
                if(gone.file!=null){gone.file.delete();deleteModel(gone.file);}
            }
        }catch(Exception e){System.err.println("OTL: could not read skin history: "+e.getMessage());}
        if(out.isEmpty()&&current!=null&&current.image!=null)out.add(current);
        return out;
    }

    /** Stored beside each PNG because many skins paint the unused slim columns. */
    private static java.io.File modelFile(java.io.File png){
        return new java.io.File(png.getPath()+".model");
    }

    private static boolean readModel(java.io.File png,java.awt.image.BufferedImage image){
        try{
            java.io.File marker=modelFile(png);
            if(marker.isFile()){
                String type=new String(java.nio.file.Files.readAllBytes(marker.toPath()),StandardCharsets.UTF_8).trim();
                if("slim".equalsIgnoreCase(type))return true;
                if("classic".equalsIgnoreCase(type))return false;
            }
        }catch(Exception ignored){}
        return isSlim(image);
    }

    private static void writeModel(java.io.File png,boolean slim){
        if(png==null)return;
        try{java.nio.file.Files.write(modelFile(png).toPath(),(slim?"slim":"classic").getBytes(StandardCharsets.UTF_8));}
        catch(Exception ignored){}
    }

    private static void deleteModel(java.io.File png){
        if(png!=null)modelFile(png).delete();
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

    /** Direct unsigned session fetch: the client's session service returns an empty
     *  texture map for fabricated profiles (it only ever decodes signed tab-list data). */
    static String fetchTexturesValue(UUID uuid)throws Exception{
        String profileUrl="https://sessionserver.mojang.com/session/minecraft/profile/"
            +uuid.toString().replace("-","")+"?unsigned=true";
        JsonObject profile=new JsonParser().parse(readString(profileUrl)).getAsJsonObject();
        JsonElement properties=profile.get("properties");
        if(properties!=null&&properties.isJsonArray())for(JsonElement p:properties.getAsJsonArray())
            if(p.isJsonObject()&&"textures".equals(text(p.getAsJsonObject(),"name")))
                return text(p.getAsJsonObject(),"value");
        throw new Exception("no textures property");
    }

    private static Skin fetchSkinMojang(UUID uuid,String name){
        try{
            String texturesValue=fetchTexturesValue(uuid);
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

    /** Public skin history from Crafty and mcprofiles.me; each source is skipped when unavailable. */
    static List<Skin> fetchSkinHistory(UUID uuid,String name){
        List<Skin> out=new ArrayList<>();
        String query=uuid!=null?uuid.toString():name;
        if(query==null||query.isEmpty())return out;
        try{
            out.addAll(parseCraftySkins(readString("https://api.crafty.gg/api/v2/players/"+query)));
        }catch(Exception e){
            System.err.println("OTL: Crafty skin history fetch failed: "+e.getMessage());
        }
        try{
            String json=readString("https://mcprofiles.me/api/player/"+query);
            for(String[] entry:parseSkinHistory(json)){
                try{
                    java.awt.image.BufferedImage image=downloadImage(entry[0]);
                    if(image==null)continue;
                    image=normalizeSkin(image);
                    boolean slim=entry[1].isEmpty()?isSlim(image):"slim".equalsIgnoreCase(entry[1]);
                    out.add(new Skin(image,slim));
                }catch(Exception ignored){}
            }
        }catch(Exception e){
            System.err.println("OTL: mcprofiles skin history fetch failed: "+e.getMessage());
        }
        return out;
    }

    /** Crafty embeds the newest observed skins as base64 PNGs with an exact slim flag and date order. */
    static List<Skin> parseCraftySkins(String json){
        List<Skin> out=new ArrayList<>();
        if(json==null||json.isEmpty())return out;
        try{
            JsonObject data=child(new JsonParser().parse(json).getAsJsonObject(),"data");
            if(data==null||!data.has("skins")||!data.get("skins").isJsonArray())return out;
            for(JsonElement element:data.getAsJsonArray("skins")){
                if(!element.isJsonObject())continue;
                JsonObject item=element.getAsJsonObject();
                String texture=text(item,"texture");
                if(texture==null||texture.isEmpty())continue;
                try{
                    byte[] png=java.util.Base64.getDecoder().decode(texture);
                    java.awt.image.BufferedImage image=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
                    if(image==null)continue;
                    image=normalizeSkin(image);
                    boolean slim=item.has("slim")&&item.get("slim").isJsonPrimitive()?item.get("slim").getAsBoolean():isSlim(image);
                    out.add(new Skin(image,slim));
                    if(out.size()>=SKIN_HISTORY_MAX)break;
                }catch(Exception ignored){}
            }
        }catch(Exception ignored){}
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

    /** Resolves an offline player's account UUID from Crafty, so a later rename can be followed. */
    static UUID lookupUuid(String name){
        if(!validName(name))return null;
        try{
            JsonObject data=child(new JsonParser().parse(readString("https://api.crafty.gg/api/v2/players/"+name)).getAsJsonObject(),"data");
            String known=text(data,"username");
            if(known==null||!known.equalsIgnoreCase(name))return null;
            String uuid=text(data,"uuid");
            return uuid==null?null:UUID.fromString(uuid);
        }catch(Exception e){
            System.err.println("OTL: UUID lookup failed for "+name+": "+e.getMessage());
            return null;
        }
    }

    /** Full username history from Crafty's profile, newest first; empty when unavailable. */
    static List<NameEntry> fetchNameHistory(UUID uuid,String name){
        List<NameEntry> out=new ArrayList<>();
        String query=uuid!=null?uuid.toString():name;
        if(query==null||query.isEmpty())return out;
        try{
            out.addAll(parseNameHistory(readString("https://api.crafty.gg/api/v2/players/"+query)));
        }catch(Exception e){
            System.err.println("OTL: name history fetch failed: "+e.getMessage());
        }
        return out;
    }

    static List<NameEntry> parseNameHistory(String json){
        List<NameEntry> out=new ArrayList<>();
        if(json==null||json.isEmpty())return out;
        try{
            JsonObject data=child(new JsonParser().parse(json).getAsJsonObject(),"data");
            if(data==null||!data.has("usernames")||!data.get("usernames").isJsonArray())return out;
            for(JsonElement element:data.getAsJsonArray("usernames")){
                if(!element.isJsonObject())continue;
                JsonObject item=element.getAsJsonObject();
                if(item.has("hidden")&&item.get("hidden").isJsonPrimitive()&&item.get("hidden").getAsBoolean())continue;
                String name=text(item,"username");
                if(name==null||name.isEmpty())continue;
                out.add(new NameEntry(name,text(item,"changed_at")));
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
        for(int i=0;i<out.size();i++){
            Skin seen=out.get(i);
            if(!sameSkin(seen.image,skin.image))continue;
            if(skin.slim&&!seen.slim){
                writeModel(seen.file,true);
                out.set(i,new Skin(seen.image,true,seen.file));
            }
            return;
        }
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

    /** Standard slim arms use columns 40-53; a classic back face paints across 54-55. */
    static boolean isSlim(java.awt.image.BufferedImage image){
        if(image==null||image.getWidth()<56||image.getHeight()<32)return false;
        java.util.function.ToIntFunction<Integer> alpha=p->(p>>24)&0xFF;
        return alpha.applyAsInt(image.getRGB(44,24))>0
            &&alpha.applyAsInt(image.getRGB(54,24))==0&&alpha.applyAsInt(image.getRGB(55,24))==0;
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
        parseTrophies(profile,stats);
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
            JsonElement endedAt=series.get("endedAt");
            boolean active=endedAt==null||endedAt.isJsonNull();
            SeriesOption option=new SeriesOption(number(series,"seriesId"),name!=null?name.trim():"",service,active);
            String ownFormat=text(series,"format");
            JsonElement children=series.get("childrenSeries");
            if(children!=null&&children.isJsonArray()&&children.getAsJsonArray().size()>0){
                if(ownFormat!=null&&!ownFormat.isEmpty()){
                    option.formats.add(ownFormat);
                    option.formatIds.put(ownFormat,option.id);
                }
                for(JsonElement childElement:children.getAsJsonArray()){
                    if(!childElement.isJsonObject())continue;
                    JsonObject child=childElement.getAsJsonObject();
                    String format=text(child,"format");
                    if(format!=null&&!format.isEmpty()){
                        if(!option.formats.contains(format))option.formats.add(format);
                        option.formatIds.put(format,number(child,"seriesId"));
                    }
                }
            }else if(ownFormat!=null&&!ownFormat.isEmpty()){
                option.formats.add(ownFormat);
                option.formatIds.put(ownFormat,option.id);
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

    /** Trophy icon tiles use the site's Material icon names; grouped titles share the parent's art. */
    private static void parseTrophies(JsonObject profile,Stats stats){
        if(profile==null||!profile.has("trophies")||!profile.get("trophies").isJsonArray())return;
        for(JsonElement element:profile.getAsJsonArray("trophies")){
            if(!element.isJsonObject())continue;
            JsonObject trophy=element.getAsJsonObject();
            String title=text(trophy,"title");
            if(title==null||title.isEmpty())continue;
            int count=1;
            JsonElement children=trophy.get("childrenTrophies");
            if(children!=null&&children.isJsonArray())count+=children.getAsJsonArray().size();
            String icon=text(trophy,"iconName");
            stats.trophies.add(new Trophy(title,text(trophy,"description"),icon==null?"":icon,
                cssColor(text(trophy,"color"),0xFFF2C94C),count));
        }
    }

    /** Recent matches for one player; the API defaults to 10, but accepts up to 100 per request. */
    static List<MatchEntry> fetchMatches(String query){
        List<MatchEntry> out=new ArrayList<>();
        if(query==null||query.isEmpty())return out;
        try{
            out.addAll(parseMatches(readString("https://api.oc.tc/api/v2/users/"+query+"/matches?size=100")));
        }catch(Exception e){
            System.err.println("OTL: match history fetch failed: "+e.getMessage());
        }
        return out;
    }

    /** Full detail page data for one match; null when the id is invalid or the API is unreachable. */
    static MatchDetail fetchMatch(String matchId){
        if(matchId==null||!matchId.matches("[A-Za-z0-9]+"))return null;
        try{
            return parseMatchDetail(readString("https://api.oc.tc/api/v2/matches/"+matchId));
        }catch(Exception e){
            System.err.println("OTL: match detail fetch failed: "+e.getMessage());
            return null;
        }
    }

    static MatchDetail parseMatchDetail(String json){
        if(json==null||json.isEmpty())return null;
        try{
            JsonElement parsed=new JsonParser().parse(json);
            if(!parsed.isJsonObject())return null;
            JsonObject match=parsed.getAsJsonObject();
            if(text(match,"matchId")==null)return null;
            JsonObject map=child(match,"map");
            JsonObject series=child(match,"series");
            JsonObject winnerTeam=child(match,"winnerTeam");
            JsonObject winnerUser=child(match,"winnerUser");
            int winnerTeamId=winnerTeam==null?0:number(winnerTeam,"teamId");
            String startedAt=text(match,"startedAt"),endedAt=text(match,"endedAt"),createdAt=text(match,"createdAt");
            long started=instantMillis(startedAt),ended=instantMillis(endedAt);
            long duration=started>=0&&ended>=started?ended-started:0;
            MatchDetail detail=new MatchDetail(text(match,"matchId"),map==null?"Unknown map":text(map,"name"),
                map==null?null:text(map,"image"),series==null?null:text(series,"name"),
                series==null?null:text(series,"service"),series==null?null:text(series,"format"),
                text(match,"status"),createdAt,startedAt,endedAt,
                winnerUser==null?null:text(winnerUser,"username"),winnerTeamId,duration);
            JsonElement teams=match.get("teams");
            if(teams!=null&&teams.isJsonArray()){
                for(JsonElement element:teams.getAsJsonArray()){
                    if(!element.isJsonObject())continue;
                    JsonObject team=element.getAsJsonObject();
                    Integer score=team.has("score")&&!team.get("score").isJsonNull()?number(team,"score"):null;
                    String name=text(team,"name");
                    detail.teams.add(new MatchTeam(number(team,"teamId"),name==null?"":name,score,
                        cssColor(text(team,"color"),0xFFFFFFFF)));
                    // Team matches nest the participants under each team; FFA keeps them top-level.
                    JsonElement nested=team.get("participations");
                    if(nested!=null&&nested.isJsonArray())addParticipations(detail,nested);
                }
            }
            if(detail.players.isEmpty()){
                JsonElement parts=match.get("participations");
                if(parts!=null&&parts.isJsonArray())addParticipations(detail,parts);
            }
            detail.players.sort((a,b)->{
                int cmp=Long.compare(b.kills,a.kills);
                return cmp!=0?cmp:Long.compare(a.deaths,b.deaths);
            });
            return detail;
        }catch(Exception e){
            return null;
        }
    }

    private static void addParticipations(MatchDetail detail,JsonElement parts){
        if(parts==null||!parts.isJsonArray())return;
        for(JsonElement element:parts.getAsJsonArray()){
            if(!element.isJsonObject())continue;
            JsonObject part=element.getAsJsonObject();
            JsonObject user=child(part,"user"),stats=child(part,"stats");
            String username=user==null?null:text(user,"username");
            if(username==null||stats==null)continue;
            java.util.UUID uuid=null;
            try{uuid=java.util.UUID.fromString(text(user,"userUuid"));}catch(Exception ignored){}
            Integer teamId=part.has("teamId")&&!part.get("teamId").isJsonNull()?number(part,"teamId"):null;
            detail.players.add(new MatchPlayer(username,uuid,teamId,longNumber(stats,"kills"),longNumber(stats,"deaths"),
                longNumber(stats,"assists"),longNumber(stats,"killstreak"),longNumber(stats,"arrowsHit"),
                longNumber(stats,"arrowsShot"),decimal(stats,"damageDealt"),decimal(stats,"damageDealtBow"),
                decimal(stats,"damageReceived"),decimal(stats,"damageReceivedBow"),longNumber(stats,"wools"),
                longNumber(stats,"woolsTouched"),longNumber(stats,"flags"),longNumber(stats,"flagsPicked"),
                longNumber(stats,"cores"),longNumber(stats,"monuments"),longNumber(part,"duration")));
        }
    }

    /** Relative time like the site's match cards: "10 mins ago", "2 hours ago", "3 days ago". */
    static String relativeTime(String iso){
        return relativeTime(iso,System.currentTimeMillis());
    }

    static String relativeTime(String iso,long nowMillis){
        if(iso==null||iso.isEmpty())return "";
        long then=instantMillis(iso);
        if(then<0)return iso.length()>=10?iso.substring(0,10):iso;
        long seconds=Math.max(0,(nowMillis-then)/1000);
        if(seconds<45)return "just now";
        if(seconds<90)return "1 min ago";
        if(seconds<3600)return (seconds/60)+" mins ago";
        if(seconds<5400)return "1 hour ago";
        if(seconds<86400)return (seconds/3600)+" hours ago";
        if(seconds<172800)return "1 day ago";
        if(seconds<2592000)return (seconds/86400)+" days ago";
        if(seconds<5184000)return "1 month ago";
        if(seconds<31536000)return (seconds/2592000)+" months ago";
        if(seconds<63072000)return "1 year ago";
        return (seconds/31536000)+" years ago";
    }

    private static long instantMillis(String iso){
        if(iso==null||iso.isEmpty())return -1;
        try{return java.time.Instant.parse(iso).toEpochMilli();}catch(Exception ignored){return -1;}
    }

    static List<MatchEntry> parseMatches(String json){
        List<MatchEntry> out=new ArrayList<>();
        if(json==null||json.isEmpty())return out;
        try{
            JsonElement parsed=new JsonParser().parse(json);
            if(!parsed.isJsonArray())return out;
            for(JsonElement element:parsed.getAsJsonArray()){
                if(!element.isJsonObject())continue;
                JsonObject item=element.getAsJsonObject();
                JsonObject match=child(item,"match");
                if(match==null)continue;
                JsonObject map=child(match,"map");
                JsonObject series=child(match,"series");
                String date=text(match,"startedAt");
                if(date==null||date.isEmpty())date=text(match,"createdAt");
                if(date!=null&&date.length()>=10)date=date.substring(0,10);
                String seriesName=series==null?null:text(series,"name");
                String format=series==null?null:text(series,"format");
                if(seriesName==null||seriesName.isEmpty())seriesName=format!=null?format:"";
                else if(format!=null&&!format.isEmpty())seriesName=seriesName+" - "+format;
                String result=text(item,"result");
                String upper=result==null?"":result.toUpperCase(Locale.ROOT);
                String mapName=map==null?"Unknown map":text(map,"name");
                out.add(new MatchEntry(upper,mapName==null?"Unknown map":mapName,seriesName,date,
                    text(match,"matchId"),map==null?null:text(map,"image"),text(match,"createdAt"),
                    matchScore(match,upper)));
            }
        }catch(Exception ignored){}
        return out;
    }

    /** Team scores with the site's 1/0 fallback, ordered winner-first; empty for a team-less FFA. */
    private static String matchScore(JsonObject match,String result){
        JsonObject winner=child(match,"winnerTeam");
        if(winner==null&&child(match,"winnerUser")!=null)return "";
        int winnerId=winner==null?0:number(winner,"teamId");
        JsonElement teams=match.get("teams");
        if(teams==null||!teams.isJsonArray())return "";
        List<Long> scores=new ArrayList<>();
        for(JsonElement element:teams.getAsJsonArray()){
            if(!element.isJsonObject())continue;
            JsonObject team=element.getAsJsonObject();
            JsonElement score=team.get("score");
            long value;
            if(score!=null&&!score.isJsonNull()){
                try{value=score.getAsLong();}catch(Exception bad){value=number(team,"teamId")==winnerId?1:0;}
            }else value=number(team,"teamId")==winnerId?1:0;
            scores.add(value);
        }
        if(scores.isEmpty())return "";
        scores.sort((a,b)->"WIN".equals(result)?Long.compare(b,a):Long.compare(a,b));
        StringBuilder out=new StringBuilder();
        for(Long score:scores){if(out.length()>0)out.append(" - ");out.append(score);}
        return out.toString();
    }

    /** Rank emblem shown on the site's Active Ratings rows; unranked has its own art. */
    static String rankImageUrl(String rank){
        String id=rank==null||rank.isEmpty()?"unranked":rank.toLowerCase(Locale.ROOT);
        return id.matches("[a-z0-9_]+")?"https://oc.tc/img/ranks/"+id+".png":null;
    }

    /** Map banner from oc.tc's asset host; the smaller -thumb file is enough for the card. */
    static String mapImageUrl(String image,boolean thumb){
        if(image==null||!image.matches("[A-Za-z0-9][A-Za-z0-9_.-]*\\.png"))return null;
        String file=thumb?image.substring(0,image.length()-4)+"-thumb.png":image;
        return "https://assets.oc.tc/map-images/"+file;
    }

    /** Downloads one PNG for the stats UI; null when the image is missing or offline. */
    static java.awt.image.BufferedImage fetchImage(String url){
        if(url==null)return null;
        try{return downloadImage(url);}catch(Exception e){return null;}
    }

    private static final String[] CSS_NAMES={
        "plum=dda0dd","palevioletred=db7093","gold=ffd700","goldenrod=daa520","orange=ffa500","darkorange=ff8c00",
        "tomato=ff6347","crimson=dc143c","red=ff0000","maroon=800000","deeppink=ff1493","hotpink=ff69b4",
        "orchid=da70d6","violet=ee82ee","purple=800080","indigo=4b0082","slateblue=6a5acd","royalblue=4169e1",
        "blue=0000ff","navy=000080","dodgerblue=1e90ff","deepskyblue=00bfff","skyblue=87ceeb","cyan=00ffff",
        "turquoise=40e0d0","mediumturquoise=48d1cc","teal=008080","mediumseagreen=3cb371","seagreen=2e8b57",
        "forestgreen=228b22","green=008000","lime=00ff00","limegreen=32cd32","yellowgreen=9acd32","olive=808000",
        "khaki=f0e68c","brown=a52a2a","saddlebrown=8b4513","sienna=a0522d","chocolate=d2691e","peru=cd853f",
        "salmon=fa8072","lightsalmon=ffa07a","coral=ff7f50","indianred=cd5c5c","firebrick=b22222","silver=c0c0c0",
        "gray=808080","black=000000","white=ffffff","yellow=ffff00","lightgray=d3d3d3","darkgray=a9a9a9",
        "lightblue=add8e6","lightgreen=90ee90","lightcoral=f08080","tan=d2b48c","beige=f5f5dc","ivory=fffff0",
        "azure=f0ffff","lavender=e6e6fa","magenta=ff00ff","fuchsia=ff00ff"
    };
    private static int cssName(String name){
        for(String entry:CSS_NAMES){
            int eq=entry.indexOf('=');
            if(entry.regionMatches(0,name,0,eq)&&name.length()==eq)
                return 0xFF000000|Integer.parseInt(entry.substring(eq+1),16);
        }
        return -1;
    }

    static int cssColor(String value,int fallback){
        if(value==null)return fallback;
        String hex=value.trim().toLowerCase(Locale.ROOT);
        if(!hex.startsWith("#")){
            int named=cssName(hex);
            return named==-1?fallback:named;
        }
        hex=hex.substring(1);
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

package otl.client;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Who else has OTL running in this world.
 *
 * <p>Every client announces its own name on join and every few seconds after, and forgets a name
 * it has not heard from. A name only counts when the game server also lists that player in the
 * world, so a forged message cannot invent a person: it can only name someone who is already there.
 *
 * <p>That check is the whole trust model. Nothing here is stored, and nothing is sent but a name.
 */
final class OtlPresence {
    private static final String EVENT="here";
    private static final long ANNOUNCE_MS=10000;
    /** Three missed announcements, so one network hiccup does not read as "they left". */
    private static final long EXPIRE_MS=35000;
    /** A flood of invented names must not grow the map without bound. */
    private static final int MAX_NAMES=200;

    private static final Map<String,Long> SEEN=new ConcurrentHashMap<>();
    private static boolean subscribed;
    private static long announced;

    private OtlPresence(){}

    static boolean enabled(){
        UtilitySettings.load();
        return UtilitySettings.boardShare&&OtlService.available();
    }

    /** Once per client tick, while a world is loaded. */
    static void tick(){
        if(!enabled()){
            SEEN.clear();
            return;
        }
        subscribe();
        OtlService.start();
        long now=System.currentTimeMillis();
        for(Map.Entry<String,Long> entry:SEEN.entrySet())
            if(now-entry.getValue()>EXPIRE_MS)SEEN.remove(entry.getKey());
        if(now-announced<ANNOUNCE_MS)return;
        announced=now;
        announce();
    }

    /** Other OTL users on this server right now, sorted so the list never reorders. */
    static List<String> here(){
        Minecraft mc=MinecraftAccess.get();
        if(mc==null||mc.theWorld==null)return Collections.emptyList();
        String self=mc.thePlayer==null?"":mc.thePlayer.getName();
        return here(roster(mc),self);
    }

    /** Pure: the announced names the server's roster confirms, minus yourself. */
    static List<String> here(Set<String> roster,String self){
        List<String> names=new ArrayList<>();
        for(String name:SEEN.keySet()){
            if(name.equalsIgnoreCase(self))continue;
            if(roster.contains(name.toLowerCase(Locale.ROOT)))names.add(name);
        }
        Collections.sort(names,String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /**
     * Who the client counts as on this server: the tab list, which also holds players in other
     * matches, falling back to the world while the list is still empty.
     */
    private static Set<String> roster(Minecraft mc){
        Set<String> names=new HashSet<>();
        try{
            if(mc.getNetHandler()!=null)for(NetworkPlayerInfo info:mc.getNetHandler().getPlayerInfoMap()){
                String profile=info.getGameProfile().getName();
                // PGM's tab-sorting rows are "|xx-uuid" keys; the real name is in the display text.
                if(TeamBar.realPlayer(profile))names.add(profile.toLowerCase(Locale.ROOT));
                else if(info.getDisplayName()!=null){
                    Matcher tokens=TAB_TOKEN.matcher(ChatRules.plain(info.getDisplayName().getFormattedText()));
                    while(tokens.find())names.add(tokens.group().toLowerCase(Locale.ROOT));
                }
            }
        }catch(RuntimeException racing){
            // Netty rewrites the tab list on its own thread; the next frame reads it whole.
            names.clear();
        }
        if(names.isEmpty())for(EntityPlayer player:mc.theWorld.playerEntities)
            names.add(player.getName().toLowerCase(Locale.ROOT));
        return names;
    }

    private static final Pattern TAB_TOKEN=Pattern.compile("[A-Za-z0-9_]+");

    static void reset(){
        SEEN.clear();
        announced=0;
    }

    /** How many names are held, including ones for players who are not here. Test hook. */
    static int known(){return SEEN.size();}

    private static void subscribe(){
        if(subscribed)return;
        subscribed=true;
        OtlService.subscribe(OtlPresence::receive);
    }

    private static void announce(){
        Minecraft mc=MinecraftAccess.get();
        if(mc==null||mc.thePlayer==null)return;
        JsonObject payload=new JsonObject();
        payload.addProperty("n",mc.thePlayer.getName());
        OtlService.send(EVENT,payload);
    }

    static void receive(String event,JsonObject payload){
        if(!EVENT.equals(event))return;
        String name=name(payload);
        if(name.isEmpty())return;
        if(SEEN.size()>=MAX_NAMES&&!SEEN.containsKey(name))return;
        boolean first=SEEN.isEmpty();
        SEEN.put(name,System.currentTimeMillis());
        if(first)System.out.println("OTL: presence tracked "+name);
    }

    private static String name(JsonObject payload){
        try{
            if(!payload.has("n")||!payload.get("n").isJsonPrimitive())return "";
            String name=payload.get("n").getAsString();
            return plausible(name)?name:"";
        }catch(RuntimeException bad){
            return "";
        }
    }

    /** A name that could be a real account: Minecraft's own alphabet, and no longer than one. */
    static boolean plausible(String name){
        if(name==null||name.isEmpty()||name.length()>16)return false;
        for(int i=0;i<name.length();i++){
            char c=name.charAt(i);
            boolean ok=(c>='a'&&c<='z')||(c>='A'&&c<='Z')||(c>='0'&&c<='9')||c=='_';
            if(!ok)return false;
        }
        return true;
    }
}

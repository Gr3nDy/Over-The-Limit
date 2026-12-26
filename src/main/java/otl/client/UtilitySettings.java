package otl.client;

import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/** Preferences only. Chat content, private names and drafts are never serialized. */
public final class UtilitySettings {
    private static boolean loaded;
    /** Active profile name; profiles keep their own HUD positions and module settings. */
    static String profile="Default";
    /** Master switch: off removes every feature listener and leaves only the menu (P) and /otl. */
    public static boolean otlEnabled=true;
    static boolean enabled(){return otlEnabled;}
    public static boolean chat=true, counts=true, otherFaces=true, showTabChat=true, mapPreview=true;
    /** Keep the channel strip off the HUD and draw it only while the chat is open. */
    public static boolean tabChatTypingOnly=true;
    static boolean previewOnCommand=true;
    static boolean largeMapPreview=false;
    /** Autovote module master: its screen owns the two pick modes and the unvote. */
    public static boolean autovote=false;
    static boolean autoVoteFavorites=false,autoVoteRandom=false;
    /** Undo the autovotes after a gap, so the vote still pays out but holds no map. */
    static boolean autoUnvote=false;
    /** Milliseconds between voting and unvoting; too short and the server may not count it. */
    static int autoUnvoteDelay=4000;
    /** Client-only chat notices when observer AFK pauses autovote and when moving enables it again. */
    static boolean autoVoteAfkMessages=true;
    /** Gallery filters: source 0 all, 1 Community, 2 Public; mode is the folder name. */
    static int gallerySource=0;
    static String galleryMode="",galleryVariant="";
    /** -1 any, 0 free-for-all, otherwise an exact team count. */
    static int galleryTeams=-1;
    static boolean galleryFavoritesOnly=false,galleryBundledOnly=false;
    public static boolean leftHand=true;
    public static boolean bowOptimizer=true;
    static boolean bowOptimization=false,bowAccuracy=true;
    /** Draws a small charge bar under the crosshair while a bow is drawn. */
    static boolean bowChargeBar=true;
    static boolean bowArrowTrail=false,bowHideArrowParticles=false;
    static int bowOwnTrailColor=-1,bowOtherTrailColor=-1;
    static boolean bowAccuracyPrefix=true;
    static BowAccuracy.Mode bowAccuracyMode=BowAccuracy.Mode.HOLDING_BOW;
    static boolean bowAccuracyAnimate=true;
    static int bowAccuracyOpacity=25,bowAccuracyDecimals=2,bowAccuracySize=100;
    static int bowAccuracyFadeIn=0,bowAccuracyFadeOut=50;
    public static boolean minimap=true;
    static boolean minimapStatic=false,minimapCutaway=true,minimapBorder=true;
    static boolean minimapHideUnavailable=false;
    static boolean minimapRotate=true,minimapCardinals=true,minimapCoordinates=true;
    static int minimapSize=100,minimapOpacity=25,minimapLargeOpacity=100;
    public static int minimapLargeBackground=25;
    public static int minimapZoom=2,minimapAltZoom=4;
    public static int minimapHeadSize=125;
    static boolean bowHitSound=false,bowKillSound=false,bowHitMarker=true;
    static int bowHitMarkerSize=100;
    static boolean mainHandLeft=true;
    static LeftHand.Type handType=LeftHand.Type.BLOCKS;
    static int tabChatPosition=0;
    static String tabPositionLabel(){
        return new String[]{"Bottom Left","Bottom Right","Top Left","Top Right"}[Math.max(0,Math.min(3,tabChatPosition))];
    }
    public static boolean faceRig=true;
    /** Limb animation: a breathing sway for everyone, plus a skateboard. */
    public static boolean playerAnimation=true;
    /** Show other OTL players' boards, and share your own, over the OTL Supabase project. */
    public static boolean boardShare=true;
    /** Grind sparks shown behind the board while riding a rail. */
    public static boolean skateSparks=true;
    /** Arcade points for tricks and grinds, with the bundled chime. */
    public static boolean skateScore=true;
    /** Trick popup size, as a percentage of the baked art's natural width. */
    public static int skateComboScale=100;
    /** Which deck design the board renders with; see {@link SkateboardSkins}. */
    public static int skateSkin=0;
    /** Top-centre team bar: heads per team with the match timer in the middle. */
    public static boolean teamBar=false;
    /** Heads per side (1-75) and the bar's scale; below 10 heads they stay full size. */
    public static int teamBarPlayers=10,teamBarSize=90,teamBarDeadOpacity=50;
    public static int teamBarBackgroundOpacity=25,teamBarOutlineOpacity=25;
    public static boolean teamBarHideBoss=false;
    public static boolean teamBarHideVanillaBossHealth=false;
    public static boolean teamBarHideOnTab=true;
    /** Hide the vanilla sidebar, which repeats the clock and objectives the bar already shows. */
    public static boolean teamBarHideScoreboard=true;
    /** Draw each head as a rounded tile instead of a square one. */
    public static boolean teamBarRoundedHeads=false;
    /** Show each team's alive count instead of its heads. The one display switch. */
    public static boolean teamBarNumbers=false;
    /** Middle-clicking the player list opens a clickable list with the same player actions. */
    public static boolean tabPlayerMenu=true;
    /** One chat line on join when a newer release is on GitHub. */
    public static boolean updateNotice=true;
    /** Keep showing the bar while watching as an observer. */
    public static boolean teamBarObserver=true;
    /** PGM's objective rows - wool states, goal statuses and scores - beside the match clock. */
    public static boolean teamBarObjectives=true;
    public static boolean teamBarControlPoints=true;
    /** Line above the clock: 0 off, 1 the map name, 2 the gamemode from the sidebar title. */
    public static int teamBarHeader=1;
    public static boolean killFeed=true,hideKillChat=true;
    static KillFeedRules.HeadMode killFeedHeads=KillFeedRules.HeadMode.ALL;
    static KillFeedRules.FilterMode killFeedFilter=KillFeedRules.FilterMode.ALL;
    static int killFeedSize=79,killBorderOpacity=100,killBorderColor=0xFFBD45,deathBorderColor=0xFF5555,assistBorderColor=0x55FFFF;
    static int killBackgroundOpacity=0,tabHudSize=100;
    static boolean killFeedSlide=true;
    public static boolean killConfirm=false;
    static boolean killConfirmSounds=false;
    static boolean totalExpKills=false;
    static boolean killConfirmPlayerHead=false;
    static boolean hideKillConfirmChat=true;
    static int killConfirmSize=75,killConfirmOpacity=0;
    static int killFeedRows=5,killFeedSeconds=10;
    public static final Map<String,HudLayout.Position> hudPositions=new HashMap<>();
    static final Set<String> mapFavorites=new LinkedHashSet<>();
    /** Client-side ignore list; shared across profiles and empty by default. */
    static final Set<String> ignoredPlayers=new LinkedHashSet<>();
    /** Ignored accounts with a known UUID, so a rename is picked up from the tab list. */
    static final Map<String,String> ignoredIds=new LinkedHashMap<>();
    static final int MAX_IGNORED=200;
    /** Lower-case copies read from the netty chat thread, swapped whole on every change. */
    private static volatile Set<String> ignoredLower=Collections.emptySet();
    private static volatile Set<String> ignoredIdLower=Collections.emptySet();
    static String favoriteKey(String path){
        if(path==null)return null;
        if(path.endsWith("/map.png"))path=path.substring(0,path.length()-8);
        if(path.startsWith("PublicMaps/")&&!path.startsWith("PublicMaps/main/")||path.startsWith("CommunityMaps/")&&!path.startsWith("CommunityMaps/master/"))return null;
        if(!path.startsWith("PublicMaps/main/")&&!path.startsWith("CommunityMaps/master/"))path="CommunityMaps/master/"+path;
        if(path.length()>256||path.indexOf('\\')>=0||path.indexOf(':')>=0||path.matches(".*[\\r\\n\\t].*")||!path.matches("(?:PublicMaps/main|CommunityMaps/master)(?:/[^/]+)+"))return null;
        for(String part:path.split("/"))if(part.equals(".")||part.equals(".."))return null;
        return path;
    }
    static void refreshIgnoredLower(){
        Set<String> lower=new HashSet<>();
        for(String name:ignoredPlayers)lower.add(name.toLowerCase(Locale.ROOT));
        ignoredLower=Collections.unmodifiableSet(lower);
        Set<String> ids=new HashSet<>();
        for(String name:ignoredIds.values())ids.add(name.toLowerCase(Locale.ROOT));
        ignoredIdLower=Collections.unmodifiableSet(ids);
    }
    static boolean isIgnored(String name){
        if(name==null||name.isEmpty())return false;
        String lower=name.toLowerCase(Locale.ROOT);
        return ignoredLower.contains(lower)||ignoredIdLower.contains(lower);
    }
    static String ignoredLiteral(String name){
        if(name==null)return null;
        for(String ignored:ignoredPlayers)if(ignored.equalsIgnoreCase(name))return ignored;
        return null;
    }
    static String ignoredIdForName(String name){
        if(name==null)return null;
        for(Map.Entry<String,String> entry:ignoredIds.entrySet())
            if(entry.getValue().equalsIgnoreCase(name))return entry.getKey();
        return null;
    }
    static String ignoredName(String name){
        String literal=ignoredLiteral(name);
        if(literal!=null)return literal;
        String id=ignoredIdForName(name);
        return id==null?null:ignoredIds.get(id);
    }
    static int ignoredCount(){return ignoredPlayers.size()+ignoredIds.size();}
    static boolean addIgnored(String name){
        if(!PlayerStats.validName(name)||ignoredCount()>=MAX_IGNORED||ignoredName(name)!=null)return false;
        ignoredPlayers.add(name);refreshIgnoredLower();return true;
    }
    static boolean addIgnoredId(String uuid,String name){
        String id;
        try{id=java.util.UUID.fromString(uuid).toString();}catch(RuntimeException bad){return false;}
        if(!PlayerStats.validName(name))return false;
        if(!ignoredIds.containsKey(id)&&ignoredLiteral(name)==null&&ignoredCount()>=MAX_IGNORED)return false;
        for(String literal:new ArrayList<>(ignoredPlayers))
            if(literal.equalsIgnoreCase(name)||ignoredIdForName(literal)!=null)ignoredPlayers.remove(literal);
        String stale=ignoredIdForName(name);
        if(stale!=null&&!stale.equals(id))ignoredIds.remove(stale);
        ignoredIds.put(id,name);refreshIgnoredLower();return true;
    }
    /** Keeps the two lists disjoint (a UUID entry wins over a literal name) and their total capped. */
    static void normalizeIgnored(){
        for(String literal:new ArrayList<>(ignoredPlayers))if(ignoredIdForName(literal)!=null)ignoredPlayers.remove(literal);
        while(ignoredCount()>MAX_IGNORED&&!ignoredPlayers.isEmpty()){
            Iterator<String> it=ignoredPlayers.iterator();it.next();it.remove();
        }
        while(ignoredCount()>MAX_IGNORED&&!ignoredIds.isEmpty()){
            Iterator<Map.Entry<String,String>> it=ignoredIds.entrySet().iterator();it.next();it.remove();
        }
        refreshIgnoredLower();
    }
    static boolean updateIgnoredIdName(String uuid,String name){
        if(uuid==null||!PlayerStats.validName(name)||!ignoredIds.containsKey(uuid))return false;
        if(name.equals(ignoredIds.get(uuid)))return false;
        ignoredIds.put(uuid,name);refreshIgnoredLower();return true;
    }
    static boolean removeIgnored(String name){
        if(name==null)return false;
        String literal=ignoredLiteral(name);
        if(literal!=null){ignoredPlayers.remove(literal);refreshIgnoredLower();return true;}
        String id=ignoredIdForName(name);
        if(id!=null){ignoredIds.remove(id);refreshIgnoredLower();return true;}
        return false;
    }
    static List<String> ignoredPlayerList(){
        List<String> out=new ArrayList<>(ignoredPlayers);
        out.addAll(ignoredIds.values());
        return out;
    }
    public static boolean rememberDrafts=false, unlimitedHistory=true, cycleTabs=true, bubbles=true, bubbleTeamAndChat=true, regionOverlay=false, customVotebook=false;
    /** Touchdown maps: a 3D football item and floating footballs instead of the flag banners. */
    public static boolean touchdown=true;
    public static boolean touchdownFootball3d=true, touchdownHideBallParticles=true;
    /** Temporary player celebration when a touchdown is scored. */
    public static boolean touchdownCard=true;
    public static int touchdownCardAnimation=2;
    /** A contrail behind the thrown ball, drawn as a line strip instead of particles. */
    public static boolean touchdownTrail=true;
    /** A sky beam over whoever wears the flag on a Touchdown map, coloured like their nametag. */
    public static boolean touchdownBeam=true;
    /** Capture the flag: flag carrier helpers. Off until the player asks for them. */
    public static boolean ctf=false;
    /** A bobbing arrow in the flag's colour above whoever carries a flag, and over a dropped one. */
    public static boolean ctfCarrierMarker=true, ctfLooseFlagMarker=true;
    /** A beam up to the sky over whoever carries a flag, fading as you get near. */
    public static boolean ctfBeam=true;
    /** Event Subtitles: PGM's pickup and capture broadcasts as an action-bar subtitle. Off until asked for. */
    public static boolean subtitles=false;
    /** A subtitle when an objective is picked up or captured, instead of chat text only. */
    public static boolean subtitlePickup=true, subtitleCapture=true;
    /** When a subtitle replaces a pickup/capture broadcast, it is not also printed in chat. */
    public static boolean subtitleHideChat=true;
    /** Boat HUD: brightest when facing northwest, since placed boats always leave facing that way. */
    public static boolean boatHud=false;
    /** Boat icon base size in percent; the HUD editor's corner drag sets it. */
    public static int boatHudSize=100;
    /** Boat icon opacity in percent while not facing northwest; 100 shows no difference at all. */
    public static int boatHudOpacity=25;
    /** Show the boat icon only while a boat is in hand; off shows it all the time. */
    public static boolean boatHudHoldingOnly=false;
    /** Show the boat icon only while riding a boat; off shows it all the time. */
    public static boolean boatHudRidingOnly=false;
    /** An arrow on the icon always pointing northwest; hidden while already facing that way. */
    public static boolean boatHudArrow=true;
    /** Destroy the monument: markers over the blocks that have to come down. Off until asked. */
    public static boolean dtm=false;
    /** A bobbing arrow over each monument block, centred on it even when it is 2x2. */
    public static boolean dtmArrow=true;
    /** An outline box around each monument block, in the picked colour. */
    public static boolean dtmOutline=true;
    /** Outline and arrow colour as RGB; the picker on the DTM page sets it, module reset restores white. */
    public static int dtmOutlineColor=0xFFFFFF;
    /** Outline box growth in percent of the blocks' own size; 0 is exact, negative shrinks. */
    public static int dtmOutlinePad=0;
    /** Auto GG: say "gg" once when the match ends. Off by default: it speaks for the player. */
    public static boolean autoGg=true;
    /** Milliseconds to wait before saying gg; 0 says it on the next tick. */
    static int autoGgDelay=3600;
    /** Spread the wait anywhere up to the delay instead of always using exactly it. */
    static boolean autoGgRandom=false;
    public static boolean regionHud=false;
    public static boolean regionBuildable=false;
    static boolean regionHudPrefix=true;
    static int regionHudBackground=25;
    static int bubbleCharacters=80, bubbleSeconds=4;
    /** One opacity for the whole chat: the backdrop behind each line and the channel tab strip. */
    static int chatBackgroundOpacity=100;
    /** Set once the slider has been used, so a first run leaves the player's own chat opacity alone. */
    static boolean chatBackgroundSet;
    /** Draw the chat scrollbar while browsing history. */
    static boolean chatScrollbar=true;
    static final Map<String,String> selected=new HashMap<>();
    /** Extra hosts allowed in addition to oc.tc, for a local test server. */
    static final Set<String> devHosts=new LinkedHashSet<>();
    /** Set when an unreadable settings file could not be backed up, so saving cannot overwrite it. */
    private static boolean corrupt;
    /**
     * Last value OTL sent for each PGM server setting, keyed by PGM's setting name. The server holds
     * the real value; this only drives the highlighted choice on the PGM settings page.
     */
    static final Map<String,Integer> pgmSettings=new TreeMap<>();
    static Path path(){return ConfigDir.parts("settings.json").toPath();}
    static void load(){
        if(loaded)return;loaded=true;
        JsonObject j=null;
        Path file=path();
        try{
            if(Files.exists(file))j=new JsonParser().parse(new String(Files.readAllBytes(file),StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(Exception e){
            System.err.println("Overcast Utilities: could not load settings: "+e.getMessage());
            try{
                Path bad=file.resolveSibling("settings.json.bad");
                Files.move(file,bad,StandardCopyOption.REPLACE_EXISTING);
                System.err.println("Overcast Utilities: unreadable settings kept as "+bad.getFileName());
            }catch(Exception move){
                corrupt=true;
                System.err.println("Overcast Utilities: could not back up unreadable settings; saving disabled");
            }
        }
        if(j!=null){
            read(j);
            // Profiles written before the Autovote module kept these two without a master switch.
            if(!j.has("autovote")&&(autoVoteFavorites||autoVoteRandom))autovote=true;
        }
        // The All tab is drawn by the client's own chat, which only reads this vanilla setting, so
        // the mod's single background slider is pushed into it. Until the slider is used the
        // player's own options.txt value stays as it is.
        applyChatBackground();
        Profiles.ensureDefault();
    }
    /** Pushes the chat background into vanilla's own setting, which draws the All tab. */
    static void applyChatBackground(){
        if(!chatBackgroundSet)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc!=null)mc.gameSettings.chatOpacity=chatBackgroundOpacity/100F;
    }
    static void read(JsonObject j){
        read(j,"profile",e->profile=Profiles.safeName(e.getAsString()));
        read(j,"otl_enabled",e->otlEnabled=e.getAsBoolean());
        read(j,"profile_order",e->{Profiles.profileOrder.clear();for(JsonElement el:e.getAsJsonArray())Profiles.profileOrder.add(Profiles.safeName(el.getAsString()));});
        read(j,"reliable_chat",e->chat=e.getAsBoolean());
        read(j,"face_rig",e->faceRig=e.getAsBoolean());
        read(j,"player_animation",e->playerAnimation=e.getAsBoolean());
        read(j,"board_share",e->boardShare=e.getAsBoolean());
        read(j,"skate_sparks",e->skateSparks=e.getAsBoolean());
        read(j,"skate_score",e->skateScore=e.getAsBoolean());
        read(j,"skate_combo_scale",e->skateComboScale=e.getAsInt());
        read(j,"skate_skin",e->skateSkin=e.getAsInt());
        Loadout.slots=Loadout.empty();
        read(j,"loadout",e->{
            int[] held=Loadout.empty();
            JsonArray saved=e.getAsJsonArray();
            for(int i=0;i<held.length&&i<saved.size();i++)
                held[i]=Math.max(Loadout.EMPTY,Math.min(SkateboardSkins.COUNT-1,saved.get(i).getAsInt()));
            Loadout.slots=held;
        });
        // Profiles written before the wheel have no loadout: the worn deck takes slot 1.
        if(!j.has("loadout"))Loadout.wear(Loadout.slots,skateSkin);
        read(j,"team_bar",e->teamBar=e.getAsBoolean());
        read(j,"team_bar_players",e->{
            int n=e.getAsInt();
            teamBarPlayers=n==5||n==20||n==30?n:10;
        });
        read(j,"team_bar_size",e->teamBarSize=Math.max(50,Math.min(150,e.getAsInt())));
        read(j,"team_bar_dead_opacity",e->teamBarDeadOpacity=Math.max(25,Math.min(100,e.getAsInt())));
        read(j,"team_bar_background_opacity",e->teamBarBackgroundOpacity=Math.max(0,Math.min(100,e.getAsInt())));
        teamBarOutlineOpacity=teamBarBackgroundOpacity; // Older profiles used one opacity for both.
        read(j,"team_bar_outline_opacity",e->teamBarOutlineOpacity=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"team_bar_hide_boss",e->teamBarHideBoss=e.getAsBoolean());
        read(j,"team_bar_hide_vanilla_boss_health",e->teamBarHideVanillaBossHealth=e.getAsBoolean());
        read(j,"team_bar_hide_on_tab",e->teamBarHideOnTab=e.getAsBoolean());
    read(j,"team_bar_hide_scoreboard",e->teamBarHideScoreboard=e.getAsBoolean());
        read(j,"team_bar_rounded_heads",e->teamBarRoundedHeads=e.getAsBoolean());
        // The old count flag becomes the new single display switch, so a profile that counted
        // players keeps counting instead of silently reverting to heads.
        read(j,"team_bar_count",e->teamBarNumbers=teamBarNumbers||e.getAsBoolean());
        read(j,"team_bar_hide_heads",e->teamBarNumbers=teamBarNumbers||e.getAsBoolean());
        read(j,"team_bar_numbers",e->teamBarNumbers=e.getAsBoolean());
        read(j,"tab_player_menu",e->tabPlayerMenu=e.getAsBoolean());
        read(j,"update_notice",e->updateNotice=e.getAsBoolean());
        read(j,"team_bar_observer",e->teamBarObserver=e.getAsBoolean());
        read(j,"team_bar_objectives",e->teamBarObjectives=e.getAsBoolean());
        read(j,"team_bar_control_points",e->teamBarControlPoints=e.getAsBoolean());
        read(j,"team_bar_header",e->teamBarHeader=Math.max(0,Math.min(2,e.getAsInt())));
        read(j,"kill_feed",e->killFeed=e.getAsBoolean());
        read(j,"kill_feed_heads",e->killFeedHeads=KillFeedRules.HeadMode.parse(e.getAsString()));
        read(j,"kill_feed_filter",e->killFeedFilter=KillFeedRules.FilterMode.parse(e.getAsString()));
        read(j,"kill_confirm",e->killConfirm=e.getAsBoolean());
        read(j,"kill_confirm_sounds",e->killConfirmSounds=e.getAsBoolean());
        read(j,"total_exp_kills",e->totalExpKills=e.getAsBoolean());
        read(j,"kill_confirm_player_head",e->killConfirmPlayerHead=e.getAsBoolean());
        read(j,"hide_kill_confirm_chat",e->hideKillConfirmChat=e.getAsBoolean());
        read(j,"kill_confirm_size",e->killConfirmSize=Math.max(50,Math.min(150,e.getAsInt())));
        read(j,"kill_confirm_opacity",e->killConfirmOpacity=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"hide_kill_chat",e->hideKillChat=e.getAsBoolean());
        read(j,"kill_feed_size",e->killFeedSize=Math.max(50,Math.min(150,e.getAsInt())));
        read(j,"kill_border_opacity",e->killBorderOpacity=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"kill_background_opacity",e->killBackgroundOpacity=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"kill_feed_slide",e->killFeedSlide=e.getAsBoolean());
        read(j,"tab_hud_size",e->tabHudSize=Math.max(50,Math.min(150,e.getAsInt())));
        read(j,"kill_border_color",e->killBorderColor=e.getAsInt()&0xFFFFFF);
        read(j,"death_border_color",e->deathBorderColor=e.getAsInt()&0xFFFFFF);
        read(j,"assist_border_color",e->assistBorderColor=e.getAsInt()&0xFFFFFF);
        read(j,"kill_feed_rows",e->killFeedRows=Math.max(1,Math.min(5,e.getAsInt())));
        read(j,"kill_feed_seconds",e->killFeedSeconds=Math.max(1,Math.min(30,e.getAsInt())));
        if(j.has("hud_positions"))for(Map.Entry<String,JsonElement> e:j.getAsJsonObject("hud_positions").entrySet()){
            if(!HudLayout.valid(e.getKey()))continue;
            try{JsonObject p=e.getValue().getAsJsonObject();hudPositions.put(e.getKey(),new HudLayout.Position(p.get("x").getAsDouble(),p.get("y").getAsDouble()));}catch(RuntimeException invalid){System.err.println("OTL: ignored invalid HUD position");}
        }
        read(j,"unread_counts",e->counts=e.getAsBoolean());
        read(j,"other_faces",e->otherFaces=e.getAsBoolean());
        read(j,"show_tab_chat",e->showTabChat=e.getAsBoolean());
        read(j,"tab_chat_typing_only",e->tabChatTypingOnly=e.getAsBoolean());
        read(j,"map_preview",e->mapPreview=e.getAsBoolean());
        read(j,"preview_on_command",e->previewOnCommand=e.getAsBoolean());
        read(j,"large_map_preview",e->largeMapPreview=e.getAsBoolean());
        read(j,"auto_vote_favorites",e->autoVoteFavorites=e.getAsBoolean());
        read(j,"auto_vote_random",e->autoVoteRandom=e.getAsBoolean());
        read(j,"autovote",e->autovote=e.getAsBoolean());
        read(j,"auto_unvote",e->autoUnvote=e.getAsBoolean());
        read(j,"auto_unvote_delay",e->autoUnvoteDelay=Math.max(500,Math.min(15000,e.getAsInt())));
        read(j,"auto_vote_afk_messages",e->autoVoteAfkMessages=e.getAsBoolean());
        read(j,"gallery_source",e->gallerySource=Math.max(0,Math.min(2,e.getAsInt())));
        read(j,"gallery_mode",e->galleryMode=e.getAsString().toLowerCase(java.util.Locale.ROOT).trim());
        read(j,"gallery_variant",e->galleryVariant=e.getAsString().toLowerCase(java.util.Locale.ROOT).trim());
        read(j,"gallery_teams",e->galleryTeams=e.getAsInt());
        read(j,"gallery_favorites_only",e->galleryFavoritesOnly=e.getAsBoolean());
        read(j,"gallery_bundled_only",e->galleryBundledOnly=e.getAsBoolean());
        read(j,"left_hand",e->leftHand=e.getAsBoolean());
        read(j,"bow_optimizer",e->bowOptimizer=e.getAsBoolean());
        read(j,"bow_charge_bar",e->bowChargeBar=e.getAsBoolean());
        read(j,"bow_optimization",e->bowOptimization=e.getAsBoolean());
        read(j,"bow_arrow_trail",e->bowArrowTrail=e.getAsBoolean());
        read(j,"bow_own_trail_color",e->bowOwnTrailColor=Math.max(-1,Math.min(0xFFFFFF,e.getAsInt())));
        read(j,"bow_other_trail_color",e->bowOtherTrailColor=Math.max(-1,Math.min(0xFFFFFF,e.getAsInt())));
        read(j,"bow_hide_arrow_particles",e->bowHideArrowParticles=e.getAsBoolean());
        read(j,"bow_accuracy",e->bowAccuracy=e.getAsBoolean());
        read(j,"bow_accuracy_prefix",e->bowAccuracyPrefix=e.getAsBoolean());
        read(j,"bow_accuracy_on_hit",e->bowAccuracyMode=e.getAsBoolean()?BowAccuracy.Mode.ON_HIT:BowAccuracy.Mode.ALWAYS);
        read(j,"bow_accuracy_mode",e->bowAccuracyMode=BowAccuracy.Mode.valueOf(e.getAsString()));
        read(j,"bow_accuracy_animate",e->bowAccuracyAnimate=e.getAsBoolean());
        read(j,"bow_accuracy_opacity",e->bowAccuracyOpacity=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"bow_accuracy_decimals",e->bowAccuracyDecimals=Math.max(0,Math.min(2,e.getAsInt())));
        read(j,"bow_accuracy_size",e->bowAccuracySize=Math.max(50,Math.min(150,e.getAsInt())));
        read(j,"bow_accuracy_fade_in",e->bowAccuracyFadeIn=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"bow_accuracy_fade_out",e->bowAccuracyFadeOut=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"minimap",e->minimap=e.getAsBoolean());
        read(j,"minimap_static",e->minimapStatic=e.getAsBoolean());
        read(j,"minimap_cutaway",e->minimapCutaway=e.getAsBoolean());
        read(j,"minimap_border",e->minimapBorder=e.getAsBoolean());
        read(j,"minimap_hide_unavailable",e->minimapHideUnavailable=e.getAsBoolean());
        read(j,"minimap_rotate",e->minimapRotate=e.getAsBoolean());
        read(j,"minimap_cardinals",e->minimapCardinals=e.getAsBoolean());
        read(j,"minimap_coordinates",e->minimapCoordinates=e.getAsBoolean());
        read(j,"minimap_size",e->minimapSize=Math.max(50,Math.min(150,e.getAsInt())));
        read(j,"minimap_opacity",e->minimapOpacity=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"minimap_large_opacity",e->minimapLargeOpacity=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"minimap_large_background",e->minimapLargeBackground=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"minimap_zoom",e->minimapZoom=Math.max(1,Math.min(5,e.getAsInt())));
        read(j,"minimap_alt_zoom",e->minimapAltZoom=Math.max(1,Math.min(5,e.getAsInt())));
        read(j,"minimap_head_size",e->minimapHeadSize=Math.max(50,Math.min(150,e.getAsInt())));
        read(j,"region_overlay",e->regionOverlay=e.getAsBoolean());
        read(j,"region_buildable",e->regionBuildable=e.getAsBoolean());
        read(j,"region_hud",e->regionHud=e.getAsBoolean());
        read(j,"region_hud_prefix",e->regionHudPrefix=e.getAsBoolean());
        read(j,"region_hud_background",e->regionHudBackground=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"custom_votebook",e->customVotebook=e.getAsBoolean());
        read(j,"touchdown",e->touchdown=e.getAsBoolean());
        read(j,"touchdown_football_3d",e->touchdownFootball3d=e.getAsBoolean());
        read(j,"touchdown_hide_ball_particles",e->touchdownHideBallParticles=e.getAsBoolean());
        read(j,"touchdown_trail",e->touchdownTrail=e.getAsBoolean());
        read(j,"touchdown_beam",e->touchdownBeam=e.getAsBoolean());
        read(j,"ctf",e->ctf=e.getAsBoolean());
        read(j,"ctf_carrier_marker",e->ctfCarrierMarker=e.getAsBoolean());
        read(j,"ctf_loose_flag_marker",e->ctfLooseFlagMarker=e.getAsBoolean());
        read(j,"ctf_beam",e->ctfBeam=e.getAsBoolean());
        // Profiles saved before Event Subtitles existed used the ctw_* keys; keep those choices.
        read(j,"subtitles",e->subtitles=e.getAsBoolean());
        if(!j.has("subtitles"))read(j,"ctw",e->subtitles=e.getAsBoolean());
        read(j,"subtitle_pickup",e->subtitlePickup=e.getAsBoolean());
        if(!j.has("subtitle_pickup"))read(j,"ctw_pickup_subtitle",e->subtitlePickup=e.getAsBoolean());
        read(j,"subtitle_capture",e->subtitleCapture=e.getAsBoolean());
        if(!j.has("subtitle_capture"))read(j,"ctw_capture_subtitle",e->subtitleCapture=e.getAsBoolean());
        read(j,"subtitle_hide_chat",e->subtitleHideChat=e.getAsBoolean());
        if(!j.has("subtitle_hide_chat"))read(j,"ctw_hide_chat",e->subtitleHideChat=e.getAsBoolean());
        read(j,"boat_hud",e->boatHud=e.getAsBoolean());
        read(j,"boat_hud_opacity",e->boatHudOpacity=Math.max(0,Math.min(100,e.getAsInt())));
        read(j,"boat_hud_size",e->boatHudSize=Math.max(10,Math.min(400,e.getAsInt())));
        read(j,"boat_hud_holding_only",e->boatHudHoldingOnly=e.getAsBoolean());
        read(j,"boat_hud_riding_only",e->boatHudRidingOnly=e.getAsBoolean());
        read(j,"boat_hud_arrow",e->boatHudArrow=e.getAsBoolean());
        read(j,"dtm",e->dtm=e.getAsBoolean());
        read(j,"dtm_arrow",e->dtmArrow=e.getAsBoolean());
        read(j,"dtm_outline",e->dtmOutline=e.getAsBoolean());
        read(j,"dtm_outline_color",e->dtmOutlineColor=Math.max(0,Math.min(0xFFFFFF,e.getAsInt())));
        read(j,"dtm_outline_pad",e->dtmOutlinePad=Math.max(-50,Math.min(200,e.getAsInt())));
        read(j,"touchdown_card",e->touchdownCard=e.getAsBoolean());
        if(j.has("touchdown_card_animation"))read(j,"touchdown_card_animation",e->touchdownCardAnimation=Math.max(0,Math.min(4,e.getAsInt())));
        else read(j,"touchdown_card_entrance",e->touchdownCardAnimation=Math.max(0,Math.min(4,e.getAsInt())));
        read(j,"auto_gg",e->autoGg=e.getAsBoolean());
        read(j,"auto_gg_delay",e->autoGgDelay=Math.max(0,Math.min(5000,e.getAsInt())));
        read(j,"auto_gg_random",e->autoGgRandom=e.getAsBoolean());
        read(j,"bow_hit_sound",e->bowHitSound=e.getAsBoolean());
        read(j,"bow_kill_sound",e->bowKillSound=e.getAsBoolean());
        read(j,"bow_hit_marker",e->bowHitMarker=e.getAsBoolean());
        read(j,"bow_hit_marker_size",e->bowHitMarkerSize=Math.max(50,Math.min(200,e.getAsInt())));
        read(j,"main_hand_left",e->mainHandLeft=e.getAsBoolean());
        read(j,"hand_type",e->handType=LeftHand.Type.parse(e.getAsString()));
        read(j,"tab_chat_position",e->tabChatPosition=Math.max(0,Math.min(3,e.getAsInt())));
        read(j,"remember_drafts",e->rememberDrafts=e.getAsBoolean());
        read(j,"unlimited_history",e->unlimitedHistory=e.getAsBoolean());
        read(j,"shift_tab",e->cycleTabs=e.getAsBoolean());
        read(j,"team_bubbles",e->bubbles=e.getAsBoolean());
        read(j,"bubble_team_and_chat",e->bubbleTeamAndChat=e.getAsBoolean());
        read(j,"bubble_characters",e->bubbleCharacters=Math.max(20,Math.min(200,e.getAsInt())));
        read(j,"bubble_seconds",e->bubbleSeconds=Math.max(1,Math.min(15,e.getAsInt())));
        read(j,"chat_background_opacity",e->{chatBackgroundOpacity=Math.max(0,Math.min(100,e.getAsInt()));chatBackgroundSet=true;});
        read(j,"chat_scrollbar",e->chatScrollbar=e.getAsBoolean());
        if(j.has("map_favorites"))for(JsonElement e:j.getAsJsonArray("map_favorites")){
            String key=favoriteKey(e.getAsString());if(key!=null&&mapFavorites.size()<2000)mapFavorites.add(key);
        }
        read(j,"ignored_players",value->{
            List<String> loaded=new ArrayList<>();
            for(JsonElement e:value.getAsJsonArray()){
                if(!e.isJsonPrimitive())continue;
                String name=e.getAsString();
                if(!PlayerStats.validName(name)||loaded.size()>=MAX_IGNORED)continue;
                boolean duplicate=false;
                for(String old:loaded)if(old.equalsIgnoreCase(name)){duplicate=true;break;}
                if(!duplicate)loaded.add(name);
            }
            ignoredPlayers.clear();ignoredPlayers.addAll(loaded);normalizeIgnored();
        });
        read(j,"ignored_ids",value->{
            Map<String,String> loaded=new LinkedHashMap<>();
            for(Map.Entry<String,JsonElement> entry:value.getAsJsonObject().entrySet()){
                if(!entry.getValue().isJsonPrimitive())continue;
                String uuid;
                try{uuid=java.util.UUID.fromString(entry.getKey()).toString();}catch(RuntimeException bad){continue;}
                String name=entry.getValue().getAsString();
                if(!PlayerStats.validName(name)||loaded.size()>=MAX_IGNORED)continue;
                boolean duplicate=false;
                for(String old:loaded.values())if(old.equalsIgnoreCase(name)){duplicate=true;break;}
                if(!duplicate)loaded.put(uuid,name);
            }
            ignoredIds.clear();ignoredIds.putAll(loaded);normalizeIgnored();
        });
        if(j.has("selected_channels"))for(Map.Entry<String,JsonElement> e:j.getAsJsonObject("selected_channels").entrySet()){
            String v=e.getValue().getAsString();if(ChatRules.channel(v)!=null)selected.put(e.getKey(),v);
        }
        if(j.has("dev_hosts"))for(JsonElement e:j.getAsJsonArray("dev_hosts")){
            String v=e.getAsString().trim().toLowerCase(java.util.Locale.ROOT);if(!v.isEmpty())devHosts.add(v);
        }
        if(j.has("pgm_settings"))for(Map.Entry<String,JsonElement> e:j.getAsJsonObject("pgm_settings").entrySet()){
            pgmSettings.put(e.getKey(),Math.max(0,e.getValue().getAsInt()));
        }
    }
    private static void read(JsonObject j,String key,Consumer<JsonElement> apply){
        try{
            JsonElement value=j.get(key);
            if(value!=null)apply.accept(value);
        }catch(RuntimeException bad){System.err.println("Overcast Utilities: ignored invalid setting "+key+": "+bad.getMessage());}
    }
    static void save(){
        load();if(corrupt)return;
        try{
            write(path(),snapshot());
            write(Profiles.file(profile),profileSnapshot());
        }catch(Exception e){System.err.println("Overcast Utilities: could not save settings: "+e.getMessage());}
    }
    static JsonObject snapshot(){
            JsonObject j=new JsonObject();j.addProperty("schema_version",1);j.addProperty("profile",profile);j.addProperty("otl_enabled",otlEnabled);j.addProperty("reliable_chat",chat);j.addProperty("unread_counts",counts);j.addProperty("other_faces",otherFaces);j.addProperty("show_tab_chat",showTabChat);j.addProperty("tab_chat_typing_only",tabChatTypingOnly);j.addProperty("map_preview",mapPreview);j.addProperty("tab_chat_position",tabChatPosition);
            j.addProperty("face_rig",faceRig);
            j.addProperty("player_animation",playerAnimation);
    j.addProperty("board_share",boardShare);
  j.addProperty("skate_sparks",skateSparks);
  j.addProperty("skate_score",skateScore);
  j.addProperty("skate_combo_scale",skateComboScale);
  j.addProperty("skate_skin",skateSkin);
  JsonArray loadout=new JsonArray();
  for(int deck:Loadout.slots)loadout.add(new JsonPrimitive(deck));
  j.add("loadout",loadout);
            j.addProperty("team_bar",teamBar);
            j.addProperty("team_bar_players",teamBarPlayers);j.addProperty("team_bar_size",teamBarSize);
        j.addProperty("team_bar_dead_opacity",teamBarDeadOpacity);
        j.addProperty("team_bar_background_opacity",teamBarBackgroundOpacity);
        j.addProperty("team_bar_outline_opacity",teamBarOutlineOpacity);
            j.addProperty("team_bar_hide_boss",teamBarHideBoss);
            j.addProperty("team_bar_hide_vanilla_boss_health",teamBarHideVanillaBossHealth);
            j.addProperty("team_bar_hide_on_tab",teamBarHideOnTab);
    j.addProperty("team_bar_hide_scoreboard",teamBarHideScoreboard);
            j.addProperty("team_bar_hide_heads",teamBarNumbers);j.addProperty("tab_player_menu",tabPlayerMenu);j.addProperty("update_notice",updateNotice);
            j.addProperty("team_bar_rounded_heads",teamBarRoundedHeads);j.addProperty("team_bar_count",teamBarNumbers);
            j.addProperty("team_bar_numbers",teamBarNumbers);
            j.addProperty("team_bar_observer",teamBarObserver);
        j.addProperty("team_bar_objectives",teamBarObjectives);
        j.addProperty("team_bar_control_points",teamBarControlPoints);
        j.addProperty("team_bar_header",teamBarHeader);
            j.addProperty("kill_feed",killFeed);j.addProperty("hide_kill_chat",hideKillChat);
            j.addProperty("kill_feed_heads",killFeedHeads.name());
            j.addProperty("kill_feed_filter",killFeedFilter.name());
            j.addProperty("kill_confirm",killConfirm);j.addProperty("kill_confirm_size",killConfirmSize);
            j.addProperty("kill_confirm_sounds",killConfirmSounds);
            j.addProperty("total_exp_kills",totalExpKills);
            j.addProperty("kill_confirm_player_head",killConfirmPlayerHead);
            j.addProperty("kill_confirm_opacity",killConfirmOpacity);
            j.addProperty("hide_kill_confirm_chat",hideKillConfirmChat);
            j.addProperty("kill_feed_size",killFeedSize);j.addProperty("kill_border_opacity",killBorderOpacity);
            j.addProperty("kill_background_opacity",killBackgroundOpacity);j.addProperty("kill_feed_slide",killFeedSlide);j.addProperty("tab_hud_size",tabHudSize);
            j.addProperty("kill_border_color",killBorderColor);j.addProperty("death_border_color",deathBorderColor);
            j.addProperty("assist_border_color",assistBorderColor);
            j.addProperty("kill_feed_rows",killFeedRows);j.addProperty("kill_feed_seconds",killFeedSeconds);
            JsonObject hud=new JsonObject();hudPositions.forEach((key,p)->{JsonObject value=new JsonObject();value.addProperty("x",p.x);value.addProperty("y",p.y);hud.add(key,value);});j.add("hud_positions",hud);
            j.addProperty("preview_on_command",previewOnCommand);
            j.addProperty("large_map_preview",largeMapPreview);
            j.addProperty("auto_vote_favorites",autoVoteFavorites);
            j.addProperty("auto_vote_random",autoVoteRandom);
            j.addProperty("autovote",autovote);
            j.addProperty("auto_unvote",autoUnvote);
            j.addProperty("auto_unvote_delay",autoUnvoteDelay);
            j.addProperty("auto_vote_afk_messages",autoVoteAfkMessages);
            j.addProperty("gallery_source",gallerySource);
            j.addProperty("gallery_mode",galleryMode);
            j.addProperty("gallery_variant",galleryVariant);
            j.addProperty("gallery_teams",galleryTeams);
            j.addProperty("gallery_favorites_only",galleryFavoritesOnly);
            j.addProperty("gallery_bundled_only",galleryBundledOnly);
            j.addProperty("left_hand",leftHand);
            j.addProperty("bow_optimizer",bowOptimizer);
            j.addProperty("bow_charge_bar",bowChargeBar);
            j.addProperty("bow_optimization",bowOptimization);
            j.addProperty("bow_arrow_trail",bowArrowTrail);
            j.addProperty("bow_own_trail_color",bowOwnTrailColor);
            j.addProperty("bow_other_trail_color",bowOtherTrailColor);
            j.addProperty("bow_hide_arrow_particles",bowHideArrowParticles);
            j.addProperty("bow_accuracy",bowAccuracy);
            j.addProperty("bow_accuracy_prefix",bowAccuracyPrefix);
            j.addProperty("bow_accuracy_mode",bowAccuracyMode.name());
            j.addProperty("bow_accuracy_animate",bowAccuracyAnimate);
            j.addProperty("bow_accuracy_opacity",bowAccuracyOpacity);
            j.addProperty("bow_accuracy_decimals",bowAccuracyDecimals);
            j.addProperty("bow_accuracy_size",bowAccuracySize);
            j.addProperty("bow_accuracy_fade_in",bowAccuracyFadeIn);
            j.addProperty("bow_accuracy_fade_out",bowAccuracyFadeOut);
            j.addProperty("minimap",minimap);
            j.addProperty("minimap_static",minimapStatic);
            j.addProperty("minimap_cutaway",minimapCutaway);
            j.addProperty("minimap_border",minimapBorder);
            j.addProperty("minimap_hide_unavailable",minimapHideUnavailable);
            j.addProperty("minimap_rotate",minimapRotate);
            j.addProperty("minimap_cardinals",minimapCardinals);
            j.addProperty("minimap_coordinates",minimapCoordinates);
            j.addProperty("minimap_size",minimapSize);
            j.addProperty("minimap_opacity",minimapOpacity);
            j.addProperty("minimap_large_opacity",minimapLargeOpacity);
            j.addProperty("minimap_large_background",minimapLargeBackground);
            j.addProperty("minimap_zoom",minimapZoom);
            j.addProperty("minimap_alt_zoom",minimapAltZoom);
            j.addProperty("minimap_head_size",minimapHeadSize);
            j.addProperty("region_overlay",regionOverlay);
            j.addProperty("region_buildable",regionBuildable);
            j.addProperty("region_hud",regionHud);
            j.addProperty("region_hud_prefix",regionHudPrefix);
            j.addProperty("region_hud_background",regionHudBackground);
            j.addProperty("custom_votebook",customVotebook);
            j.addProperty("touchdown",touchdown);
            j.addProperty("touchdown_football_3d",touchdownFootball3d);
            j.addProperty("touchdown_hide_ball_particles",touchdownHideBallParticles);
            j.addProperty("touchdown_trail",touchdownTrail);
            j.addProperty("touchdown_beam",touchdownBeam);
            j.addProperty("ctf",ctf);
            j.addProperty("ctf_carrier_marker",ctfCarrierMarker);
            j.addProperty("ctf_loose_flag_marker",ctfLooseFlagMarker);
            j.addProperty("ctf_beam",ctfBeam);
            j.addProperty("subtitles",subtitles);
            j.addProperty("subtitle_pickup",subtitlePickup);
            j.addProperty("subtitle_capture",subtitleCapture);
            j.addProperty("subtitle_hide_chat",subtitleHideChat);
            j.addProperty("boat_hud",boatHud);
            j.addProperty("boat_hud_opacity",boatHudOpacity);
            j.addProperty("boat_hud_size",boatHudSize);
            j.addProperty("boat_hud_holding_only",boatHudHoldingOnly);
            j.addProperty("boat_hud_riding_only",boatHudRidingOnly);
            j.addProperty("boat_hud_arrow",boatHudArrow);
            j.addProperty("dtm",dtm);
            j.addProperty("dtm_arrow",dtmArrow);
            j.addProperty("dtm_outline",dtmOutline);
            j.addProperty("dtm_outline_color",dtmOutlineColor);
            j.addProperty("dtm_outline_pad",dtmOutlinePad);
            j.addProperty("touchdown_card",touchdownCard);
            j.addProperty("touchdown_card_animation",touchdownCardAnimation);
            j.addProperty("auto_gg",autoGg);
            j.addProperty("auto_gg_delay",autoGgDelay);
            j.addProperty("auto_gg_random",autoGgRandom);
            j.addProperty("bow_hit_sound",bowHitSound);
            j.addProperty("bow_kill_sound",bowKillSound);
            j.addProperty("bow_hit_marker",bowHitMarker);
            j.addProperty("bow_hit_marker_size",bowHitMarkerSize);
            j.addProperty("main_hand_left",mainHandLeft);j.addProperty("hand_type",handType.name());
            j.addProperty("remember_drafts",rememberDrafts);j.addProperty("unlimited_history",unlimitedHistory);j.addProperty("shift_tab",cycleTabs);j.addProperty("team_bubbles",bubbles);j.addProperty("bubble_team_and_chat",bubbleTeamAndChat);j.addProperty("bubble_characters",bubbleCharacters);j.addProperty("bubble_seconds",bubbleSeconds);
            j.addProperty("chat_background_opacity",chatBackgroundOpacity);
            j.addProperty("chat_scrollbar",chatScrollbar);
            JsonArray favorites=new JsonArray();for(String key:mapFavorites)favorites.add(new JsonPrimitive(key));j.add("map_favorites",favorites);
            JsonArray ignored=new JsonArray();for(String name:ignoredPlayers)ignored.add(new JsonPrimitive(name));j.add("ignored_players",ignored);
            JsonObject ignoredIdsJson=new JsonObject();ignoredIds.forEach(ignoredIdsJson::addProperty);j.add("ignored_ids",ignoredIdsJson);
            JsonArray order=new JsonArray();for(String n:Profiles.profileOrder)order.add(new JsonPrimitive(n));j.add("profile_order",order);
            JsonObject channels=new JsonObject();selected.forEach(channels::addProperty);j.add("selected_channels",channels);
            JsonArray hosts=new JsonArray();for(String h:devHosts)hosts.add(new JsonPrimitive(h));j.add("dev_hosts",hosts);
            JsonObject pgm=new JsonObject();pgmSettings.forEach(pgm::addProperty);j.add("pgm_settings",pgm);
            return j;
    }
    /** Restores only the given keys from the factory snapshot, leaving other modules alone. */
    public static void restore(String... keys){
        JsonObject j=new JsonObject();
        for(String key:keys)if(DEFAULTS.has(key))j.add(key,DEFAULTS.get(key));
        read(j);
    }
    /** HUD positions and settings return to defaults; favorites, channels and dev hosts are shared. */
    static void resetDefaults(){hudPositions.clear();read(DEFAULTS);}
    static JsonObject profileSnapshot(){
        JsonObject j=snapshot();
        j.remove("map_favorites");j.remove("selected_channels");j.remove("dev_hosts");j.remove("otl_enabled");j.remove("ignored_players");j.remove("ignored_ids");
        j.addProperty("profile",profile);
        return j;
    }
    static void write(Path file,JsonObject j)throws Exception{
        byte[] data=new GsonBuilder().setPrettyPrinting().create().toJson(j).getBytes(StandardCharsets.UTF_8);
        if(Files.isRegularFile(file)&&Arrays.equals(Files.readAllBytes(file),data))return;
        AtomicFiles.write(file,data);
    }
    static {
        hudPositions.put(HudLayout.TEAM_BAR,new HudLayout.Position(.5,0.013779527559055118));
        hudPositions.put(HudLayout.KILLS,new HudLayout.Position(1,0));
        hudPositions.put(HudLayout.TABS,new HudLayout.Position(0,1));
        hudPositions.put(HudLayout.MINIMAP,new HudLayout.Position(0,0));
        hudPositions.put(HudLayout.CARD,new HudLayout.Position(1,.5));
        hudPositions.put(HudLayout.CONFIRM,new HudLayout.Position(0.6882430647291942,0.45491803278688525));
        hudPositions.put(HudLayout.REGION,new HudLayout.Position(1,0.5865384615384616));
        hudPositions.put(HudLayout.BOW,new HudLayout.Position(0,0.341747572815534));
        pgmSettings.put("chat",1);
        pgmSettings.put("death",0);
    }
    /** Captured before any load, so a new profile always starts from factory settings. */
    static final JsonObject DEFAULTS=profileSnapshot();
}

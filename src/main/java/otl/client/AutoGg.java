package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.util.Locale;

/**
 * Auto GG: says "gg" once per match when the server announces the end.
 *
 * Only a match this client saw start can produce a gg, and map-start lines are matched before
 * end lines, so the leftovers PGM broadcasts while cycling maps can never trigger one.
 *
 * The chat event fires on the netty thread, so the message itself is sent from the client
 * tick - which also carries the optional delay. Reliable Chat cancels server chat at LOWEST,
 * hence receiveCanceled here.
 */
final class AutoGg {
    static final AutoGg INSTANCE=new AutoGg();
    /** The wither sounds that end a PGM match, as the external AutoGG mod checks them. */
    private static final String[] SOUND_TRIGGERS={"mob.wither.death","mob.wither.spawn"};
    /** PGM keeps announcing the previous result for a moment after the next map loads. */
    private static final long SETTLE=5_000_000_000L;
    /** When the gg is due, in nanos; 0 when nothing is waiting. */
    private long sendAt;
    /** A start line has been seen for this match; nothing else may produce a gg. */
    private boolean armed;
    private boolean sent;
    private long startedAt;
    /** Messages actually sent this session; the smoke test asserts the once-per-match rule. */
    int sentCount;
    /** How long after a map starts a result line is treated as a leftover; the smoke test lowers it. */
    long settle=SETTLE;
    /** The last channel command left the server in a non-global channel a plain "gg" would land in. */
    private boolean nonGlobalChannel;
    /** Sent-chat lines already inspected for channel commands. */
    private int seenSent;
    private Object world;
    private AutoGg(){}

    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public void receive(ClientChatReceivedEvent event){
        if(event.type==2)return; // action bar
        sync();
        // A player's own words ending in "wins!" (a PM, team or global line) is not PGM ending
        // the match; MatchEnd's pattern alone cannot tell them apart.
        if(ChatRules.playerMessage(event.message.getFormattedText()))return;
        for(String line:ChatRules.plain(event.message.getUnformattedText()).split("[\\r\\n]+")){
            String text=line.trim();
            // Start lines come first: one of them can look like a result and must never say gg.
            if(shouldArm(text)){
                sendAt=0;sent=false;armed=true;startedAt=System.nanoTime();
                continue;
            }
            if(!MatchEnd.is(text))continue;
            if(!armed)continue; // joined mid-match, or a result left over from before this match
            if(System.nanoTime()-startedAt<settle)continue; // the map start, not its end
            if(!sent){sent=true;sendAt=System.nanoTime()+delayNanos();}
        }
    }

    /** The wither sound is an end signal only after this client has seen a real match start. */
    @SubscribeEvent(priority=EventPriority.LOWEST) public void sound(PlaySoundEvent event){
        if(event.name==null||!endedBySound(event.name))return;
        sync();
        if(!armed||System.nanoTime()-startedAt<settle)return;
        if(sent)return;
        sent=true;sendAt=System.nanoTime()+delayNanos();
    }

    /** The external AutoGG mod's end-of-match sound match, so OTL uses the same detection. */
    private static boolean endedBySound(String name){
        if(name==null)return false;
        String sound=name.toLowerCase(Locale.ROOT);
        for(String trigger:SOUND_TRIGGERS)if(sound.equals(trigger))return true;
        return false;
    }

    /** A new world means a new match: nothing seen so far may carry over. */
    private void sync(){
        Minecraft mc=MinecraftAccess.get();
        if(world!=mc.theWorld){world=mc.theWorld;sendAt=0;sent=false;armed=false;startedAt=0;}
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        pollSent();
        if(sendAt==0||System.nanoTime()<sendAt)return;
        sendAt=0;
        Minecraft mc=MinecraftAccess.get();
        // Read at the moment of sending, so turning either option off during the wait cancels it.
        if(!allowed(mc))return;
        mc.thePlayer.sendChatMessage(ggText(nonGlobalChannel));
        sentCount++;
    }

    /**
     * 1.8.9 has no outgoing-chat event, so channel commands are watched two ways: the sent-history
     * the client itself keeps, and Reliable Chat's routed text (tab sends never reach the history
     * as commands). Both end up in noteCommand.
     */
    private void pollSent(){
        Minecraft mc=MinecraftAccess.get();
        if(mc.ingameGUI==null)return;
        java.util.List<String> sent=mc.ingameGUI.getChatGUI().getSentMessages();
        if(seenSent>sent.size())seenSent=0;
        while(seenSent<sent.size())noteCommand(sent.get(seenSent++));
    }

    void noteCommand(String command){
        String text=command==null?"":command.trim().toLowerCase(Locale.ROOT);
        if(text.startsWith("/g ")||text.equals("/g")||text.startsWith("/global"))nonGlobalChannel=false;
        else if(switchesAway(text))nonGlobalChannel=true;
    }

    /** "gg" in global; "!gg" when the last channel command left a non-global channel in charge. */
    static String ggText(boolean nonGlobal){
        return nonGlobal?"!gg":"gg";
    }

    /** Commands that leave PGM in a private, team or party channel instead of global. */
    static boolean switchesAway(String text){
        return text!=null&&(text.startsWith("/msg ")||text.startsWith("/message ")||text.startsWith("/tell ")
            ||text.startsWith("/w ")||text.startsWith("/r ")||text.equals("/r")
            ||text.startsWith("/t ")||text.equals("/t")||text.startsWith("/team ")||text.equals("/team")
            ||text.startsWith("/party"));
    }

    /** /map replies say "Playing X by Y" too, but they are not the start of a match. */
    static boolean shouldArm(String text){
        return MatchEnd.started(text)&&!MapPreview.INSTANCE.commandReply(text);
    }

    /** Whether this client may say gg right now: enabled, and not a silenced observer. */
    static boolean allowed(Minecraft mc){
        if(!UtilitySettings.autoGg||mc.thePlayer==null)return false;
        return UtilitySettings.autoGgObserver||!TeamBar.observing(mc);
    }

    /**
     * How long to wait before saying gg. Randomising picks any value up to the slider's delay,
     * which is what stops every client on the server saying gg on the same tick.
     */
    static long delayNanos(){
        long millis=Math.max(0,Math.min(5000,UtilitySettings.autoGgDelay));
        if(millis==0)return 0;
        if(UtilitySettings.autoGgRandom)millis=(long)(Math.random()*(millis+1));
        return millis*1_000_000L;
    }
}

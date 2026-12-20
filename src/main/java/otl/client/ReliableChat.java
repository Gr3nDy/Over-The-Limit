package otl.client;

import java.util.*;
import java.util.regex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraftforge.event.world.WorldEvent;

/** Routes original components into bounded vanilla-compatible chat views. */
public final class ReliableChat {
    static final ReliableChat INSTANCE=new ReliableChat();
    /** One live Session per host; the eldest host is evicted past 24 hosts. */
    private static final Map<String,Session> sessions=new LinkedHashMap<String,Session>(){private static final long serialVersionUID=1L;@Override protected boolean removeEldestEntry(Map.Entry<String,Session> eldest){return size()>24;}};
    private static final ChatWelcomeGate welcomeGate=new ChatWelcomeGate();
    private static Object observedWorld,observedConnection;
    private static String observedHost="";
    private static volatile boolean contextDirty=true;
    private static long contextVersion;
    static boolean active(){UtilitySettings.load();observeContext();return UtilitySettings.chat&&ServerScope.active();}
    static boolean fullChat(){observeContext();return ServerScope.active()&&welcomeGate.enabled();}
    /** Explicit channel evidence (a tab pick): reopen the gate the welcome heading may have missed. */
    static void confirmChannels(){welcomeGate.confirm();}
    static long contextVersion(){observeContext();return contextVersion;}
    /** While the welcome gate is shut every view, route and send behaves as All; the saved tab is kept for later. */
    static String visibleKey(){return fullChat()?session().selected:ChatRules.ALL;}
    /** The All tab is the client's own chat, untouched: everything printed there shows up. */
    static boolean onAll(){return ChatRules.ALL.equals(visibleKey());}
    static GuiNewChat clientChat(){Minecraft mc=MinecraftAccess.get();return mc.ingameGUI==null?null:mc.ingameGUI.getChatGUI();}
    /**
     * Points the client's chat field at the tab on screen for the length of one vanilla call, so
     * GuiChat's own scrolling, paging and link hover act on what the player can actually see.
     * Returns the object to hand back, or null when the client's own chat is already the one on screen.
     */
    static GuiNewChat borrowView(){
        if(!active()||onAll())return null;
        GuiNewChat client=clientChat();
        if(client==null||client==currentView().hud)return null;
        ReflectionHelper.setPrivateValue(GuiIngame.class,MinecraftAccess.get().ingameGUI,currentView().hud,"persistantChatGUI","field_73840_e");
        return client;
    }
    static void returnChat(GuiNewChat client){
        if(client!=null&&MinecraftAccess.get().ingameGUI!=null)ReflectionHelper.setPrivateValue(GuiIngame.class,MinecraftAccess.get().ingameGUI,client,"persistantChatGUI","field_73840_e");
    }
    /** A line the player has to see even while a filtered tab is on screen. */
    static void say(IChatComponent text){
        Minecraft mc=MinecraftAccess.get();
        if(mc.ingameGUI!=null)mc.ingameGUI.getChatGUI().printChatMessage(text);
        if(active()&&!onAll())currentView().append(text,0,true);
    }
    private static void observeContext(){
        Minecraft mc=MinecraftAccess.get();String host=mc.getCurrentServerData()==null?"":ServerScope.host(mc.getCurrentServerData().serverIP);
        Object connection=mc.getNetHandler()==null?null:mc.getNetHandler().getNetworkManager();
        if(!contextDirty&&observedWorld==mc.theWorld&&observedConnection==connection&&observedHost.equals(host))return;
        boolean changed=observedConnection!=connection||!observedHost.equals(host);
        if(changed)welcomeGate.reset();else welcomeGate.worldChanged();
        contextDirty=false;contextVersion++;pending.clear();recentSend=null;recentCommand=null;
        observedWorld=mc.theWorld;observedConnection=connection;observedHost=host;
        // An existing session keeps its channel across a reconnect; Session already restored the
        // saved one when it was created, and resetting here silently undid that choice.
    }
    private static void observeWelcome(IChatComponent message){
        observeContext();if(!ServerScope.active()||!welcomeGate.accept(message.getFormattedText()))return;
        contextVersion++;Session s=session();
        s.selected=ChatRules.ALL;s.view().unread=0;
    }
    static List<String> tabKeys(){List<String> keys=new ArrayList<>();keys.add(ChatRules.ALL);if(fullChat()){keys.add(ChatRules.TEAM);keys.add(ChatRules.PARTY);keys.addAll(session().visible);}return keys;}
    @SubscribeEvent public void connect(FMLNetworkEvent.ClientConnectedToServerEvent e){contextDirty=true;}
    @SubscribeEvent public void disconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e){contextDirty=true;}
    @SubscribeEvent public void worldLoad(WorldEvent.Load e){if(e.world.isRemote)contextDirty=true;}
    @SubscribeEvent public void worldUnload(WorldEvent.Unload e){if(e.world.isRemote)contextDirty=true;}
    static final class View {
        final String key,name;final GuiNewChat hud=new QuietChat();
        int unread;long used,activity;boolean closed;String draft="";
        View(String key,String name){this.key=key;this.name=name;}
        void append(IChatComponent text,int id,boolean own){
            // The selected channel is already the user's active channel even when the
            // chat screen is closed, so messages in it must not create an unread badge.
            boolean reading=active()&&session().selected.equals(key);
            if(!own&&!reading)unread=Math.min(100,unread+1);
            hud.printChatMessageWithOptionalDeletion(text,id);activity=++clock;
        }
        int scroll(){return ReflectionHelper.getPrivateValue(GuiNewChat.class,hud,"scrollPos","field_146250_j");}
        void bottom(){hud.resetScroll();unread=0;}
        int totalLines(){return ((QuietChat)hud).drawn.size();}
        void scrollTo(int offset){((QuietChat)hud).position(offset);}
    }
    static final class TimedLine extends ChatLine {
        final long receivedAt;
        TimedLine(int ticks,IChatComponent text,int id,long receivedAt){super(ticks,text,id);this.receivedAt=receivedAt;}
    }
    /** Isolated vanilla-rendered buffers: other channels cannot reset this view's scroll or ages. */
    private static final class QuietChat extends GuiNewChat {
        final List<ChatLine> history=ReflectionHelper.getPrivateValue(GuiNewChat.class,this,"chatLines","field_146252_h");
        final List<ChatLine> drawn=ReflectionHelper.getPrivateValue(GuiNewChat.class,this,"drawnChatLines","field_146253_i");
        QuietChat(){super(MinecraftAccess.get());}
        private int position(){return ReflectionHelper.getPrivateValue(GuiNewChat.class,this,"scrollPos","field_146250_j");}
        private void position(int n){
            n=Math.max(0,Math.min(n,Math.max(0,drawn.size()-getLineCount())));
            ReflectionHelper.setPrivateValue(GuiNewChat.class,this,n,"scrollPos","field_146250_j");
            ReflectionHelper.setPrivateValue(GuiNewChat.class,this,n>0,"isScrolled","field_146251_k");
        }
        private List<IChatComponent> split(IChatComponent text){return GuiUtilRenderComponents.splitText(text,Math.max(1,(int)(getChatWidth()/getChatScale())),MinecraftAccess.get().fontRendererObj,false,false);}
        private void trim(){if(!UtilitySettings.unlimitedHistory){while(history.size()>100)history.remove(history.size()-1);while(drawn.size()>100)drawn.remove(drawn.size()-1);}}
        @Override public boolean getChatOpen(){return active()&&MinecraftAccess.get().currentScreen instanceof ReliableChatScreen&&currentView().hud==this;}
        /** Do not inherit another client's global "new chat" animation/fade state. */
        @Override public void drawChat(int ticks){drawAt(System.nanoTime());}
        void drawAt(long now){
            Minecraft mc=MinecraftAccess.get();
            if(mc.gameSettings.chatVisibility==EntityPlayer.EnumChatVisibility.HIDDEN||drawn.isEmpty())return;
            final boolean open=getChatOpen();final int offset=position(),limit=getLineCount();
            final float scale=getChatScale(),opacity=mc.gameSettings.chatOpacity*.9F+.1F;
            int shown=0;
            GlStateManager.pushMatrix();
            try{
                GlStateManager.translate(2,20,0);GlStateManager.scale(scale,scale,1);
                for(int i=0;i+offset<drawn.size()&&i<limit;i++){
                    ChatLine line=drawn.get(i+offset);
                    double age=line instanceof TimedLine?Math.max(0,(now-((TimedLine)line).receivedAt)/50000000.0):200;
                    if(!open&&age>=200)continue;
                    double fade=MathHelper.clamp_double((1-age/200.0)*10,0,1);fade*=fade;
                    int alpha=(int)((open?255:(int)(255*fade))*opacity);shown++;
                    if(alpha<=3)continue;
                    int y=-i*9;
                    // The same translucent backdrop vanilla puts behind a line, so a filtered tab
                    // reads like the All tab instead of floating text.
                    Gui.drawRect(0,y-9,getChatWidth()+4,y,(alpha/2*UtilitySettings.chatBackgroundOpacity/100)<<24);
                    GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);
                    mc.fontRendererObj.drawStringWithShadow(line.getChatComponent().getFormattedText(),0,y-8,0xFFFFFF|(alpha<<24));
                    GlStateManager.disableAlpha();GlStateManager.disableBlend();
                }
            }finally{GlStateManager.popMatrix();GlStateManager.color(1,1,1,1);}
        }
        @Override public void refreshChat(){
            int old=position();trim();drawn.clear();
            for(int i=history.size()-1;i>=0;i--){ChatLine line=history.get(i);long time=line instanceof TimedLine?((TimedLine)line).receivedAt:System.nanoTime();for(IChatComponent part:split(line.getChatComponent()))drawn.add(0,new TimedLine(line.getUpdatedCounter(),part,line.getChatLineID(),time));}
            trim();position(old);
        }
        @Override public void printChatMessageWithOptionalDeletion(IChatComponent text,int id){
            int old=position();if(id!=0)deleteChatLine(id);
            int ticks=MinecraftAccess.get().ingameGUI.getUpdateCounter();List<IChatComponent> parts=split(text);
            long now=System.nanoTime();history.add(0,new TimedLine(ticks,text,id,now));for(IChatComponent part:parts)drawn.add(0,new TimedLine(ticks,part,id,now));
            trim();position(old>0?old+parts.size():0);
        }
    }
    static long clock;
    static final class Session {
        final LinkedHashMap<String,View> views=new LinkedHashMap<>();final List<String> visible=new ArrayList<>();
        final String host;
        String selected,restoreSelection;
        Session(String host){
            this.host=host;
            views.put(ChatRules.ALL,new View(ChatRules.ALL,"All"));views.put(ChatRules.TEAM,new View(ChatRules.TEAM,"Team"));views.put(ChatRules.PARTY,new View(ChatRules.PARTY,"Party"));
            restoreSelection=UtilitySettings.selected.getOrDefault(host,ChatRules.ALL);
            selected=views.containsKey(restoreSelection)?restoreSelection:ChatRules.ALL;
        }
        View view(){return views.get(selected);}
        View pm(String key,String name){
            View v=views.get(key);if(v==null){v=new View(key,name);views.put(key,v);}v.closed=false;
            if(!visible.contains(key)&&visible.size()<24)visible.add(key);return v;
        }
        void select(String key){
            View v=views.get(key);if(v==null)return;
            // Picking a real channel is proof enough that channels are live; without this a
            // welcome heading the gate failed to recognise stranded the player on All all match.
            if(!ChatRules.ALL.equals(key))welcomeGate.confirm();
            v.closed=false;
            if(key.startsWith("pm:")&&!visible.contains(key)){
                if(visible.size()==24){String replace=null;long oldest=Long.MAX_VALUE;for(String k:visible)if(!k.equals(selected)&&views.get(k).used<oldest){oldest=views.get(k).used;replace=k;}if(replace!=null)visible.remove(replace);}
                visible.add(key);
            }
            selected=key;v.used=++clock;v.unread=0;
            restoreSelection=key;
            UtilitySettings.selected.put(ServerScope.current(),ChatRules.channel(key)==null?ChatRules.ALL:key);UtilitySettings.save();
        }
        void close(String key){View v=views.get(key);if(v==null||!key.startsWith("pm:"))return;v.closed=true;visible.remove(key);if(selected.equals(key))select(ChatRules.ALL);trimPrivate();}
        void trimPrivate(){
            List<View> idle=new ArrayList<>();
            for(View v:views.values())if(v.key.startsWith("pm:")&&!visible.contains(v.key)&&!v.key.equals(selected)&&v.draft.isEmpty())idle.add(v);
            idle.sort(Comparator.comparingLong(v->v.activity));
            for(int i=0;i<idle.size()-32;i++)clear(idle.get(i).key);
        }
        void clear(String key){
            View v=views.get(key);if(v==null)return;
            if(key.startsWith("pm:")){v.unread=0;v.draft="";visible.remove(key);views.remove(key);pending.remove(host+"|"+key);if(selected.equals(key))select(ChatRules.ALL);}
            else{v.hud.clearChatMessages();v.bottom();}
        }
        void clearPrivateExceptLatest(){
            View newest=null;for(View v:views.values())if(v.key.startsWith("pm:")&&!v.closed&&(newest==null||v.activity>newest.activity))newest=v;
            for(String key:new ArrayList<>(views.keySet()))if(key.startsWith("pm:")&&(newest==null||!key.equals(newest.key)))clear(key);
        }
    }
    static Session session(){UtilitySettings.load();observeContext();return sessions.computeIfAbsent(ServerScope.current(),Session::new);}
    static View currentView(){return session().views.get(visibleKey());}
    static void openChannel(String key){
        Minecraft mc=MinecraftAccess.get();
        // With the channel tabs off there is no tab to land on and everything is sent to All;
        // the key still opens chat (the GuiOpen hook swaps in our screen when chat is active).
        if(!active()||!fullChat()||!UtilitySettings.showTabChat){
            if(mc.currentScreen==null)mc.displayGuiScreen(new GuiChat(""));
            return;
        }
        Session s=session();
        s.select(key);
        if(mc.currentScreen==null)mc.displayGuiScreen(new ReliableChatScreen(""));
    }
    /** Opens (or creates) this player's private-message tab, so the next line is sent to them. */
    static void openPrivate(String player){
        if(player==null||!player.matches("[A-Za-z0-9_]{1,16}"))return;
        String key="pm:"+player.toLowerCase(Locale.ROOT);
        if(!active()||!fullChat()||!UtilitySettings.showTabChat){MinecraftAccess.get().displayGuiScreen(new GuiChat("/msg "+player+" "));return;}
        session().pm(key,player);
        openChannel(key);
    }
    public static void applyPreferences(){
        for(Session s:sessions.values())for(View v:s.views.values()){if(!UtilitySettings.rememberDrafts)v.draft="";v.hud.refreshChat();}
        // Tabs off means no way to reach a filtered tab, so nobody is left stranded on one.
        if(!UtilitySettings.showTabChat)for(Session s:sessions.values())s.selected=ChatRules.ALL;
        if(!UtilitySettings.bubbles)TeamBubbles.clearBubbles();
    }
    static void receive(IChatComponent text,int id){
        Session s=session();String formatted=text.getFormattedText();
        ChatRules.Route r=ChatRules.classify(formatted);
        // A team/party line proves channels are live even when the welcome heading was missed;
        // without this the gate stayed shut all match and every such line never reached its tab.
        if(ChatRules.TEAM.equals(r.key)||ChatRules.PARTY.equals(r.key))welcomeGate.confirm();
        if(fullChat()&&ChatRules.commandNotice(formatted)&&recentCommand!=null&&recentCommand.host.equals(ServerScope.current())&&System.nanoTime()-recentCommand.time<8000000000L&&s.views.containsKey(recentCommand.key)){
            // On the All tab the warning is already in the client's own chat; anywhere else it has
            // to be copied into the channel that spoke, or the player never sees it.
            if(!ChatRules.ALL.equals(recentCommand.key))s.views.get(recentCommand.key).append(text,id,true);
            return;
        }
        // The All tab is the client's own chat, which receives every line anyway.
        String self=MinecraftAccess.get().thePlayer==null?"":MinecraftAccess.get().thePlayer.getName();boolean own=!self.isEmpty()&&ChatRules.authoredBy(formatted,self);
        if(!fullChat())return;
        if(r.key.startsWith("pm:")){
            View v=s.pm(r.key,r.name);
            if(r.outgoing){
                Deque<Pending> sent=pending.get(ServerScope.current()+"|"+r.key);
                if(sent!=null){Iterator<Pending> it=sent.iterator();while(it.hasNext()){Pending p=it.next();if(System.nanoTime()-p.time>30000000000L){it.remove();continue;}if(p.body.equals(ChatRules.privateBody(text.getFormattedText()))){it.remove();break;}}
                    if(sent.isEmpty()){pending.remove(ServerScope.current()+"|"+r.key);if(recentSend!=null&&recentSend.key.equals(r.key))recentSend=null;}}
            }
            v.append(ChatRules.privateLine(text,r.name,self),id,r.outgoing);
        }else if(!r.key.equals(ChatRules.ALL)){
            s.views.get(r.key).append(text,id,own);
            if(own&&recentSend!=null&&r.key.equals(recentSend.key))recentSend=null;
        }
        else if(own&&recentSend!=null&&recentSend.host.equals(ServerScope.current())&&System.nanoTime()-recentSend.time<8000000000L
                &&(ChatRules.TEAM.equals(recentSend.key)||ChatRules.PARTY.equals(recentSend.key))){
            // Our own team/party echo can arrive without the channel prefix, so it classifies as
            // All and the tab we just spoke in never shows our own line. Give it back to that tab.
            s.views.get(recentSend.key).append(text,id,true);
            recentSend=null;
        }
        else if(ChatWarnings.party(text.getFormattedText())){
            s.views.get(ChatRules.PARTY).append(text,id,true);
            if(recentSend!=null&&ChatRules.PARTY.equals(recentSend.key))recentSend=null;
        }
        else if(recentSend!=null&&recentSend.host.equals(ServerScope.current())&&System.nanoTime()-recentSend.time<8000000000L){
            SendContext sent=recentSend;
            if(sent.key.startsWith("pm:")&&ChatWarnings.privateMessage(text.getFormattedText())){
                View v=s.views.get(sent.key);Deque<Pending> queue=pending.get(sent.host+"|"+sent.key);Pending failed=queue==null?null:queue.pollLast();
                if(v==null&&failed!=null)v=s.pm(sent.key,failed.name);
                if(v!=null){
                    if(failed!=null)v.hud.printChatMessageWithOptionalDeletion(new ChatComponentText("\u00a77[Failed] To: "+v.name+" "+failed.body),failed.id);
                    v.append(text,id,true);
                }
                recentSend=null;
            }
        }
    }
    /** A typed /g, /t, /party chat or /msg switches the visible tab to match PGM's channel. */
    private static void followChannelCommand(Session s,String text){
        if(!UtilitySettings.showTabChat)return;
        String key=ChatRules.commandChannel(text);
        String pm=key==null?ChatRules.commandPrivate(text):null;
        if(key==null&&pm==null)return;
        if(pm!=null){key="pm:"+pm.toLowerCase(Locale.ROOT);s.pm(key,pm);}
        if(s.views.containsKey(key))s.select(key);
    }
    static final class SendContext {final String host=ServerScope.current(),key;final long time=System.nanoTime();SendContext(String key){this.key=key;}}
    static volatile SendContext recentSend;
    static volatile SendContext recentCommand;
    static void noteSend(String key){recentSend=key==null?null:new SendContext(key);}
    static final class Pending {final int id;final String body,name;final long time=System.nanoTime();Pending(int id,String body,String name){this.id=id;this.body=body;this.name=name;}}
    static final Map<String,Deque<Pending>> pending=new HashMap<>();
    static void expirePending(long now){
        pending.values().removeIf(queue->{queue.removeIf(p->now-p.time>30000000000L);return queue.isEmpty();});
        if(recentSend!=null&&now-recentSend.time>8000000000L)recentSend=null;
        if(recentCommand!=null&&now-recentCommand.time>8000000000L)recentCommand=null;
    }
    static int localId=-10000;
    private static final Pattern SEND_PM=Pattern.compile("^/(?:msg|message|tell|w)\\s+([A-Za-z0-9_]{1,16})\\s+(.+)$",Pattern.CASE_INSENSITIVE);
    static String send(String text){
        if(!fullChat()){noteSend(null);recentCommand=null;return text;}
        Session s=session();String result=ChatRules.outgoing(s.selected,text);
        followChannelCommand(s,text);
        // A tab that turns plain text into /t or /party chat is still the tab that spoke, so its
        // warnings belong there. Without this the warning fell through to All and vanished from
        // the channel the user was typing in.
        recentCommand=text.startsWith("/")||!result.equals(text)?new SendContext(s.selected):null;
        // A typed channel command with a body still spoke in that channel, so its own echo
        // (even when PGM redirects team to global) belongs in that tab.
        noteSend(!text.startsWith("/")?s.selected:ChatRules.typedChannel(text));
        // The routed form is what the server sees, so a tab send counts as its channel command.
        AutoGg.INSTANCE.noteCommand(result);
        Matcher m=SEND_PM.matcher(result);
        if(m.matches()){
            String key="pm:"+m.group(1).toLowerCase(Locale.ROOT);int id=localId--;
            noteSend(key);
            // Do not invent a successful send or infer /r's target. The server's To line is authoritative.
            Deque<Pending> sent=pending.computeIfAbsent(ServerScope.current()+"|"+key,k->new ArrayDeque<>());sent.addLast(new Pending(id,m.group(2).trim(),m.group(1)));while(sent.size()>100)sent.removeFirst();
        }
        return result;
    }
    /**
     * The client's chat keeps every line: this only copies it into the filtered tabs. Nothing is
     * cancelled, so other chat mods and the client's own chat still receive the message.
     */
    @SubscribeEvent(priority=EventPriority.LOWEST) public void serverChat(ClientChatReceivedEvent event){
        if(event.type==2)return;
        observeWelcome(event.message);
        if(!active())return;
        try{
            receive(event.message,0);
        }catch(Exception e){
            System.err.println("OTL: could not route chat message: "+e.getMessage());
        }
    }
    @SubscribeEvent public void open(GuiOpenEvent e){
        if(active()&&e.gui!=null&&e.gui.getClass()==GuiChat.class){
            String initial=ReflectionHelper.getPrivateValue(GuiChat.class,(GuiChat)e.gui,"defaultInputFieldText","field_146409_v");e.gui=new ReliableChatScreen(initial);
        }
    }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;Minecraft mc=MinecraftAccess.get();
        if(mc.ingameGUI!=null&&mc.ingameGUI.getUpdateCounter()%20==0){
            expirePending(System.nanoTime());
            for(Session s:sessions.values())s.trimPrivate();
        }
        if(mc.currentScreen instanceof ReliableChatScreen&&!active())mc.displayGuiScreen(new GuiChat(((ReliableChatScreen)mc.currentScreen).text()));
        // Belt and braces for launchers that paint the chat outside the Chat event.
        if(active()&&!onAll())hideClientLines();else restoreClientLines();
    }
    /** A filtered tab is drawn by us; the client's own chat must not paint All behind it. */
    private static boolean clientLinesHidden;
    private static void hideClientLines(){
        GuiNewChat client=clientChat();if(client==null)return;
        List<ChatLine> drawn=ReflectionHelper.getPrivateValue(GuiNewChat.class,client,"drawnChatLines","field_146253_i");
        if(!drawn.isEmpty())drawn.clear();
        clientLinesHidden=true;
    }
    /** Back on All, the client's own display list is rebuilt from the history we never touched. */
    private static void restoreClientLines(){
        if(!clientLinesHidden)return;clientLinesHidden=false;
        GuiNewChat client=clientChat();if(client!=null)client.refreshChat();
    }
    /**
     * The All tab is the client's own chat, drawn by the client. A filtered tab replaces just that
     * draw: the chat object and the message stream stay the client's, so other chat mods keep working.
     * The event is never cancelled: cancelling it also skips Forge's post(CHAT), which is where the
     * Team Bar and the channel strip are drawn, so the whole HUD above the chat vanished.
     * Blanking the client's own lines is enough, because vanilla's drawChat returns on an empty list.
     */
    @SubscribeEvent(priority=EventPriority.LOWEST) public void chatLayer(RenderGameOverlayEvent.Chat e){
        if(!active()||onAll()){restoreClientLines();return;}
        drawFiltered(e.posX,e.posY);
    }
    private static void drawFiltered(int x,int y){
        hideClientLines();
        GlStateManager.pushMatrix();
        try{GlStateManager.translate(x,y,0);((QuietChat)currentView().hud).drawAt(System.nanoTime());}
        finally{GlStateManager.popMatrix();GlStateManager.color(1,1,1,1);}
    }
    /** Draw the channel strip as a real HUD overlay; GuiNewChat is not rendered on every launcher. */
    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post e){
        if(!HudStage.due(e)||!active())return;
        if(onAll()){tabs();return;}
        // Another mod cancelling the chat stage skips the draw above too, so the tab lands here.
        if(e.type==RenderGameOverlayEvent.ElementType.ALL){
            drawFiltered(0,new ScaledResolution(MinecraftAccess.get()).getScaledHeight()-48);
            tabs();
        }
    }
    private static void tabs(){
        Minecraft mc=MinecraftAccess.get();
        if(!UtilitySettings.showTabChat||mc.currentScreen instanceof HudEditor||mc.currentScreen instanceof ReliableChatScreen)return;
        // Only while typing: the open chat draws its own strip, so the HUD keeps nothing.
        if(UtilitySettings.tabChatTypingOnly)return;
        drawTabs();
    }
    
    static HudLayout.Rect tabBounds(){
        int total=156;
        if(ServerScope.active()){
            total=0;Session s=session();
            for(String key:tabKeys()){View v=s.views.get(key);if(v==null)continue;String label=v.name+(v.unread>0?" "+v.unread:"");total+=key.startsWith("pm:")?Math.min(110,Math.max(52,MinecraftAccess.get().fontRendererObj.getStringWidth(label)+12)):52;}
        }
        return HudLayout.bounds(HudLayout.TABS,(int)Math.ceil(total*UtilitySettings.tabHudSize/100F),(int)Math.ceil(16*UtilitySettings.tabHudSize/100F));
    }
    static void drawTabsPreview(){
        if(active()){drawTabs();return;}
        HudLayout.Rect r=tabBounds();int x=0;float scale=UtilitySettings.tabHudSize/100F;GlStateManager.pushMatrix();
        try{GlStateManager.translate(r.x,r.y,0);GlStateManager.scale(scale,scale,1);
            for(String label:new String[]{"All","Team","Party"}){Gui.drawRect(x,0,x+50,16,ChatAppearance.tabColor(0x33202020,UtilitySettings.chatBackgroundOpacity));if(x==0)Gui.drawRect(x,15,x+50,16,0xFFFFFFFF);MinecraftAccess.get().fontRendererObj.drawStringWithShadow(label,x+4,4,0xFFFFFFFF);x+=52;}
        }finally{GlStateManager.popMatrix();}
    }
    /** The channel strip, drawn the same way on the HUD and in the open chat screen. */
    static void drawTabs(){
        Minecraft mc=MinecraftAccess.get();Session s=session();int width=52;
        HudLayout.Rect box=tabBounds();int left=0;float scale=UtilitySettings.tabHudSize/100F;
        GlStateManager.pushMatrix();
        try{GlStateManager.translate(box.x,box.y,0);GlStateManager.scale(scale,scale,1);
            for(String key:tabKeys()){
                View v=s.views.get(key);if(v==null)continue;
                String label=v.name+(v.unread>0?" "+v.unread:"");
                int w=key.startsWith("pm:")?Math.min(110,Math.max(width,mc.fontRendererObj.getStringWidth(label)+12)):width;
                w=Math.min(w,(int)(box.w/scale)-left);if(w<12)break;
                Gui.drawRect(left,0,left+w-2,16,ChatAppearance.tabColor(key.equals(visibleKey())?0x3B404040:0x33202020,UtilitySettings.chatBackgroundOpacity));
                if(key.equals(visibleKey()))Gui.drawRect(left,15,left+w-2,16,0xFFFFFFFF);
                mc.fontRendererObj.drawStringWithShadow(mc.fontRendererObj.trimStringToWidth(label,w-8),left+4,4,0xFFFFFFFF);
                left+=w;if(left>=box.w/scale)break;
            }
        }finally{GlStateManager.popMatrix();GlStateManager.color(1,1,1,1);}
    }
}

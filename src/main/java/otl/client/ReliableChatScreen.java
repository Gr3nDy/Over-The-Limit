package otl.client;

import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.*;
import org.lwjgl.input.Mouse;

/** Vanilla input, completion, history, clicks and hovers with a channel-tab strip. */
final class ReliableChatScreen extends GuiChat {
    private final String initial;
    private boolean overflow;
    private String context,confirm;
    private int menuX,menuScroll;
    private final List<Tab> tabs=new ArrayList<>();
    private final List<MenuItem> items=new ArrayList<>();
    private final List<String> overflowKeys=new ArrayList<>();
    private ReliableChat.View boundView;
    private long boundContext=-1;
    private ReliableChat.View draggingScroll;
    private int scrollGrab;
    /** First PM tab shown in the strip window; the wheel over the strip scrolls it. */
    private int tabScroll,drawnPmStart,drawnPmEnd;
    private static final class Tab {String key;int x,w;Tab(String k,int x,int w){key=k;this.x=x;this.w=w;}}
    private static final class MenuItem {String label;Runnable action;int y;MenuItem(String l,Runnable a,int y){label=l;action=a;this.y=y;}}
    ReliableChatScreen(String initial){super(initial);this.initial=initial;}
    /** The grey hint in an empty input line: which channel the next message will go to. */
    static String typingHint(String key,String name){
        boolean pm=key!=null&&key.startsWith("pm:");
        return (pm?"Typing to ":"Typing in ")+(name==null?"All":name);
    }
    String text(){return inputField==null?initial:inputField.getText();}
    @Override public void updateScreen(){
        super.updateScreen();
        if(ReliableChat.active()){
            syncView();
            inputField.setMaxStringLength(Math.max(text().length(),ChatRules.inputLimit(ReliableChat.session().selected,text(),ReliableChat.fullChat())));
        }
    }
    @Override public void initGui(){String typing=inputField==null?null:inputField.getText();super.initGui();boundView=ReliableChat.currentView();boundContext=ReliableChat.contextVersion();if(typing!=null)inputField.setText(typing);else if(initial.isEmpty()&&UtilitySettings.rememberDrafts)inputField.setText(boundView.draft);boundView.unread=0;}
    private void storeDraft(){ReliableChat.View view=boundView==null?ReliableChat.currentView():boundView;view.draft=UtilitySettings.rememberDrafts?text():"";}
    private void restoreDraft(){boundView=ReliableChat.currentView();boundContext=ReliableChat.contextVersion();inputField.setMaxStringLength(100);inputField.setText(UtilitySettings.rememberDrafts?boundView.draft:"");inputField.setFocused(true);}
    private boolean syncView(){
        long version=ReliableChat.contextVersion();ReliableChat.View view=ReliableChat.currentView();
        if(version!=boundContext){draggingScroll=null;overflow=false;context=null;confirm=null;tabs.clear();items.clear();overflowKeys.clear();boundContext=version;
            net.minecraftforge.fml.relauncher.ReflectionHelper.setPrivateValue(GuiChat.class,this,false,"waitingOnAutocomplete","field_146414_r");
            net.minecraftforge.fml.relauncher.ReflectionHelper.setPrivateValue(GuiChat.class,this,false,"playerNamesFound","field_146417_i");}
        if(boundView==view)return false;
        draggingScroll=null;
        if(boundView!=null)storeDraft();restoreDraft();view.unread=0;return true;
    }
    @Override public void onGuiClosed(){if(inputField!=null&&ReliableChat.active())storeDraft();if(ReliableChat.active())ReliableChat.currentView().bottom();super.onGuiClosed();ReliableChat.restoreTemporaryChannel();}
    @Override public void sendChatMessage(String msg,boolean addToChat){
        if(!ReliableChat.active()){super.sendChatMessage(msg,addToChat);return;}
        // A transfer may happen between reading the input and sending it. Never publish a stale PM draft.
        if(syncView()){
            // The view changed under this send (welcome, transfer): keep the text in the box
            // instead of silently eating the message the player just pressed enter on.
            if(inputField!=null&&text().isEmpty())inputField.setText(msg);
            return;
        }
        if(msg.length()>ChatRules.inputLimit(ReliableChat.session().selected,msg,ReliableChat.fullChat())){
            ReliableChat.say(new net.minecraft.util.ChatComponentText("OTL: message too long for this channel; shorten it before sending."));return;
        }
        long sendingContext=ReliableChat.contextVersion();
        ReliableChat.View before=ReliableChat.currentView();before.draft=addToChat||!UtilitySettings.rememberDrafts?"":text();
        if(addToChat)mc.ingameGUI.getChatGUI().addToSentMessages(msg);
        String routed=ReliableChat.send(msg);
        if(sendingContext!=ReliableChat.contextVersion()){syncView();return;}
        if(net.minecraftforge.client.ClientCommandHandler.instance.executeCommand(mc.thePlayer,routed)==0)mc.thePlayer.sendChatMessage(routed);
        ReliableChat.restoreTemporaryChannel();
        if(inputField!=null){if(addToChat){ReliableChat.currentView().draft="";inputField.setText("");}else if(before!=ReliableChat.currentView())inputField.setText(ReliableChat.currentView().draft);boundView=ReliableChat.currentView();boundContext=ReliableChat.contextVersion();}
    }
    void select(String key){
        draggingScroll=null;
        // An explicit pick of Team/Party is the player switching channel on purpose: it sticks
        // (no temporary return) and proves channels are live even if the gate shut them off.
        if(ChatRules.TEAM.equals(key)||ChatRules.PARTY.equals(key))ReliableChat.confirmChannels();
        ReliableChat.session().temporaryReturn=null;
        if(!ReliableChat.tabKeys().contains(key)&&!(ReliableChat.fullChat()&&key.startsWith("pm:")&&ReliableChat.session().views.containsKey(key)))return;
        boolean different=!ReliableChat.session().selected.equals(key);
        if(different)storeDraft();ReliableChat.session().select(key);if(different)restoreDraft();inputField.setFocused(true);
        net.minecraftforge.fml.relauncher.ReflectionHelper.setPrivateValue(GuiChat.class,this,false,"waitingOnAutocomplete","field_146414_r");
        net.minecraftforge.fml.relauncher.ReflectionHelper.setPrivateValue(GuiChat.class,this,false,"playerNamesFound","field_146417_i");
        overflow=false;context=null;confirm=null;
    }
    @Override protected void keyTyped(char typed,int key)throws IOException{
        if(key==org.lwjgl.input.Keyboard.KEY_TAB&&isShiftKeyDown()&&UtilitySettings.cycleTabs){
            cycleNext();return;
        }
        inputField.setMaxStringLength(Math.max(text().length(),ChatRules.inputLimit(ReliableChat.session().selected,text(),ReliableChat.fullChat())));
        if((key==org.lwjgl.input.Keyboard.KEY_RETURN||key==org.lwjgl.input.Keyboard.KEY_NUMPADENTER)&&text().trim().length()>ChatRules.inputLimit(ReliableChat.session().selected,text().trim(),ReliableChat.fullChat())){
            sendChatMessage(text().trim(),true);return;
        }
        // Vanilla pages the client's own chat; a filtered tab keeps its own scroll position.
        if(ReliableChat.active()&&!ReliableChat.onAll()&&(key==org.lwjgl.input.Keyboard.KEY_PRIOR||key==org.lwjgl.input.Keyboard.KEY_NEXT)){
            int lines=ReliableChat.currentView().hud.getLineCount();
            if(lines>0)ReliableChat.currentView().hud.scroll(key==org.lwjgl.input.Keyboard.KEY_PRIOR?lines:-lines);
            return;
        }
        super.keyTyped(typed,key);
        // A leading slash is a command, not a channel message: follow it to All without losing it.
        if(ReliableChat.active()&&!ReliableChat.onAll()&&text().startsWith("/")){
            String command=text();
            ReliableChat.currentView().draft="";
            ReliableChat.session().temporaryReturn=null;
            select(ChatRules.ALL);
            inputField.setText(command);
        }
    }
    void cycleNext(){List<String> keys=ReliableChat.tabKeys();if(keys.size()<2)return;int i=keys.indexOf(ReliableChat.session().selected);select(keys.get((i+1)%keys.size()));}
    @Override public void drawScreen(int x,int y,float partial){
        if(ReliableChat.active())syncView();
        // GuiChat reads and scrolls whatever object the client's chat field holds, so hand it the
        // tab on screen for this call and give the client its own chat back afterwards.
        GuiNewChat client=ReliableChat.borrowView();
        try{super.drawScreen(x,y,partial);}finally{ReliableChat.returnChat(client);}
        if(!ReliableChat.active())return;
        // An empty input line names the channel it will send to, so the strip is not the only clue.
        if(UtilitySettings.showTabChat&&text().isEmpty()){
            ReliableChat.View view=ReliableChat.currentView();
            drawString(fontRendererObj,typingHint(view.key,view.name),inputField.xPosition+4,
                inputField.yPosition+(inputField.height-8)/2,0xFF7A7A7A);
        }
        ReliableChat.Session s=ReliableChat.session();tabs.clear();int left=2,top=height-34;
        // "Channel tabs: OFF" hides them while typing too, not just on the HUD.
        if(UtilitySettings.showTabChat){
        List<String> keys=ReliableChat.tabKeys();
        int channelWidth=52,fixed=channelWidth*3+48,pmWidth=Math.max(30,Math.min(96,(width-fixed-10)/Math.max(1,s.visible.size())));
        // PM tabs form a windowed strip: the wheel over it scrolls, and the selected tab is kept in view.
        java.util.List<String> pms=new ArrayList<>();int channels=0;
        for(String key:keys){if(key.startsWith("pm:"))pms.add(key);else channels++;}
        int fit=Math.max(1,(width-2-channels*channelWidth-30)/Math.max(1,pmWidth));
        tabScroll=Math.max(0,Math.min(tabScroll,Math.max(0,pms.size()-fit)));
        int selectedPm=pms.indexOf(s.selected);
        if(selectedPm>=0){
            if(selectedPm<tabScroll)tabScroll=selectedPm;
            else if(selectedPm>=tabScroll+fit)tabScroll=selectedPm-fit+1;
        }
        drawnPmStart=tabScroll;drawnPmEnd=Math.min(pms.size(),tabScroll+fit);
        java.util.List<String> window=new ArrayList<>();
        for(String key:keys)if(!key.startsWith("pm:"))window.add(key);
        window.addAll(pms.subList(drawnPmStart,drawnPmEnd));
        for(String key:window){
            ReliableChat.View v=s.views.get(key);if(v==null)continue;boolean pm=key.startsWith("pm:");int w=pm?pmWidth:channelWidth;
            Tab tab=new Tab(key,left,w);tabs.add(tab);
            drawRect(left,top,left+w-2,top+17,ChatAppearance.tabColor(key.equals(s.selected)?0x3B404040:0x33202020,UtilitySettings.chatBackgroundOpacity));
            if(key.equals(s.selected))drawRect(left,top+16,left+w-2,top+17,0xFFFFFFFF);
            String count=UtilitySettings.counts&&v.unread>0?" "+v.unread:"";
            String name=fontRendererObj.trimStringToWidth(v.name,Math.max(8,w-8-fontRendererObj.getStringWidth(count)-(pm?10:0)));
            drawString(fontRendererObj,name+count,left+4,top+5,pm?0xFFD5A6FF:0xFFFFFFFF);
            if(pm)drawString(fontRendererObj,"x",left+w-12,top+5,FaceUi.MUTED);left+=w;
        }
        if(ReliableChat.fullChat()){
        int hiddenUnread=0;for(ReliableChat.View v:s.views.values())if(v.key.startsWith("pm:")&&!s.visible.contains(v.key))hiddenUnread+=v.unread;
        for(int i=0;i<drawnPmStart;i++)hiddenUnread+=s.views.get(pms.get(i)).unread;
        for(int i=drawnPmEnd;i<pms.size();i++)hiddenUnread+=s.views.get(pms.get(i)).unread;
        String more=UtilitySettings.counts&&hiddenUnread>0?"... "+hiddenUnread:"...";
        int moreW=Math.min(width-left-2,Math.max(26,fontRendererObj.getStringWidth(more)+8));
        tabs.add(new Tab("overflow",left,moreW));drawRect(left,top,left+moreW,top+17,ChatAppearance.tabColor(0x37252525,UtilitySettings.chatBackgroundOpacity));drawString(fontRendererObj,more,left+4,top+5,FaceUi.TEXT);
        }
        }
        ChatScroll.Bar bar=UtilitySettings.chatScrollbar?scrollbar():null;
        if(bar!=null){
            // A slim pill instead of the old boxed bar with ^/v arrows: a barely-there track and
            // a rounded thumb. The hit box stays 9px wide so it is still easy to grab.
            pill(bar.x+3,bar.trackTop,3,bar.trackHeight,0x40000000);
            pill(bar.x+1,bar.thumbTop,7,bar.thumbHeight,draggingScroll!=null?0xF0FFFFFF:0xB0E8E8E8);
        }
        items.clear();if(overflow||context!=null)drawMenu(s);
    }
    /**
     * A rounded-ended bar: the middle is full width, the first and last rows are inset by one
     * pixel on each side. At 3-7px wide that reads as a pill without any texture or shader.
     */
    private static void pill(int x,int y,int w,int h,int colour){
        if(h<=0)return;
        drawRect(x+1,y,x+w-1,y+h,colour);
        if(h>=3){
            drawRect(x,y+1,x+w,y+h-1,colour);
        }
    }

    private void drawMenu(ReliableChat.Session s){
        int w=Math.min(210,width-8),x=Math.max(4,Math.min(menuX,width-w-4));menuX=x;
        List<String> hidden=new ArrayList<>();
        if(overflow)for(String key:overflowKeys)if(s.views.containsKey(key))hidden.add(key);
        int visible=Math.max(1,Math.min(8,(height-65)/18));menuScroll=Math.max(0,Math.min(menuScroll,Math.max(0,hidden.size()-visible)));
        int count=overflow?Math.min(visible,hidden.size())+1:2;
        int start=height-36-count*18;drawRect(x-1,start-1,x+w+1,start+count*18+1,0xFF666666);drawRect(x,start,x+w,start+count*18,0xF0202020);
        if(overflow){
            int row=0;for(int i=menuScroll;i<hidden.size()&&row<visible;i++,row++){
                String key=hidden.get(i);ReliableChat.View v=s.views.get(key);
                String label=v.name+(v.closed?" (closed)":"")+(UtilitySettings.counts&&v.unread>0?" ["+v.unread+"]":"");
                items.add(new MenuItem(label,()->select(key),start+row*18));
            }
            items.add(new MenuItem("clearAll".equals(confirm)?"Confirm: keep latest open PM":"Clear all Private Messages",()->{
                if(!"clearAll".equals(confirm)){confirm="clearAll";return;}String previous=s.selected;s.clearPrivateExceptLatest();if(!previous.equals(s.selected))restoreDraft();overflow=false;confirm=null;
            },start+row*18));
        }else{
            String key=context;
            items.add(new MenuItem("Close tab (keep history)",()->{boolean selected=s.selected.equals(key);storeDraft();s.close(key);context=null;if(selected)restoreDraft();},start));
            items.add(new MenuItem(key.equals(confirm)?"Confirm delete conversation":"Clear conversation history",()->{if(!key.equals(confirm)){confirm=key;return;}boolean selected=s.selected.equals(key);s.clear(key);if(selected)restoreDraft();context=null;confirm=null;},start+18));
        }
        for(MenuItem item:items)drawString(fontRendererObj,fontRendererObj.trimStringToWidth(item.label,w-12),x+6,item.y+5,FaceUi.TEXT);
    }
    @Override protected void mouseClicked(int x,int y,int button)throws IOException{
        if(!ReliableChat.active()){super.mouseClicked(x,y,button);return;}
        syncView();
        if(button==0&&!overflow&&context==null&&UtilitySettings.chatScrollbar){
            ChatScroll.Bar bar=scrollbar();
            if(bar!=null&&bar.contains(x,y)){
                ReliableChat.View v=ReliableChat.currentView();
                // No arrows any more: clicking the track grabs the thumb there and starts a drag.
                draggingScroll=v;scrollGrab=y>=bar.thumbTop&&y<bar.thumbTop+bar.thumbHeight?y-bar.thumbTop:bar.thumbHeight/2;v.scrollTo(bar.offset(y,scrollGrab));
                return;
            }
        }
        if((overflow||context!=null)&&button==0)for(MenuItem item:new ArrayList<>(items))if(x>=menuX&&x<menuX+Math.min(210,width-8)&&y>=item.y&&y<item.y+18){item.action.run();return;}
        if(y>=height-34&&y<height-17){
            for(Tab tab:tabs)if(x>=tab.x&&x<tab.x+tab.w){
                if(tab.key.equals("overflow")){overflow=!overflow;context=null;menuX=Math.min(tab.x,width-214);menuScroll=0;confirm=null;overflowKeys.clear();for(ReliableChat.View view:ReliableChat.session().views.values())if(view.key.startsWith("pm:")){boolean drawn=false;for(Tab t:tabs)if(t.key.equals(view.key))drawn=true;if(!drawn)overflowKeys.add(view.key);}return;}
                if(tab.key.startsWith("pm:")&&(button==1||(button==0&&x>=tab.x+tab.w-14))){
                    if(button==1){context=tab.key;overflow=false;menuX=tab.x;confirm=null;}
                    else{boolean selected=ReliableChat.session().selected.equals(tab.key);storeDraft();ReliableChat.session().close(tab.key);if(selected)restoreDraft();}return;
                }
                if(button==0)select(tab.key);return;
            }
        }
        if(overflow||context!=null){overflow=false;context=null;confirm=null;return;}
        GuiNewChat client=ReliableChat.borrowView();
        try{super.mouseClicked(x,y,button);}finally{ReliableChat.returnChat(client);}
    }
    ChatScroll.Bar scrollbar(){
        // The All tab is the client's own chat, which has no scrollbar of its own.
        if(ReliableChat.onAll())return null;
        ReliableChat.View v=ReliableChat.currentView();return ChatScroll.bar(width,height,v.hud.getChatWidth(),v.hud.getChatScale(),v.hud.getLineCount(),v.totalLines(),v.scroll());
    }
    @Override protected void mouseClickMove(int x,int y,int button,long elapsed){
        syncView();if(draggingScroll!=null){ChatScroll.Bar bar=scrollbar();if(bar!=null)draggingScroll.scrollTo(bar.offset(y,scrollGrab));return;}super.mouseClickMove(x,y,button,elapsed);
    }
    @Override protected void mouseReleased(int x,int y,int state){draggingScroll=null;super.mouseReleased(x,y,state);}
    @Override public void handleMouseInput()throws IOException{
        if(overflow){int wheel=Mouse.getEventDWheel();superHandleMouse();if(wheel!=0)menuScroll=Math.max(0,menuScroll+(wheel>0?-1:1));}
        else{
            // The wheel over the tab strip scrolls the PM window instead of the chat history.
            int stripWheel=Mouse.getEventDWheel();
            int stripY=height-Mouse.getEventY()*height/mc.displayHeight-1;
            if(stripWheel!=0&&UtilitySettings.showTabChat&&stripY>=height-34&&stripY<height-17
                    &&ReliableChat.session().visible.size()>Math.max(0,drawnPmEnd-drawnPmStart)){
                tabScroll=Math.max(0,tabScroll+(stripWheel>0?-1:1));
                Mouse.next();
                return;
            }
            // The wheel scrolls whatever object the client's chat field holds.
            GuiNewChat client=ReliableChat.borrowView();
            try{super.handleMouseInput();}finally{ReliableChat.returnChat(client);}
        }
    }
    private void superHandleMouse()throws IOException{
        // GuiChat's mouse-wheel handler is deliberately bypassed while browsing the popup.
        int button=Mouse.getEventButton();if(button>=0&&Mouse.getEventButtonState()){
            int x=Mouse.getEventX()*width/mc.displayWidth,y=height-Mouse.getEventY()*height/mc.displayHeight-1;mouseClicked(x,y,button);
        }
    }
}

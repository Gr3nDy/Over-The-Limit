package otl.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.nbt.NBTUtil;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Client-side "Stats" player head in the observer hotbar; nothing is sent to the server. */
final class ObserverStatsItem {
    static final ObserverStatsItem INSTANCE=new ObserverStatsItem();
    /** Slot 5 on the hotbar (0-based inventory index 4). */
    static final int SLOT=4;
    static final int INVENTORY=36;
    static final String NAME="\u00a7c\u00a7lPlayer Stats";
    private static final String HEAD_TAG="OTLStatsHead";
    static final String LORE="\u00a77Click to open player's stats";

    private static final Map<UUID,Property> SKINS=new ConcurrentHashMap<>();
    private static final Set<UUID> SKIN_REQUESTS=Collections.newSetFromMap(new ConcurrentHashMap<UUID,Boolean>());
    private static Field guiLeft,guiTop,xSize,ySize,theSlot,doubleClick;
    private static boolean fieldsFailed;

    private State state;
    private String owner;
    private volatile boolean pending;

    private ObserverStatsItem(){}

    /** Moves, drops and restores the one local head without ever touching the network. */
    static final class State {
        ItemStack fake,replaced;
        int slot=-1;
        boolean carried,dropped;

        State(ItemStack fake){this.fake=fake;}

        private int locate(InventoryPlayer inv){
            if(slot>=0&&slot<INVENTORY&&isHead(inv.mainInventory[slot]))return slot;
            for(int i=0;i<INVENTORY;i++)if(isHead(inv.mainInventory[i]))return i;
            return -1;
        }

        boolean grant(InventoryPlayer inv){
            if(dropped||carried||slot>=0||isHead(inv.getItemStack())||locate(inv)>=0)return false;
            slot=SLOT;
            replaced=inv.mainInventory[slot];
            inv.mainInventory[slot]=fake;
            return true;
        }

        void tick(InventoryPlayer inv){
            if(dropped||slot<0||fake==null)return;
            if(isHead(inv.getItemStack())){
                // Head is on the cursor: keep one copy only and never re-inject at the old slot.
                if(slot>=0&&slot<INVENTORY){
                    ItemStack current=inv.mainInventory[slot];
                    if(current!=null&&!isHead(current)){replaced=current;inv.mainInventory[slot]=null;}
                }
                for(int i=0;i<INVENTORY;i++)if(isHead(inv.mainInventory[i]))inv.mainInventory[i]=null;
                carried=true;
                return;
            }
            int at=locate(inv);
            if(at>=0){
                if(at!=slot){
                    // A move that bypassed our handler landed the head elsewhere: follow it and
                    // put the hidden stack back where it came from.
                    if(slot>=0&&slot<INVENTORY&&(inv.mainInventory[slot]==null||isHead(inv.mainInventory[slot])))
                        inv.mainInventory[slot]=replaced;
                    replaced=null;
                    slot=at;
                }
                for(int i=0;i<INVENTORY;i++)if(i!=at&&isHead(inv.mainInventory[i]))inv.mainInventory[i]=null;
                inv.mainInventory[at]=fake;
                carried=false;
                return;
            }
            if(carried){
                carried=false;
                restore(inv);
                dropped=true;
                return;
            }
            if(!isHead(inv.mainInventory[slot])){
                replaced=inv.mainInventory[slot];
                inv.mainInventory[slot]=fake;
            }
        }

        boolean pick(InventoryPlayer inv){
            if(dropped||carried||slot<0||slot>=INVENTORY||!isHead(inv.mainInventory[slot])||inv.getItemStack()!=null)return false;
            inv.mainInventory[slot]=null;
            inv.setItemStack(fake);
            carried=true;
            return true;
        }

        boolean place(InventoryPlayer inv,int target){
            if(dropped||!carried||target<0||target>=INVENTORY||!isHead(inv.getItemStack()))return false;
            if(target!=slot){
                if(inv.mainInventory[target]!=null)return false;
                inv.mainInventory[slot]=replaced;
                replaced=null;
                slot=target;
            }else if(inv.mainInventory[slot]!=null&&!isHead(inv.mainInventory[slot])){
                replaced=inv.mainInventory[slot];
            }
            inv.mainInventory[slot]=fake;
            inv.setItemStack(null);
            carried=false;
            return true;
        }

        boolean move(InventoryPlayer inv,int target){
            if(dropped||carried||slot<0||slot>=INVENTORY||target<0||target>=INVENTORY||target==slot)return false;
            if(!isHead(inv.mainInventory[slot])||inv.mainInventory[target]!=null)return false;
            inv.mainInventory[slot]=replaced;
            replaced=null;
            slot=target;
            inv.mainInventory[target]=fake;
            return true;
        }

        boolean quickMove(InventoryPlayer inv){
            if(dropped||carried||slot<0||slot>=INVENTORY||!isHead(inv.mainInventory[slot]))return false;
            int start=slot<9?9:0,end=slot<9?INVENTORY:9;
            for(int i=start;i<end;i++)if(inv.mainInventory[i]==null)return move(inv,i);
            return false;
        }

        void drop(InventoryPlayer inv){
            if(dropped)return;
            restore(inv);
            dropped=true;
        }

        /** Leaving observer mode forgets the drop so the head comes back next time. */
        void leave(InventoryPlayer inv){
            restore(inv);
            dropped=false;
        }

        void refresh(InventoryPlayer inv,ItemStack next){
            if(next==fake)return;
            if(isHead(inv.getItemStack()))inv.setItemStack(next);
            for(int i=0;i<INVENTORY;i++)if(isHead(inv.mainInventory[i]))inv.mainInventory[i]=next;
            fake=next;
        }

        void restore(InventoryPlayer inv){
            if(slot>=0&&slot<INVENTORY){
                if(carried){
                    if(isHead(inv.getItemStack()))inv.setItemStack(null);
                    if(inv.mainInventory[slot]==null||isHead(inv.mainInventory[slot]))inv.mainInventory[slot]=replaced;
                }else if(isHead(inv.mainInventory[slot])){
                    inv.mainInventory[slot]=replaced;
                }
            }else if(isHead(inv.getItemStack()))inv.setItemStack(null);
            for(int i=0;i<INVENTORY;i++)if(isHead(inv.mainInventory[i]))inv.mainInventory[i]=null;
            if(isHead(inv.getItemStack()))inv.setItemStack(null);
            replaced=null;
            slot=-1;
            carried=false;
        }
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.thePlayer==null||mc.thePlayer.inventory==null){state=null;owner=null;pending=false;return;}
        InventoryPlayer inv=mc.thePlayer.inventory;
        String name=mc.thePlayer.getName();
        GameProfile profile=mc.thePlayer.getGameProfile();
        UUID id=profile==null?null:profile.getId();
        if(name==null||!TeamBar.observing(mc)||!ServerScope.active()){
            if(state!=null)state.leave(inv);
            state=null;
            owner=null;
            pending=false;
            return;
        }
        GameProfile skin=skinProfile(mc,id);
        String key=id!=null?id.toString():name;
        if(state==null||!key.equals(owner)){
            if(state!=null)state.restore(inv);
            state=new State(create(skin));
            owner=key;
        }else if(!hasTextures(state.fake)&&hasTextures(skin)){
            state.refresh(inv,create(skin));
        }
        if(!hasTextures(state.fake)&&id!=null)requestSkin(id,name);
        if(state.carried&&!(mc.currentScreen instanceof GuiContainer))state.drop(inv);
        state.grant(inv);
        state.tick(inv);
        if(pending){
            pending=false;
            if(mc.currentScreen==null&&isHead(mc.thePlayer.getHeldItem()))
                mc.displayGuiScreen(new PlayerStatsScreen(name));
        }
    }

    /** Drops the local head and puts back whatever the slot showed before. */
    void reset(){
        if(state!=null){
            Minecraft mc=MinecraftAccess.get();
            if(mc.thePlayer!=null&&mc.thePlayer.inventory!=null)state.restore(mc.thePlayer.inventory);
        }
        state=null;
        owner=null;
        pending=false;
    }

    @SubscribeEvent public void unload(WorldEvent.Unload event){
        if(!event.world.isRemote)return;
        state=null;
        owner=null;
        pending=false;
    }

    @SubscribeEvent public void interact(PlayerInteractEvent event){
        Minecraft mc=MinecraftAccess.get();
        boolean holding=state!=null&&state.fake!=null&&isHead(event.entityPlayer.getHeldItem());
        if(!shouldOpen(event.action,event.world.isRemote,event.entityPlayer==mc.thePlayer,holding))return;
        event.setCanceled(true);
        pending=true;
    }

    /** Left or right click with the head in hand opens stats instead of using or swinging it. */
    @SubscribeEvent public void mouse(InputEvent.MouseInputEvent event){
        int button=Mouse.getEventButton();
        if((button!=0&&button!=1)||!Mouse.getEventButtonState())return;
        Minecraft mc=MinecraftAccess.get();
        if(!mc.inGameHasFocus||mc.currentScreen!=null||mc.thePlayer==null||state==null||state.fake==null
            ||!isHead(mc.thePlayer.getHeldItem()))return;
        KeyBinding binding=button==0?mc.gameSettings.keyBindAttack:mc.gameSettings.keyBindUseItem;
        KeyBinding.setKeyBindState(binding.getKeyCode(),false);
        binding.isPressed();
        mc.objectMouseOver=null;
        pending=true;
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST) public void containerMouse(GuiScreenEvent.MouseInputEvent.Pre event){
        if(!(event.gui instanceof GuiContainer)||!loadFields())return;
        State s=state;
        if(s==null||s.fake==null)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.thePlayer==null||mc.thePlayer.inventory==null)return;
        InventoryPlayer inv=mc.thePlayer.inventory;
        int button=Mouse.getEventButton();
        if(button<0||button>2)return;
        boolean press=Mouse.getEventButtonState();
        GuiContainer gui=(GuiContainer)event.gui;
        ScaledResolution sr=new ScaledResolution(mc);
        int mx=Mouse.getEventX()*sr.getScaledWidth()/mc.displayWidth;
        int my=sr.getScaledHeight()-Mouse.getEventY()*sr.getScaledHeight()/mc.displayHeight-1;
        Slot hover=slotAt(gui,mx,my);
        int target=playerIndex(hover,inv);
        boolean cursorFake=isHead(inv.getItemStack());
        boolean slotFake=target>=0&&isHead(inv.mainInventory[target]);
        if(!cursorFake&&!slotFake)return;
        event.setCanceled(true);
        clearDoubleClick(gui);
        s.tick(inv);
        if(!press||button>1)return;
        if(isHead(inv.getItemStack())){
            if(hover==null){
                if(outside(gui,mx,my))s.drop(inv);
                return;
            }
            if(target<0||GuiScreen.isShiftKeyDown())return;
            s.place(inv,target);
        }else if(GuiScreen.isShiftKeyDown()){
            if(button==0)s.quickMove(inv);
        }else{
            s.pick(inv);
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST) public void containerKeys(GuiScreenEvent.KeyboardInputEvent.Pre event){
        if(!(event.gui instanceof GuiContainer)||!Keyboard.getEventKeyState()||!loadFields())return;
        State s=state;
        if(s==null||s.fake==null)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.thePlayer==null||mc.thePlayer.inventory==null)return;
        InventoryPlayer inv=mc.thePlayer.inventory;
        boolean cursorFake=isHead(inv.getItemStack());
        Slot hover;
        try{hover=(Slot)theSlot.get(event.gui);}catch(Exception ex){fieldsFailed=true;return;}
        int index=playerIndex(hover,inv);
        boolean slotFake=index>=0&&isHead(inv.mainInventory[index]);
        if(!cursorFake&&!slotFake)return;
        s.tick(inv);
        cursorFake=isHead(inv.getItemStack());
        slotFake=index>=0&&isHead(inv.mainInventory[index]);
        int key=Keyboard.getEventKey();
        if(key==mc.gameSettings.keyBindDrop.getKeyCode()){
            event.setCanceled(true);
            s.drop(inv);
            return;
        }
        if(key==mc.gameSettings.keyBindPickBlock.getKeyCode()){
            event.setCanceled(true);
            return;
        }
        if(slotFake&&!cursorFake)for(int i=0;i<9;i++)if(key==mc.gameSettings.keyBindsHotbar[i].getKeyCode()){
            event.setCanceled(true);
            s.move(inv,i);
            return;
        }
    }

    static ItemStack create(GameProfile profile){
        return decorate(new ItemStack(Items.skull,1,3),profile);
    }

    static ItemStack decorate(ItemStack stack,GameProfile profile){
        if(profile!=null)stack.setTagInfo("SkullOwner",skullTag(profile));
        stack.setStackDisplayName(NAME);
        NBTTagList lore=new NBTTagList();
        lore.appendTag(new NBTTagString(LORE));
        stack.getTagCompound().getCompoundTag("display").setTag("Lore",lore);
        stack.getTagCompound().setBoolean(HEAD_TAG,true);
        return stack;
    }

    /** Vanilla swaps and shift-clicks can copy a stack, so the hidden tag identifies the head even after a copy. */
    static boolean isHead(ItemStack stack){
        return stack!=null&&stack.hasTagCompound()&&stack.getTagCompound().getBoolean(HEAD_TAG);
    }

    static NBTTagCompound skullTag(GameProfile profile){
        return NBTUtil.writeGameProfile(new NBTTagCompound(),profile);
    }

    static boolean hasTextures(ItemStack stack){
        if(stack==null||stack.getTagCompound()==null)return false;
        NBTTagCompound owner=stack.getTagCompound().getCompoundTag("SkullOwner");
        return owner.getCompoundTag("Properties").getTagList("textures",10).tagCount()>0;
    }

    static boolean hasTextures(GameProfile profile){
        return profile!=null&&!profile.getProperties().get("textures").isEmpty();
    }

    /** Tab-list textures are signed and already downloaded; own login profile and a session fetch are fallbacks. */
    static GameProfile skinProfile(Minecraft mc,UUID id){
        GameProfile own=mc.thePlayer.getGameProfile();
        NetHandlerPlayClient handler=mc.getNetHandler();
        if(id!=null&&handler!=null){
            NetworkPlayerInfo info=handler.getPlayerInfo(id);
            if(info!=null&&hasTextures(info.getGameProfile()))return info.getGameProfile();
        }
        if(hasTextures(own))return own;
        Property fetched=id==null?null:SKINS.get(id);
        return fetched==null?own:textured(own,fetched);
    }

    static GameProfile textured(GameProfile profile,Property textures){
        if(profile==null||textures==null)return profile;
        GameProfile copy=new GameProfile(profile.getId(),profile.getName());
        copy.getProperties().put("textures",textures);
        return copy;
    }

    private static void requestSkin(final UUID id,final String name){
        if(!SKIN_REQUESTS.add(id))return;
        Thread thread=new Thread(new Runnable(){
            public void run(){
                try{SKINS.put(id,new Property("textures",PlayerStats.fetchTexturesValue(id)));}
                catch(Exception e){System.err.println("OTL: Stats head skin fetch failed for "+name+": "+e);}
            }
        },"OTL-Stats-Head");
        thread.setDaemon(true);
        thread.start();
    }

    static boolean shouldOpen(PlayerInteractEvent.Action action,boolean remote,boolean self,boolean holding){
        return remote&&self&&holding&&(action==PlayerInteractEvent.Action.RIGHT_CLICK_AIR||action==PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK);
    }

    static int playerIndex(Slot slot,InventoryPlayer inv){
        if(slot==null||slot.inventory!=inv)return -1;
        int index=slot.getSlotIndex();
        return index>=0&&index<INVENTORY?index:-1;
    }

    private static boolean loadFields(){
        if(guiLeft!=null)return true;
        if(fieldsFailed)return false;
        try{
            guiLeft=ReflectionHelper.findField(GuiContainer.class,"guiLeft","field_147003_i");
            guiTop=ReflectionHelper.findField(GuiContainer.class,"guiTop","field_147009_r");
            xSize=ReflectionHelper.findField(GuiContainer.class,"xSize","field_146999_f");
            ySize=ReflectionHelper.findField(GuiContainer.class,"ySize","field_147000_g");
            theSlot=ReflectionHelper.findField(GuiContainer.class,"theSlot","field_147006_u");
            doubleClick=ReflectionHelper.findField(GuiContainer.class,"doubleClick","field_146993_M");
            return true;
        }catch(Exception ex){
            fieldsFailed=true;
            System.err.println("OTL: Observer stats inventory support unavailable: "+ex.getMessage());
            return false;
        }
    }

    static Slot slotAt(GuiContainer gui,int mouseX,int mouseY){
        try{
            int left=guiLeft.getInt(gui),top=guiTop.getInt(gui);
            int x=mouseX-left,y=mouseY-top;
            for(Object entry:gui.inventorySlots.inventorySlots){
                Slot slot=(Slot)entry;
                if(x>=slot.xDisplayPosition-1&&x<slot.xDisplayPosition+17&&y>=slot.yDisplayPosition-1&&y<slot.yDisplayPosition+17)return slot;
            }
        }catch(Exception ex){fieldsFailed=true;}
        return null;
    }

    private static boolean outside(GuiContainer gui,int mouseX,int mouseY){
        try{
            int left=guiLeft.getInt(gui),top=guiTop.getInt(gui);
            return mouseX<left||mouseY<top||mouseX>=left+xSize.getInt(gui)||mouseY>=top+ySize.getInt(gui);
        }catch(Exception ex){fieldsFailed=true;return false;}
    }

    private static void clearDoubleClick(GuiContainer gui){
        try{doubleClick.setBoolean(gui,false);}catch(Exception ex){fieldsFailed=true;}
    }
}

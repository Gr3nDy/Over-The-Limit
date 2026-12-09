package otl.client;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The ten deck designs baked from {@code textures/skateboard.png}, the cart, and the
 * {@code /skateboard} command that opens the picker.
 *
 * <p>Index 3 is the worn red deck from the reference game; 0 is the plain grip of the original
 * model. The last index is the cart, which swaps the mesh rather than the atlas layout. Skins
 * travel over {@link BoardSync}, so other OTL players see the ride you picked.
 */
final class SkateboardSkins {
    static final SkateboardSkins INSTANCE=new SkateboardSkins();
    /** The cart is the last pick: same slot system, same sync field, different mesh. */
    static final int CART=10;
    static final int COUNT=11;
    private static final String[] NAMES={"grip","black","white","red",
        "ember","venom","orbit","noise","sunburst","tide","cart"};
    /** Set by the command; the picker opens on the next tick, once the chat screen has closed. */
    private static boolean openPending;

    /**
     * The chat screen closes the GUI it is on as it shuts down, so opening the picker from the
     * command directly would just close it again. One tick later the chat screen is gone.
     */
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!openPending)return;
        openPending=false;
        net.minecraft.client.Minecraft mc=MinecraftAccess.get();
        if(mc!=null)mc.displayGuiScreen(new SkateboardSettings(null));
    }

    static final CommandBase COMMAND=new CommandBase(){
        public String getCommandName(){return "skateboard";}
        public String getCommandUsage(ICommandSender sender){return "/skateboard ["+String.join("|",NAMES)+"|next]";}
        public boolean canCommandSenderUseCommand(ICommandSender sender){return true;}
        public void processCommand(ICommandSender sender,String[] args){
            if(args.length==0){openPending=true;return;}
            if("next".equalsIgnoreCase(args[0]))UtilitySettings.skateSkin=(skin()+1)%COUNT;
            else{
                int picked=index(args[0]);
                if(picked<0){reply(sender,"No such deck. Try "+String.join(", ",NAMES)+", or next.");return;}
                UtilitySettings.skateSkin=picked;
            }
            UtilitySettings.save();
            reply(sender,"Ride: "+name(skin()));
        }
    };

    private SkateboardSkins(){}

    static int skin(){return Math.max(0,Math.min(COUNT-1,UtilitySettings.skateSkin));}
    static String name(int index){return NAMES[Math.max(0,Math.min(COUNT-1,index))];}

    /**
     * The cart is a metre tall, so the deck's tipped, close-up framing would lay it over and clip
     * it. Each preview screen keeps its own deck scale; these are the cart's framing instead.
     */
    static final float CART_SCALE=90f,CART_PITCH=16f,CART_LIFT=-0.46f;
    static boolean isCart(int index){return index==CART;}

    /** Accepts a name or a 1-based number, since both are natural to type in chat. */
    static int index(String arg){
        for(int i=0;i<NAMES.length;i++)if(NAMES[i].equalsIgnoreCase(arg))return i;
        try{
            int n=Integer.parseInt(arg)-1;
            return n>=0&&n<COUNT?n:-1;
        }catch(NumberFormatException e){
            return -1;
        }
    }

    static ResourceLocation texture(int index){
        return new ResourceLocation("otl","textures/boards/skin_"+Math.max(0,Math.min(COUNT-1,index))+".png");
    }

    /** The baked locker thumbnail for a deck; the Locker and the hold-N wheel both draw these. */    static ResourceLocation thumbnail(int index){
        return new ResourceLocation("otl","textures/locker/deck_"+Math.max(0,Math.min(COUNT-1,index))+".png");
    }

    /** Whether this build ships that thumbnail, so a missing bake falls back to the default deck. */
    static boolean hasThumbnail(net.minecraft.client.Minecraft mc,int index){
        return exists(mc,thumbnail(index));
    }

    /**
     * The deck texture to draw. A build or resource pack that lacks this deck's PNG would
     * otherwise bind the magenta missing-texture checker, so an absent deck draws the default.
     */
    static ResourceLocation texture(net.minecraft.client.Minecraft mc,int index){
        int i=Math.max(0,Math.min(COUNT-1,index));
        return texture(fallback(i,exists(mc,texture(i))));
    }

    /** An absent deck draws the default instead; the default itself is drawn as it is. */
    static int fallback(int index,boolean present){
        int i=Math.max(0,Math.min(COUNT-1,index));
        return i==0||present?i:0;
    }

    private static boolean exists(net.minecraft.client.Minecraft mc,ResourceLocation location){
        try{
            net.minecraft.client.resources.IResourceManager packs=mc.getResourceManager();
            if(packs==null)return true;
            // 1.8 has no resourceExists(); getResource resolves the entry lazily and opens no
            // stream, so asking every frame leaks nothing.
            packs.getResource(location);
            return true;
        }catch(java.io.IOException missing){
            return false;
        }catch(RuntimeException brokenPack){
            return false;   // a broken pack must not take the whole board down with it
        }
    }

    private static void reply(ICommandSender sender,String message){
        sender.addChatMessage(new net.minecraft.util.ChatComponentText(message));
    }
}

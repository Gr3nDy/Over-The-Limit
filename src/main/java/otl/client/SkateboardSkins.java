package otl.client;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ResourceLocation;

/**
 * The four deck designs baked from {@code textures/skateboard.png}, plus the {@code /skateboard}
 * command that opens the picker.
 *
 * <p>Index 3 is the worn red deck from the reference game; 0 is the plain grip of the original
 * model. Skins travel over {@link BoardSync}, so other OTL players see the deck you picked.
 */
final class SkateboardSkins {
    static final int COUNT=4;
    private static final String[] NAMES={"grip","black","white","red"};

    static final CommandBase COMMAND=new CommandBase(){
        public String getCommandName(){return "skateboard";}
        public String getCommandUsage(ICommandSender sender){return "/skateboard [grip|black|white|red|next]";}
        public boolean canCommandSenderUseCommand(ICommandSender sender){return true;}
        public void processCommand(ICommandSender sender,String[] args){
            if(args.length==0){
                // Deferred a tick: GuiChat closes the chat screen after this returns, and that
                // would close the picker straight back to the game.
                net.minecraft.client.Minecraft mc=net.minecraft.client.Minecraft.getMinecraft();
                mc.addScheduledTask(()->mc.displayGuiScreen(new SkateboardSettings(null)));
                return;
            }
            if("next".equalsIgnoreCase(args[0]))UtilitySettings.skateSkin=(skin()+1)%COUNT;
            else{
                int picked=index(args[0]);
                if(picked<0){reply(sender,"No such deck. Try grip, black, white or red.");return;}
                UtilitySettings.skateSkin=picked;
            }
            UtilitySettings.save();
            reply(sender,"Skateboard skin: "+name(skin()));
        }
    };

    private SkateboardSkins(){}

    static int skin(){return Math.max(0,Math.min(COUNT-1,UtilitySettings.skateSkin));}
    static String name(int index){return NAMES[Math.max(0,Math.min(COUNT-1,index))];}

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

    private static void reply(ICommandSender sender,String message){
        sender.addChatMessage(new net.minecraft.util.ChatComponentText(message));
    }
}

package otl.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Client-side ignore list: hides chat authored by listed players; nothing is sent to the server. */
final class IgnoredChat {
    static final IgnoredChat INSTANCE=new IgnoredChat();
    private IgnoredChat(){}

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void chat(ClientChatReceivedEvent event){
        if(event.type==2||event.message==null)return;
        String author=ChatRules.author(event.message.getFormattedText());
        if(UtilitySettings.isIgnored(author))event.setCanceled(true);
    }

    /** Keeps UUID-ignored accounts matched to their current name, and upgrades literals once seen. */
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||UtilitySettings.ignoredCount()==0)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.getNetHandler()==null)return;
        boolean changed=false;
        for(NetworkPlayerInfo info:mc.getNetHandler().getPlayerInfoMap()){
            if(info.getGameProfile()==null||info.getGameProfile().getId()==null)continue;
            String name=info.getGameProfile().getName();
            if(name==null||name.startsWith("|")||!PlayerStats.validName(name))continue;
            String id=info.getGameProfile().getId().toString();
            if(UtilitySettings.ignoredIds.containsKey(id)){
                if(UtilitySettings.updateIgnoredIdName(id,name))changed=true;
                if(UtilitySettings.ignoredLiteral(name)!=null&&UtilitySettings.removeIgnored(name))changed=true;
            }else if(UtilitySettings.ignoredLiteral(name)!=null&&UtilitySettings.addIgnoredId(id,name))changed=true;
        }
        if(changed)UtilitySettings.save();
    }

    private static UUID onlineUuid(String name){
        Minecraft mc=MinecraftAccess.get();
        if(mc.getNetHandler()!=null)for(NetworkPlayerInfo info:mc.getNetHandler().getPlayerInfoMap()){
            if(info.getGameProfile()==null||info.getGameProfile().getId()==null)continue;
            String known=info.getGameProfile().getName();
            if(known!=null&&known.equalsIgnoreCase(name))return info.getGameProfile().getId();
        }
        if(mc.theWorld!=null)for(EntityPlayer player:mc.theWorld.playerEntities)
            if(player.getGameProfile()!=null&&player.getGameProfile().getId()!=null&&name.equalsIgnoreCase(player.getName()))
                return player.getGameProfile().getId();
        return null;
    }

    private static void say(String message){
        ReliableChat.say(new ChatComponentText(message));
    }

    private static List<String> onlineNames(String prefix){
        List<String> names=new ArrayList<>();
        Minecraft mc=MinecraftAccess.get();
        if(mc.getNetHandler()==null)return names;
        String lower=prefix.toLowerCase(Locale.ROOT);
        String self=mc.thePlayer==null?null:mc.thePlayer.getName();
        for(NetworkPlayerInfo info:mc.getNetHandler().getPlayerInfoMap()){
            String name=info.getGameProfile()==null?null:info.getGameProfile().getName();
            if(name==null||name.startsWith("|")||!PlayerStats.validName(name))continue;
            if(name.equalsIgnoreCase(self)||UtilitySettings.isIgnored(name))continue;
            if(name.toLowerCase(Locale.ROOT).startsWith(lower))names.add(name);
        }
        return names;
    }

    static final CommandBase IGNORE=new CommandBase(){
        public String getCommandName(){return "ignore";}
        public String getCommandUsage(ICommandSender sender){return "/ignore <player>";}
        public int getRequiredPermissionLevel(){return 0;}
        public void processCommand(ICommandSender sender,String[] args){
            if(!Otl.requireEnabled(sender))return;
            if(args.length!=1||!PlayerStats.validName(args[0])){say("\u00a7cUsage: /ignore <player>");return;}
            String name=args[0];
            Minecraft mc=MinecraftAccess.get();
            if(mc.thePlayer!=null&&name.equalsIgnoreCase(mc.thePlayer.getName())){say("\u00a7cYou cannot ignore yourself.");return;}
            UtilitySettings.load();
            UUID uuid=onlineUuid(name);
            if(uuid!=null){
                String id=uuid.toString();
                if(UtilitySettings.ignoredIds.containsKey(id)){
                    String shown=UtilitySettings.ignoredName(name);
                    say("\u00a7eYou are already ignoring \u00a7f"+(shown==null?name:shown)+"\u00a7e.");
                    return;
                }
                String literal=UtilitySettings.ignoredLiteral(name);
                if(literal==null&&UtilitySettings.ignoredIdForName(name)!=null){
                    say("\u00a7eYou are already ignoring \u00a7f"+UtilitySettings.ignoredName(name)+"\u00a7e.");
                    return;
                }
                if(literal==null&&UtilitySettings.ignoredCount()>=UtilitySettings.MAX_IGNORED){
                    say("\u00a7cYour ignore list is full ("+UtilitySettings.MAX_IGNORED+" players).");return;
                }
                UtilitySettings.addIgnoredId(id,name);
            }else{
                String existing=UtilitySettings.ignoredName(name);
                if(existing!=null){say("\u00a7eYou are already ignoring \u00a7f"+existing+"\u00a7e.");return;}
                if(UtilitySettings.ignoredCount()>=UtilitySettings.MAX_IGNORED){
                    say("\u00a7cYour ignore list is full ("+UtilitySettings.MAX_IGNORED+" players).");return;
                }
                UtilitySettings.addIgnored(name);
                UtilitySettings.save();
                say("\u00a7aNow ignoring \u00a7f"+name+"\u00a7a.");
                resolveIgnoredUuid(name);
                return;
            }
            UtilitySettings.save();
            say("\u00a7aNow ignoring \u00a7f"+name+"\u00a7a.");
        }
        private void resolveIgnoredUuid(final String name){
            Thread worker=new Thread(()->{
                final UUID id=PlayerStats.lookupUuid(name);
                if(id==null)return;
                Minecraft client=MinecraftAccess.get();
                client.addScheduledTask(()->{
                    UtilitySettings.load();
                    if(UtilitySettings.ignoredLiteral(name)==null)return;
                    boolean changed=UtilitySettings.ignoredIds.containsKey(id.toString())
                        ?UtilitySettings.removeIgnored(name):UtilitySettings.addIgnoredId(id.toString(),name);
                    if(changed)UtilitySettings.save();
                });
            },"OTL Ignore UUID Lookup");
            worker.setDaemon(true);
            worker.start();
        }
        public List<String> addTabCompletionOptions(ICommandSender sender,String[] args,BlockPos pos){
            return args.length==1?onlineNames(args[0]):Collections.<String>emptyList();
        }
    };

    static final CommandBase UNIGNORE=new CommandBase(){
        public String getCommandName(){return "unignore";}
        public String getCommandUsage(ICommandSender sender){return "/unignore <player>";}
        public int getRequiredPermissionLevel(){return 0;}
        public void processCommand(ICommandSender sender,String[] args){
            if(!Otl.requireEnabled(sender))return;
            if(args.length!=1){say("\u00a7cUsage: /unignore <player>");return;}
            UtilitySettings.load();
            String existing=UtilitySettings.ignoredName(args[0]);
            if(existing==null){say("\u00a7eYou are not ignoring \u00a7f"+args[0]+"\u00a7e.");return;}
            UtilitySettings.removeIgnored(existing);
            UtilitySettings.save();
            say("\u00a7aNo longer ignoring \u00a7f"+existing+"\u00a7a.");
        }
        public List<String> addTabCompletionOptions(ICommandSender sender,String[] args,BlockPos pos){
            if(args.length!=1)return Collections.emptyList();
            UtilitySettings.load();
            String lower=args[0].toLowerCase(Locale.ROOT);
            List<String> names=new ArrayList<>();
            for(String name:UtilitySettings.ignoredPlayerList())
                if(name.toLowerCase(Locale.ROOT).startsWith(lower))names.add(name);
            return names;
        }
    };

    static final CommandBase LIST=new CommandBase(){
        public String getCommandName(){return "ignores";}
        public List<String> getCommandAliases(){return Collections.singletonList("ignorelist");}
        public String getCommandUsage(ICommandSender sender){return "/ignores";}
        public int getRequiredPermissionLevel(){return 0;}
        public void processCommand(ICommandSender sender,String[] args){
            if(!Otl.requireEnabled(sender))return;
            UtilitySettings.load();
            List<String> names=UtilitySettings.ignoredPlayerList();
            if(names.isEmpty())say("\u00a77You are not ignoring anyone.");
            else say("\u00a7eIgnored players ("+names.size()+"): \u00a7f"+String.join(", ",names));
        }
    };
}

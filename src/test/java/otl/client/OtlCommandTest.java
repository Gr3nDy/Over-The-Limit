package otl.client;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.junit.Test;
import static org.junit.Assert.*;

public class OtlCommandTest {
    @Test public void otlCommandReportsInstalledVersionWithoutPermission() throws Exception {
        assertEquals("otl",Otl.VERSION_COMMAND.getCommandName());
        assertEquals("/otl",Otl.VERSION_COMMAND.getCommandUsage(null));
        assertEquals(0,Otl.VERSION_COMMAND.getRequiredPermissionLevel());
        final IChatComponent[] sent=new IChatComponent[1];
        ICommandSender sender=new ICommandSender(){
            public String getName(){return "Tester";}
            public IChatComponent getDisplayName(){return new ChatComponentText("Tester");}
            public void addChatMessage(IChatComponent message){sent[0]=message;}
            public boolean canCommandSenderUseCommand(int level,String command){return true;}
            public BlockPos getPosition(){return new BlockPos(0,0,0);}
            public Vec3 getPositionVector(){return new Vec3(0,0,0);}
            public World getEntityWorld(){return null;}
            public Entity getCommandSenderEntity(){return null;}
            public boolean sendCommandFeedback(){return false;}
            public void setCommandStat(net.minecraft.command.CommandResultStats.Type type,int amount){}
        };
        Otl.VERSION_COMMAND.processCommand(sender,new String[]{"ignored"});
        assertNotNull(sent[0]);
        assertTrue(sent[0].getUnformattedText().contains("Over The Limit v"+Otl.VERSION));
    }

    @Test public void mapsCommandOpensTheGalleryForEveryone(){
        assertEquals("maps",Otl.GALLERY_COMMAND.getCommandName());
        assertEquals("/maps",Otl.GALLERY_COMMAND.getCommandUsage(null));
        assertEquals(0,Otl.GALLERY_COMMAND.getRequiredPermissionLevel());
    }

    @Test public void raindropsCommandIsAvailableToEveryone(){
        assertEquals("raindrops",RainDrops.COMMAND.getCommandName());
        assertEquals("/raindrops",RainDrops.COMMAND.getCommandUsage(null));
        assertEquals(0,RainDrops.COMMAND.getRequiredPermissionLevel());
    }
}

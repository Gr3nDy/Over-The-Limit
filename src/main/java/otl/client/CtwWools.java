package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Capture the wool: a taken wool is carried as a wool block in the hand, and a carrier who dies
 * drops it where they fell, so both states are visible client-side. The same bobbing arrow as
 * the CTF markers, in the wool's own colour and drawn through walls.
 */
final class CtwWools {
    static final CtwWools INSTANCE=new CtwWools();
    private CtwWools(){}

    /** The wool block's colour, white when the metadata is not a dye. */
    static int woolColor(int meta){
        return CtfFlags.bannerColor(meta);
    }

    static boolean woolItem(ItemStack stack){
        return stack!=null&&stack.getItem()==Item.getItemFromBlock(Blocks.wool);
    }

    @SubscribeEvent public void render(RenderWorldLastEvent event){
        if(!UtilitySettings.ctw||FaceDoll.preview)return;
        boolean carriers=UtilitySettings.ctwCarrierMarker,loose=UtilitySettings.ctwLooseWoolMarker;
        if(!carriers&&!loose)return;
        Minecraft mc=MinecraftAccess.get();
        if(mc.theWorld==null||mc.getRenderViewEntity()==null)return;
        float partial=event.partialTicks;
        Entity camera=mc.getRenderViewEntity();
        double cx=lerp(camera.lastTickPosX,camera.posX,partial);
        double cy=lerp(camera.lastTickPosY,camera.posY,partial);
        double cz=lerp(camera.lastTickPosZ,camera.posZ,partial);
        if(carriers)for(EntityPlayer player:mc.theWorld.playerEntities){
            if(player==mc.thePlayer)continue;
            ItemStack held=player.getHeldItem();
            if(!woolItem(held))continue;
            CtfFlags.arrow(mc,
                lerp(player.lastTickPosX,player.posX,partial)-cx,
                lerp(player.lastTickPosY,player.posY,partial)-cy+player.height+0.55,
                lerp(player.lastTickPosZ,player.posZ,partial)-cz,
                woolColor(held.getMetadata()),(player.ticksExisted+partial)*0.2F);
        }
        if(loose)for(Object o:mc.theWorld.loadedEntityList){
            if(!(o instanceof EntityItem))continue;
            ItemStack stack=((EntityItem)o).getEntityItem();
            if(!woolItem(stack))continue;
            Entity item=(EntityItem)o;
            CtfFlags.arrow(mc,
                lerp(item.lastTickPosX,item.posX,partial)-cx,
                lerp(item.lastTickPosY,item.posY,partial)-cy+0.9,
                lerp(item.lastTickPosZ,item.posZ,partial)-cz,
                woolColor(stack.getMetadata()),(item.ticksExisted+partial)*0.2F);
        }
    }

    private static double lerp(double last,double now,float partial){
        return last+(now-last)*partial;
    }
}

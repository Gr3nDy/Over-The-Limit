package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

/**
 * The recorded skate sounds: jump and the two landings.
 *
 * <p>Played at the rider's feet with linear attenuation, so the sound belongs to the player: it is
 * loudest on the rider and fades out by about 16 blocks, which is what makes other players able to
 * hear someone else's board. Still client-side - no packet is sent, and only riders this client can
 * see are heard.
 */
final class SkateSfx {
    private static final ResourceLocation JUMP=new ResourceLocation("otl","skate_jump");
    private static final ResourceLocation LAND=new ResourceLocation("otl","skate_land");
    private static final ResourceLocation LAND_GRASS=new ResourceLocation("otl","skate_land_grass");

    /** Distance is fixed by the engine at 16 blocks; this is only how loud it is at the source. */
    private static final float VOLUME=0.5f;

    private SkateSfx(){}

    static void jump(EntityPlayer rider){
        play(JUMP,rider);
    }

    static void land(EntityPlayer rider,boolean grass){
        play(grass?LAND_GRASS:LAND,rider);
    }

    private static void play(ResourceLocation sound,EntityPlayer rider){
        Minecraft mc=MinecraftAccess.get();
        if(mc==null||mc.getSoundHandler()==null)return;
        mc.getSoundHandler().playSound(new PositionedSoundRecord(sound,VOLUME,1f,
            (float)rider.posX,(float)rider.posY,(float)rider.posZ));
    }
}

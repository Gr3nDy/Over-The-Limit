package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;

/**
 * The recorded skate sounds: roll, jump and the two landings.
 *
 * <p>The roll is a 3.46 s loop, so it is restarted when it runs out rather than every tick; the
 * timer is reset when the rider stops, so starting again is immediate. Everything is played
 * through the sound handler like the trick chimes, which keeps it client-side and out of the
 * position-attenuation path that made the old roll sound quiet at speed.
 */
final class SkateSfx {
    private static final ResourceLocation ROLL=new ResourceLocation("otl","skate_roll");
    private static final ResourceLocation JUMP=new ResourceLocation("otl","skate_jump");
    private static final ResourceLocation LAND=new ResourceLocation("otl","skate_land");
    private static final ResourceLocation LAND_GRASS=new ResourceLocation("otl","skate_land_grass");

    /** Length of skate_roll.ogg, rounded up a little so the tail is never cut. */
    static final long ROLL_NANOS=3_500_000_000L;

    /** Package-private so a test can place the clock without a sound device. */
    static long rollAt;

    private SkateSfx(){}

    /** True when a riding roll sound should start now: first push, or the loop has run out. */
    static boolean rollDue(long now){
        return rollAt==0L||now-rollAt>=ROLL_NANOS;
    }

    static void roll(boolean moving){
        if(!moving){
            rollAt=0L;
            return;
        }
        long now=System.nanoTime();
        if(!rollDue(now))return;
        rollAt=now;
        play(ROLL);
    }

    static void jump(){
        play(JUMP);
    }

    static void land(boolean grass){
        play(grass?LAND_GRASS:LAND);
    }

    private static void play(ResourceLocation sound){
        Minecraft mc=MinecraftAccess.get();
        if(mc==null||mc.getSoundHandler()==null)return;
        mc.getSoundHandler().playSound(PositionedSoundRecord.create(sound,1f));
    }

    /** Both paths through a landing call this; a reset must not leave the loop timer armed. */
    static void reset(){
        rollAt=0L;
    }
}

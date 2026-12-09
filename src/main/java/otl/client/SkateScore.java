package otl.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * The skateboard combo popup: a trick name and its chain count.
 *
 * <p>The trick name is baked art, because the hand-drawn marker lettering of the reference game
 * cannot come from Minecraft's bitmap font. The chain count is plain text, tinted the same teal
 * and given a four-way black outline so it matches without a second set of textures.
 *
 * <p>Purely cosmetic - there is no running total. A payout pops the name up for
 * {@link #SHOW_NANOS}, fades it out, and the chime pitch follows the chain.
 *
 * <p>Everything here is local. Nothing is shared over {@link BoardSync}: sending a popup per
 * trick per rider would cost far more service traffic than it is worth.
 *
 * <p>{@link PlayerAnim} calls the event methods from its per-tick state updates, which is where
 * take-off, landing and rail contact are already detected.
 */
final class SkateScore {
    static final SkateScore INSTANCE=new SkateScore();
    /**
     * The eight chimes, cut from the reference SFX. The video plays a rising semitone ladder for
     * the first six, then two legato runs; shipping the real recordings avoids re-pitching one
     * sample at runtime.
     *
     * <p>The eighth entry is the long flourish. A chain past eight wraps back to the first
     * recording, so {@link #chimeFor} keeps the ladder moving rather than holding on one hit.
     */
    static final ResourceLocation[] CHIME={
        new ResourceLocation("otl","skate_trick_1"),new ResourceLocation("otl","skate_trick_2"),
        new ResourceLocation("otl","skate_trick_3"),new ResourceLocation("otl","skate_trick_4"),
        new ResourceLocation("otl","skate_trick_5"),new ResourceLocation("otl","skate_trick_6"),
        new ResourceLocation("otl","skate_trick_7"),new ResourceLocation("otl","skate_trick_8")};

    /** How long a popup stays up, and how much of that is the fade out. */
    static final long SHOW_NANOS=1600000000L,FADE_NANOS=400000000L;
    /** The pop-in: the art starts oversized and snaps to its resting size over this long. */
    static final long POP_NANOS=220000000L;
    /** How much bigger the art starts, as a fraction of its final size. */
    static final float POP_OVERSHOOT=0.35f;
    /** Drawn trick width at 100% scale, in HUD pixels. The source is 512x128. */
    static final int BASE_TRICK_W=96,GAP=1;
    /** The chain hangs slightly right of centre, the way it does in the reference game. */
    static final int COMBO_SHIFT=5;
    private static final int TRICK_SRC_W=512,TRICK_SRC_H=128;
    /** The teal sampled from the reference screenshots, and its outline. */
    static final int TEAL=0xFF00FFAA,OUTLINE=0xFF000000;
    /** How far the caption's outline reaches past its glyphs, in HUD pixels. */
    static final int OUTLINE_PAD=1;
    /** Width the HUD box is sized to when nothing is on screen. */
    private static final int SAMPLE_CHAIN=5;

    static int scale(){return Math.max(50,Math.min(150,UtilitySettings.skateComboScale));}
    static int trickW(){return Math.max(8,BASE_TRICK_W*scale()/100);}
    static int trickH(){return Math.max(1,trickW()*TRICK_SRC_H/TRICK_SRC_W);}
    static String chainText(int chain){return "Combo x"+Math.max(1,chain);}
    /**
     * The caption is drawn at the font's own size, so its height is fixed and only the scale
     * varies. Two pixels of the outline hang outside the glyphs on every side.
     */
    static int comboH(){return Math.max(1,9*scale()/100)+OUTLINE_PAD*2;}
    static int comboW(){return Math.max(1,textWidth(chainText(combo<1?SAMPLE_CHAIN:combo))*scale()/100)+OUTLINE_PAD*2;}
    static int shift(){return COMBO_SHIFT*scale()/100;}
    private static int textWidth(String text){return MinecraftAccess.get().fontRendererObj.getStringWidth(text);}

    private static final String[] TRICK_FILES={"ollie","kickflip","shove_it","treflip"};

    private static final SkateScoreRules RULES=new SkateScoreRules();
    /** True while the local board is fully out, so the HUD never shows for a stowed board. */
    private static boolean riding;
    private static String trickFile;
    private static int combo;
    /** The live grind count shown beside GRIND; 0 when off the rail. */
    private static int grindCount;
    private static long shownAt;
    /** Counts popups shown; the grind chime test needs to see that a flicker showed none. */
    private static int popups;

    static boolean grindStarted(){return RULES.grindStarted();}
    static int grindCount(){return grindCount;}
    static int popups(){return popups;}

    private SkateScore(){}

    static void takeOff(int trick,int tick){RULES.takeOff(trick,tick);}

    static void land(int tick){
        if(RULES.land(tick)<=0)return;
        show(trickFile(RULES.lastTrick()));
    }

    static void rail(boolean onRail,int tick){
        RULES.grind(onRail,tick);
        grindCount=RULES.grindCount();
        // Read after the call: the rules raise this flag only on the tick a real grind begins,
        // and clear it every tick. Reading it before fired a fresh chime on every flicker.
        if(RULES.grindStarted())show("grind");
    }

    static void riding(boolean on){
        if(riding==on)return;
        riding=on;
        if(!on)RULES.bail();
    }

    static void bail(){RULES.bail();}

    static void reset(){
        RULES.reset();
        riding=false;
        trickFile=null;
        combo=0;
        grindCount=0;
        shownAt=0;
        popups=0;
    }

    private static void show(String file){
        trickFile=file;
        combo=RULES.multiplier();
        grindCount=RULES.grindCount();
        shownAt=System.nanoTime();
        popups++;
        chime();
    }

    /** The ladder has eight recordings and wraps, so a long chain keeps climbing instead of stalling. */
    static ResourceLocation chimeFor(int level){
        // Below the first step there is no chain to climb: play the opening hit, never the flourish.
        int i=level<1?0:Math.floorMod(level-1,CHIME.length);
        return CHIME[i];
    }

    private static void chime(){
        // A sound must never be able to break the HUD or the tick that asked for it.
        try{
            Minecraft mc=MinecraftAccess.get();
            if(!UtilitySettings.skateScore||mc==null||mc.getSoundHandler()==null)return;
            mc.getSoundHandler().playSound(PositionedSoundRecord.create(chimeFor(combo),1f));
        }catch(RuntimeException noSound){
            // Headless or half-initialised: drop the sound, keep the popup.
        }
    }

    /** Trick id follows the animation clips: 0 ollie, 1 kickflip, 2 360 shove-it, 3 treflip. */
    static String trickFile(int trick){
        return trick<0||trick>=TRICK_FILES.length?TRICK_FILES[0]:TRICK_FILES[trick];
    }

    /** 0 when the popup has expired, 1 right after it appeared. */
    static float alpha(long now){
        if(trickFile==null)return 0f;
        return fade(now-shownAt);
    }

    /** Pure: the opacity of a popup that appeared {@code age} nanoseconds ago. */
    static float fade(long age){
        if(age<0||age>SHOW_NANOS)return 0f;
        long left=SHOW_NANOS-age;
        return left>=FADE_NANOS?1f:left/(float)FADE_NANOS;
    }

    /**
     * Pure: the scale of a popup that appeared {@code age} nanoseconds ago. Starts at
     * {@code 1+POP_OVERSHOOT} and eases down to 1, so the art lands with a snap.
     */
    static float pop(long age){
        if(age<0)return 1f;
        if(age>=POP_NANOS)return 1f;
        float t=age/(float)POP_NANOS;
        float eased=1f-(1f-t)*(1f-t);
        return 1f+POP_OVERSHOOT*(1f-eased);
    }

    /**
     * Pure: how far to nudge a pop-up of {@code size} scaled by {@code pop} about {@code centre}
     * so its grown edges stay on screen. Without this the overshoot pushes the art past the edge
     * whenever the widget sits against one, which reads as the trick name being cut off.
     */
    static float popShift(float centre,float size,float pop,int screen){
        float half=size*pop/2f,margin=4f;
        if(half>=screen/2f-margin)return 0f;   // already wider than the screen; nothing helps
        float left=centre-half,right=centre+half;
        if(left<margin)return margin-left;
        if(right>screen-margin)return screen-margin-right;
        return 0f;
    }

    static HudLayout.Rect bounds(){
        // A grind puts its count to the right of the name, so the box has to widen for it.
        int w=Math.max(trickW(),comboW());
        if(grindCount>0&&"grind".equals(trickFile))
            w=trickW()+shift()+textWidth(Integer.toString(grindCount))*scale()/100+OUTLINE_PAD*2;
        return HudLayout.bounds(HudLayout.SKATE,w,trickH()+GAP+comboH());
    }

    static void drawPreview(){draw(1f,true);}

    @SubscribeEvent public void unload(WorldEvent.Unload event){
        if(event.world.isRemote)reset();
    }

    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post event){
        Minecraft mc=MinecraftAccess.get();
        if(!HudStage.due(event)||!UtilitySettings.skateScore||mc.thePlayer==null||mc.gameSettings.hideGUI)return;
        if(mc.currentScreen instanceof HudEditor)return;
        if(!riding)return;
        float alpha=alpha(System.nanoTime());
        if(alpha>0f)draw(alpha,false);
    }

    private static void draw(float alpha,boolean preview){
        Minecraft mc=MinecraftAccess.get();
        HudLayout.Rect box=bounds();
        String file=preview?"ollie":trickFile;
        int chain=preview?4:combo;
        if(file==null||chain<1)return;
        int tw=trickW(),th=trickH();
        float textScale=scale()/100f;
        float pop=preview?1f:pop(System.nanoTime()-shownAt);
        // A grind counts its own ticks beside the name; every other trick shows the chain.
        boolean onGrind="grind".equals(file)&&!preview&&grindCount>0;
        String caption=onGrind?Integer.toString(grindCount):chainText(chain);
        // Beside the name, vertically centred, rather than hanging underneath it.
        float captionW=textWidth(caption)*textScale;
        float captionH=9*textScale;
        // The art is centred in its box, so a long chain widening the box cannot drag it off-centre.
        // A grind's box is sized to hold the count as well, so there the art keeps the left edge.
        float artX=onGrind?box.x:box.x+(box.w-tw)/2f;

        GlStateManager.pushMatrix();
        try{
            GlStateManager.enableBlend();
            GlStateManager.color(1f,1f,1f,alpha);
            // Scale about the middle of the popup so the pop grows from its own centre, then
            // nudge it back inside the screen: at 1.35x the art is wider than its own box, so
            // against an edge the outer letters would be cut off.
            net.minecraft.client.gui.ScaledResolution sr=new net.minecraft.client.gui.ScaledResolution(mc);
            float cx=box.x+box.w/2f,cy=box.y+box.h/2f;
            float ox=popShift(cx,box.w,pop,sr.getScaledWidth());
            float oy=popShift(cy,box.h,pop,sr.getScaledHeight());
            GlStateManager.translate(cx+ox,cy+oy,0f);
            GlStateManager.scale(pop,pop,1f);
            GlStateManager.translate(-cx,-cy,0f);
            drawTexture(new ResourceLocation("otl","textures/combo/"+file+".png"),
                Math.round(artX),box.y,tw,th,TRICK_SRC_W,TRICK_SRC_H);
            float x,y;
            if(onGrind){
                x=artX+tw+shift();
                y=box.y+(th-captionH)/2f;
            }else{
                // The chain hangs under the name, nudged right so it reads as a caption.
                x=artX+(tw-captionW)/2f+shift();
                y=box.y+th+GAP;
            }
            String text=caption;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x,y,0f);
            GlStateManager.scale(textScale,textScale,1f);
            // A four-way outline: the bitmap font has no weight, so this fakes the marker look.
            // The offset is divided by the scale so the outline stays one real pixel wide.
            int o=Math.max(1,Math.round(1f/textScale));
            for(int dx=-o;dx<=o;dx+=o)for(int dy=-o;dy<=o;dy+=o)
                if(dx!=0||dy!=0)mc.fontRendererObj.drawString(text,dx,dy,OUTLINE,false);
            mc.fontRendererObj.drawString(text,0,0,TEAL,false);
            GlStateManager.popMatrix();
        }finally{
            GlStateManager.popMatrix();
            GlStateManager.color(1,1,1,1);
            GlStateManager.disableBlend();
        }
        if(preview)Gui.drawRect(box.x-2,box.y-2,box.x+box.w+2,box.y+box.h+2,0x30FFFFFF);
    }

    private static void drawTexture(ResourceLocation texture,int x,int y,int w,int h,int srcW,int srcH){
        MinecraftAccess.get().getTextureManager().bindTexture(texture);
        Gui.drawScaledCustomSizeModalRect(x,y,0,0,srcW,srcH,w,h,srcW,srcH);
    }
}

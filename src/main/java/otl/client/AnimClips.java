package otl.client;

/**
 * Pose curves. Time is in ticks and every angle is in radians; no game state is touched here.
 * Each clip is written against the vanilla model: X swings a limb forward/back, Z spreads it
 * sideways, Y turns it around the shoulder or hip. Elbows and knees fold with X only, so a
 * bent limb never shears through the torso.
 */
final class AnimClips {
    private static final float PI=(float)Math.PI;
    /** A relaxed standing bend: real people never lock their elbows. */
    private static final float STAND_ELBOW=0.16f;

    private AnimClips(){}

    /** Smoothstep, clamped, used for fades. */
    static float smooth(float t){
        t=Math.max(0f,Math.min(1f,t));
        return t*t*(3f-2f*t);
    }

    /** Clean skate base pose: a quiet side-on balance, with one short push layered on top. */
    static void skate(AnimPose p,float push){
        float k=pushContact(push);
        // A skater rides side-on, so both feet turn across the deck about the hip. Without the Y
        // rotation the player stands on the board like it is a bench, facing the way it rolls.
        // The back foot kicks once, then returns to the same planted base pose.
        p.set(AnimPose.RIGHT_LEG,0.06f+0.72f*k,1.02f,0.02f+0.15f*k);
        p.set(AnimPose.LEFT_LEG,-0.36f,1.04f,-0.08f);
        p.kneeRight=0.24f+0.15f*k;
        p.kneeLeft=0.25f;
        // The chest opens back toward the direction of travel while the feet stay across the
        // deck; the head is left to the game so it still follows where the player looks.
        p.set(AnimPose.BODY,0.07f,0.42f,0f);
        // Arms hang out from the body for balance with soft elbows, never folded inward.
        p.set(AnimPose.RIGHT_ARM,-0.12f,0.18f,0.42f);
        p.set(AnimPose.LEFT_ARM,-0.08f,-0.18f,-0.42f);
        p.elbowRight=0.22f;p.elbowLeft=0.22f;
    }

    /**
     * Kick scooter: the deck runs front to back, so the feet point along it instead of across it,
     * and both hands are out on the bar. The back foot kicks the ground on a push.
     */
    static void scooter(AnimPose p,float push){
        float k=pushContact(push);
        p.set(AnimPose.RIGHT_LEG,-0.24f,0.12f,0.05f);
        p.set(AnimPose.LEFT_LEG,0.10f+0.55f*k,0.12f,-0.05f);
        p.kneeRight=0.18f;
        p.kneeLeft=0.24f+0.40f*k;
        // Reaching down to the bar is what stops the rider standing bolt upright on a scooter.
        p.set(AnimPose.BODY,0.14f,0f,0f);
        // The bar is in front of the rider and a negative arm angle reaches forward, so these
        // are negative; a positive angle would put both hands behind the rider, holding air.
        p.set(AnimPose.RIGHT_ARM,-1.28f,0.03f,0.10f);
        p.set(AnimPose.LEFT_ARM,-1.28f,-0.03f,-0.10f);
        p.elbowRight=0.14f;p.elbowLeft=0.14f;
    }

    /**
     * Dolly: the rider stands on the toe plate with the frame behind them, so the arms reach back
     * and down to the top bar and the chest leans away from it, taking the weight.
     */
    static void dolly(AnimPose p,float push){
        float k=pushContact(push);
        p.set(AnimPose.RIGHT_LEG,-0.20f,0.28f,0.04f);
        p.set(AnimPose.LEFT_LEG,-0.04f-0.34f*k,0.28f,-0.04f);
        p.kneeRight=0.26f;
        p.kneeLeft=0.30f+0.40f*k;
        p.set(AnimPose.BODY,-0.15f,0f,0f);
        // The frame stands behind the rider, so the hands go back (positive) and down onto the
        // bar; a negative angle would reach out in front of the plate, holding nothing.
        p.set(AnimPose.RIGHT_ARM,0.95f,0.05f,0.12f);
        p.set(AnimPose.LEFT_ARM,0.95f,-0.05f,-0.12f);
        p.elbowRight=0.12f;p.elbowLeft=0.12f;
    }

    /** The ride's standing pose: a deck rides side-on, the other rides face the way they roll. */
    static void stance(AnimPose p,int skin,float push){
        if(skin==SkateboardSkins.SCOOTER)scooter(p,push);
        else if(skin==SkateboardSkins.DOLLY)dolly(p,push);
        else skate(p,push);
    }

    static void skateCrouch(AnimPose p,float amount){
        p.add(AnimPose.BODY,0.16f*amount,0f,0f);
        p.add(AnimPose.RIGHT_LEG,-0.24f*amount,0f,0f);
        p.add(AnimPose.LEFT_LEG,-0.24f*amount,0f,0f);
        p.kneeRight+=0.42f*amount;p.kneeLeft+=0.42f*amount;
        p.add(AnimPose.RIGHT_ARM,-0.12f*amount,0f,0f);
        p.add(AnimPose.LEFT_ARM,-0.12f*amount,0f,0f);
    }

    static float fallStrength(double drop,double speed){
        // A normal 1.8.9 jump only rises about 1.25 blocks.
        return smooth(((float)drop-1.35f)/0.55f)*smooth(((float)speed-0.24f)/0.30f);
    }

    static void skateFall(AnimPose p,float amount){
        p.add(AnimPose.BODY,0.13f*amount,0f,0f);
        p.add(AnimPose.RIGHT_ARM,-0.22f*amount,0f,0.32f*amount);
        p.add(AnimPose.LEFT_ARM,-0.22f*amount,0f,-0.32f*amount);
        p.add(AnimPose.RIGHT_LEG,0.09f*amount,0f,0f);
        p.add(AnimPose.LEFT_LEG,0.09f*amount,0f,0f);
        p.kneeRight-=0.12f*amount;p.kneeLeft-=0.12f*amount;
        p.boardX=-0.24f*amount;
    }

    static void skateGrind(AnimPose p,float weight){
        if(weight<=0f)return;
        for(int leg:new int[]{AnimPose.RIGHT_LEG,AnimPose.LEFT_LEG}){
            p.angle[leg]+=(-0.16f-p.angle[leg])*weight;
            p.angle[leg+1]*=1f-weight;
            p.angle[leg+2]*=1f-weight;
        }
        p.kneeRight+=(0.34f-p.kneeRight)*weight;
        p.kneeLeft+=(0.34f-p.kneeLeft)*weight;
        p.add(AnimPose.BODY,0.09f*weight,-0.28f*weight,0f);
        p.add(AnimPose.RIGHT_ARM,-0.18f*weight,0f,0.29f*weight);
        p.add(AnimPose.LEFT_ARM,-0.18f*weight,0f,-0.29f*weight);
        p.boardY+=PI*0.5f*weight;
    }

    /** One ollie: crouch, tuck both knees, pop the deck. Trick 0 ollie, 1 kickflip, 2 360 shove-it. */
    static void ollie(AnimPose p,float phase,int trick){
        float tuck=pulse(phase,0.04f,0.38f,0.85f);
        float land=pulse(phase,0.72f,0.87f,1f);
        float flick=pulse(phase,0.12f,0.32f,0.64f);
        float spin=smooth((phase-0.16f)/0.62f);
        // A tre flip is a kickflip and a 360 shove-it at once: both flick and both board axes.
        boolean flip=trick==1||trick==3,shove=trick==2||trick==3;
        p.add(AnimPose.RIGHT_LEG,-0.48f*tuck-0.22f*land,0f,0f);
        p.add(AnimPose.LEFT_LEG,-0.60f*tuck-0.24f*land,0f,flip?-0.38f*flick:0f);
        p.kneeRight+=0.73f*tuck+0.42f*land;
        p.kneeLeft+=0.73f*tuck+0.44f*land;
        p.add(AnimPose.BODY,0.19f*tuck+0.17f*land,shove?-0.34f*flick:0f,0f);
        p.add(AnimPose.RIGHT_ARM,-0.42f*tuck,0f,0.26f*tuck);
        p.add(AnimPose.LEFT_ARM,-0.36f*tuck,0f,-0.26f*tuck);
        p.elbowRight+=0.3f*tuck;p.elbowLeft+=0.3f*tuck;
        p.boardDrop=0.16f*tuck;
        if(trick==0)p.boardX=-0.90f*pulse(phase,0f,0.28f,0.8f);
        else if(flip)p.boardZ=2f*PI*spin;
        // A pop shove-it is not a flat spin: the nose pops up as the board turns, which is what
        // tells it apart from a tre flip at a glance. The tre flip rolls instead (boardZ above).
        if(shove){
            p.boardY=2f*PI*spin;
            p.boardX=-0.55f*pulse(phase,0.10f,0.30f,0.72f);
        }
    }

    static float pulse(float t,float start,float peak,float end){
        return smooth((t-start)/(peak-start))*(1f-smooth((t-peak)/(end-peak)));
    }

    static float pushContact(float t){
        return smooth((t-0.05f)/0.25f)*(1f-smooth((t-0.68f)/0.32f));
    }

    static float pushDip(float t){
        return smooth((t-0.18f)/0.24f)*(1f-smooth((t-0.64f)/0.36f));
    }

    static float place(float t){return smooth((t-0.32f)/0.30f);}
    static float mount(float t){return smooth((t-0.60f)/0.34f);}
    static float setDownZ(float t){return -0.78f*place(t)*(1f-smooth((t-0.67f)/0.25f));}

    static void deploy(AnimPose p,float t){
        float reach=pulse(t,0f,0.22f,0.55f);
        float lower=pulse(t,0.23f,0.56f,0.79f);
        p.set(AnimPose.RIGHT_ARM,1.48f*reach-0.48f*lower,0.10f*reach,0.15f+0.19f*reach);
        p.set(AnimPose.LEFT_ARM,-0.18f*lower,0f,-0.30f*lower);
        p.set(AnimPose.BODY,0.22f*lower,-0.20f*reach,0f);
        p.set(AnimPose.RIGHT_LEG,-0.26f*lower,0f,0.06f);
        p.set(AnimPose.LEFT_LEG,-0.28f*lower,0f,-0.06f);
        p.kneeRight=0.5f*lower;p.kneeLeft=0.54f*lower;
        p.elbowRight=-0.64f*reach-0.26f*lower;p.elbowLeft=-0.16f*lower;
    }

    private static float sin(float v){return (float)Math.sin(v);}
    private static float cos(float v){return (float)Math.cos(v);}
    private static float deg(float v){return v*PI/180f;}
}

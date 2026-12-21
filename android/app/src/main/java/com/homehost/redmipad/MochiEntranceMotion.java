package com.homehost.redmipad;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.view.View;
import android.view.animation.*;
import android.animation.TimeInterpolator;

/** Eighteen light, board-safe entrance motions: nine invited and nine mock-offended. */
final class MochiEntranceMotion {
    enum Style {
        INVITED_BOUNCE_POP, INVITED_SPIRAL_IN, INVITED_SIDE_SCOOT, INVITED_DROP_FLUFF,
        INVITED_DOUBLE_HOP, INVITED_SWIRL, INVITED_POP, INVITED_DASH, INVITED_WIGGLE,
        UNINVITED_SULK_SLIDE, UNINVITED_STIFF_STOMP, UNINVITED_SIDE_EYE,
        UNINVITED_RELUCTANT_PEEK, UNINVITED_FLOP, UNINVITED_DRAG_FEET,
        UNINVITED_TUMBLE, UNINVITED_POP_SIGH, UNINVITED_TURN_AWAY
    }
    private static final Style[] INVITED = {
        Style.INVITED_BOUNCE_POP, Style.INVITED_SPIRAL_IN, Style.INVITED_SIDE_SCOOT,
        Style.INVITED_DROP_FLUFF, Style.INVITED_DOUBLE_HOP, Style.INVITED_SWIRL,
        Style.INVITED_POP, Style.INVITED_DASH, Style.INVITED_WIGGLE
    };
    private static final Style[] UNINVITED = {
        Style.UNINVITED_SULK_SLIDE, Style.UNINVITED_STIFF_STOMP, Style.UNINVITED_SIDE_EYE,
        Style.UNINVITED_RELUCTANT_PEEK, Style.UNINVITED_FLOP, Style.UNINVITED_DRAG_FEET,
        Style.UNINVITED_TUMBLE, Style.UNINVITED_POP_SIGH, Style.UNINVITED_TURN_AWAY
    };
    private MochiEntranceMotion() { }
    static Style style(boolean invited, int variation) {
        return (invited ? INVITED : UNINVITED)[Math.floorMod(variation,
                MochiGameSessionController.VARIATIONS_PER_TONE)];
    }
    static int styleCountForTest() { return Style.values().length; }

    static AnimatorSet play(Context context, View root, View mascot, Style style,
                            boolean enabled, Runnable finished) {
        if (!enabled) { reset(root, mascot); if (finished != null) finished.run(); return null; }
        Motion m = motion(style);
        float d = context.getResources().getDisplayMetrics().density;
        root.setAlpha(0f); root.setTranslationX(m.x[0]*d); root.setTranslationY(m.y[0]*d);
        mascot.setScaleX(m.scale[0]); mascot.setScaleY(m.scale[0]); mascot.setRotation(m.rotation[0]);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(ObjectAnimator.ofFloat(root,"alpha",0f,1f),
            ObjectAnimator.ofFloat(root,"translationX",pixels(m.x,d)),
            ObjectAnimator.ofFloat(root,"translationY",pixels(m.y,d)),
            ObjectAnimator.ofFloat(mascot,"scaleX",m.scale),
            ObjectAnimator.ofFloat(mascot,"scaleY",m.scale),
            ObjectAnimator.ofFloat(mascot,"rotation",m.rotation));
        set.setDuration(m.duration); set.setInterpolator(m.interpolator);
        set.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;
            @Override public void onAnimationCancel(Animator a) { cancelled=true; }
            @Override public void onAnimationEnd(Animator a) { reset(root,mascot); if(!cancelled&&finished!=null)finished.run(); }
        });
        set.start(); return set;
    }

    private static Motion motion(Style s) {
        switch(s) {
            case INVITED_BOUNCE_POP:return m(new float[]{12,0},new float[]{48,-9,0},new float[]{-12,5,0},new float[]{.55f,1.08f,1},720,new OvershootInterpolator(1.15f));
            case INVITED_SPIRAL_IN:return m(new float[]{46,0},new float[]{-38,0},new float[]{-170,0},new float[]{.52f,1},680,new OvershootInterpolator(.8f));
            case INVITED_SIDE_SCOOT:return m(new float[]{52,0},new float[]{4,0},new float[]{22,-4,0},new float[]{.82f,1.05f,1},560,new DecelerateInterpolator(1.6f));
            case INVITED_DROP_FLUFF:return m(new float[]{0,0},new float[]{-70,0},new float[]{7,0},new float[]{.88f,1},700,new BounceInterpolator());
            case INVITED_DOUBLE_HOP:return m(new float[]{0,0},new float[]{46,-15,0},new float[]{0,-7,0},new float[]{.72f,1.1f,1},780,new BounceInterpolator());
            case INVITED_SWIRL:return m(new float[]{-48,0},new float[]{-30,0},new float[]{155,0},new float[]{.6f,1},700,new OvershootInterpolator(1));
            case INVITED_POP:return m(new float[]{0,0},new float[]{0,0},new float[]{0,0},new float[]{.18f,1.12f,1},620,new OvershootInterpolator(1.3f));
            case INVITED_DASH:return m(new float[]{-56,0},new float[]{12,0},new float[]{-27,9,0},new float[]{.9f,1.04f,1},520,new DecelerateInterpolator(2));
            case INVITED_WIGGLE:return m(new float[]{38,0},new float[]{22,0},new float[]{28,-13,7,0},new float[]{.76f,1.06f,1},820,new AccelerateDecelerateInterpolator());
            case UNINVITED_SULK_SLIDE:return m(new float[]{-48,-12,0},new float[]{8,0},new float[]{-18,-8,0},new float[]{.86f,1},860,new DecelerateInterpolator(1.2f));
            case UNINVITED_STIFF_STOMP:return m(new float[]{0,0},new float[]{-48,0},new float[]{0,0},new float[]{.9f,.97f,1},700,new BounceInterpolator());
            case UNINVITED_SIDE_EYE:return m(new float[]{48,0},new float[]{0,0},new float[]{17,0},new float[]{.8f,1},680,new DecelerateInterpolator(1.3f));
            case UNINVITED_RELUCTANT_PEEK:return m(new float[]{-34,-9,0},new float[]{0,0},new float[]{-9,8,0},new float[]{.64f,.92f,1},900,new AccelerateDecelerateInterpolator());
            case UNINVITED_FLOP:return m(new float[]{0,0},new float[]{-66,0},new float[]{112,0},new float[]{.66f,1},850,new BounceInterpolator());
            case UNINVITED_DRAG_FEET:return m(new float[]{52,20,0},new float[]{0,0},new float[]{0,-6,0},new float[]{.82f,1},940,new DecelerateInterpolator(1.1f));
            case UNINVITED_TUMBLE:return m(new float[]{-46,0},new float[]{-36,0},new float[]{-198,0},new float[]{.68f,1},820,new DecelerateInterpolator(1.3f));
            case UNINVITED_POP_SIGH:return m(new float[]{0,0},new float[]{-12,0},new float[]{13,0},new float[]{.3f,.86f,1},800,new OvershootInterpolator(.65f));
            case UNINVITED_TURN_AWAY:return m(new float[]{0,-18,0},new float[]{0,0},new float[]{0,-23,0},new float[]{.9f,1},820,new AccelerateDecelerateInterpolator());
            default:return m(new float[]{20,0},new float[]{5,0},new float[]{0,0},new float[]{.9f,1},420,new DecelerateInterpolator());
        }
    }
    private static Motion m(float[] x,float[] y,float[] r,float[] s,long t,TimeInterpolator i){return new Motion(x,y,r,s,t,i);}
    private static float[] pixels(float[] a,float d){float[] o=new float[a.length];for(int i=0;i<a.length;i++)o[i]=a[i]*d;return o;}
    private static void reset(View r,View m){r.setAlpha(1f);r.setTranslationX(0f);r.setTranslationY(0f);m.setScaleX(1f);m.setScaleY(1f);m.setRotation(0f);}
    private static final class Motion{
        final float[] x,y,rotation,scale;final long duration;final TimeInterpolator interpolator;
        Motion(float[] x,float[] y,float[] r,float[] s,long d,TimeInterpolator i){this.x=x;this.y=y;rotation=r;scale=s;duration=d;interpolator=i;}
    }
}

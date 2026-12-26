package com.peachice.whitedragon;

import android.view.MotionEvent;
import android.view.View;

/**
 * Shared native-button interaction. Observe presses without consuming touch (so a ScrollView can
 * cancel a press, and native click, keyboard, accessibility and disabled handling are preserved).
 * A short click pulse waits one visible frame before running the original action, including when
 * that action replaces a card immediately. Each view has only one pending pulse, and it cannot
 * commit a stale action after the menu has been removed.
 */
final class PressFeedback {
    static final float DOWN=.94f;
    static final int DOWN_MS=45,HOLD_MS=64,UP_MS=115;
    private PressFeedback(){}
    static void bind(View view,View.OnClickListener action){
        touchOnly(view);bindClickOnly(view,action);
    }
    /** Window chrome: native click, no scaling and no delayed page replacement. */
    static void bindNavigation(View view,View.OnClickListener action){
        view.setClickable(true);view.setFocusable(true);
        view.setOnClickListener(action);
    }
    /** Inventory icons own their drag listener; do not replace it. */
    static void bindClickOnly(View view,View.OnClickListener action){
        view.setClickable(true);view.setFocusable(true);
        ClickPulse click=new ClickPulse(action);view.setOnClickListener(click);
        view.addOnAttachStateChangeListener(click);
    }
    private static final class ClickPulse implements View.OnClickListener,View.OnAttachStateChangeListener{
        final View.OnClickListener action;
        Runnable task;
        ClickPulse(View.OnClickListener action){this.action=action;}
        @Override public void onClick(View v){
            if(task!=null||!v.isEnabled()||!v.isAttachedToWindow())return;
            v.animate().cancel();v.setScaleX(DOWN);v.setScaleY(DOWN);
            task=()->{
                task=null;up(v);
                if(v.isAttachedToWindow()&&v.isEnabled())action.onClick(v);
            };
            if(!v.postDelayed(task,HOLD_MS)){task=null;up(v);}
        }
        @Override public void onViewAttachedToWindow(View v){}
        @Override public void onViewDetachedFromWindow(View v){
            if(task!=null){v.removeCallbacks(task);task=null;}
            v.animate().cancel();v.setScaleX(1);v.setScaleY(1);
        }
    }
    /** Native toggles already have their own change action; only add the press motion. */
    static void touchOnly(View view){
        view.setOnTouchListener((v,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(v.isEnabled())v.animate().scaleX(DOWN).scaleY(DOWN).setDuration(DOWN_MS).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:up(v);break;
                default:break;
            }
            return false;
        });
    }
    private static void up(View v){v.animate().scaleX(1f).scaleY(1f).setDuration(UP_MS).start();}
}

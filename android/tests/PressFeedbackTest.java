package com.peachice.whitedragon;
import android.view.MotionEvent;
import android.view.View;
final class PressFeedbackTest{
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args){
        View v=new View();int[] count={0};PressFeedback.bind(v,x->count[0]++);
        check(v.clickable&&v.focusable,"native and accessibility click enabled");
        check(!v.touch(MotionEvent.ACTION_DOWN)&&v.sx==PressFeedback.DOWN,"press observed, never intercept gesture");
        check(!v.touch(MotionEvent.ACTION_CANCEL)&&v.sx==1&&count[0]==0,"scroll-cancel restores scale, no click");
        v.touch(MotionEvent.ACTION_DOWN);v.touch(MotionEvent.ACTION_UP);v.click();
        check(v.sx==PressFeedback.DOWN&&v.delay==64&&count[0]==0,"short tap holds visible pulse");
        v.click();v.flush();check(v.sx==1&&count[0]==1,"one callback only, even double activation");
        v.click();v.detach();v.attach();v.flush();check(count[0]==1&&v.sx==1,"removed page cannot commit stale action");
        v.enabled=false;v.touch(MotionEvent.ACTION_DOWN);v.click();v.flush();check(v.sx==1&&count[0]==1,"disabled remains disabled");
        v.enabled=true;v.click();v.enabled=false;v.flush();check(count[0]==1,"action disabled during pulse not committed");
        v.enabled=true;v.click();v.flush();check(count[0]==2,"keyboard/accessibility activation without touch");
        View drag=new View();int[] gestures={0};drag.setOnTouchListener((x,e)->{gestures[0]++;return true;});
        PressFeedback.bindClickOnly(drag,x->count[0]++);
        check(drag.touch(MotionEvent.ACTION_DOWN)&&gestures[0]==1,"inventory drag listener preserved");
        drag.click();drag.flush();check(count[0]==3,"inventory tap details after explicit performClick");
        View chrome=new View();int[] navigation={0};PressFeedback.bindNavigation(chrome,x->navigation[0]++);
        chrome.touch(MotionEvent.ACTION_DOWN);check(chrome.sx==1&&chrome.sy==1,"window chrome stays at 100%");
        chrome.touch(MotionEvent.ACTION_UP);chrome.click();check(navigation[0]==1&&chrome.delay==0&&chrome.sx==1,"navigation immediate, no pulse");
        System.out.println("PressFeedbackTest OK: cancellation, single action, stale detach, disabled, accessibility, drag ownership");
    }
}

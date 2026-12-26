package android.view;
import java.util.*;
/** Small deterministic stand-in for native callback sequencing; not a renderer. */
public class View {
    public interface OnClickListener{void onClick(View v);}
    public interface OnTouchListener{boolean onTouch(View v,MotionEvent event);}
    public interface OnAttachStateChangeListener{
        void onViewAttachedToWindow(View v);void onViewDetachedFromWindow(View v);
    }
    public boolean enabled=true,attached=true,clickable,focusable;
    public float sx=1,sy=1;
    public long delay;
    OnTouchListener touch;
    OnClickListener click;
    final List<OnAttachStateChangeListener> state=new ArrayList<>();
    final List<Runnable> tasks=new ArrayList<>();
    public void setOnClickListener(OnClickListener value){click=value;}
    public void setOnTouchListener(OnTouchListener value){touch=value;}
    public void setFocusable(boolean value){focusable=value;}
    public void setClickable(boolean value){clickable=value;}
    public boolean isEnabled(){return enabled;}
    public boolean isAttachedToWindow(){return attached;}
    public void setScaleX(float value){sx=value;}
    public void setScaleY(float value){sy=value;}
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener l){state.add(l);}
    public boolean postDelayed(Runnable r,long time){tasks.add(r);delay=time;return true;}
    public boolean removeCallbacks(Runnable r){return tasks.remove(r);}
    public void detach(){attached=false;for(OnAttachStateChangeListener l:state)l.onViewDetachedFromWindow(this);}
    public void attach(){attached=true;for(OnAttachStateChangeListener l:state)l.onViewAttachedToWindow(this);}
    public boolean touch(int action){return touch!=null&&touch.onTouch(this,new MotionEvent(action));}
    public void click(){click.onClick(this);}
    public void flush(){List<Runnable> pending=new ArrayList<>(tasks);tasks.clear();for(Runnable r:pending)r.run();}
    public Animator animate(){return new Animator();}
    public class Animator{
        public Animator scaleX(float value){sx=value;return this;}
        public Animator scaleY(float value){sy=value;return this;}
        public Animator setDuration(long millis){return this;}
        public void start(){}
        public void cancel(){}
    }
}

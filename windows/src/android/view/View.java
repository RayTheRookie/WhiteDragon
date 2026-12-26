package android.view;
import javax.swing.*;import java.awt.*;import java.awt.event.*;import java.util.*;import android.content.Context;import android.graphics.Canvas;import android.graphics.drawable.GradientDrawable;public class View extends JPanel{
 public static final int FOCUS_DOWN=130,IMPORTANT_FOR_ACCESSIBILITY_NO=2,VISIBLE=0,INVISIBLE=4,GONE=8,IMPORTANT_FOR_AUTOFILL_NO=2,LAYER_TYPE_SOFTWARE=1;protected final Context context;protected int pl,pt,pr,pb;private int visibility=VISIBLE;private GradientDrawable drawable;private ViewGroup.LayoutParams lp=new ViewGroup.LayoutParams(-2,-2);private OnClickListener click;private OnTouchListener touch;private boolean consumed,pressed;private View gestureParent,feedbackOwner;private boolean pressFeedbackEnabled=true,pressNavigation;private javax.swing.Timer navPressTimer;private static View pendingNavigationOwner;private float pressScale=1f,pressFrom=1f;private long pressReleaseNanos;private javax.swing.Timer pressTimer;private float viewAlpha=1f,scaleX=1f,scaleY=1f;private boolean clipOutline=false;
 private float elevation=0,hover=0,hoverFrom=0,hoverGoal=0;
 private long hoverStart; private javax.swing.Timer hoverTimer; private static View hoveredOwner;
 private boolean customSurface,stableSurface;
 public void setStableSurface(boolean enabled){stableSurface=enabled;if(enabled){if(hoveredOwner==this)hoveredOwner=null;if(hoverTimer!=null)hoverTimer.stop();hover=hoverGoal=0;hoverStart=0;setPressFeedbackEnabled(false);}repaint();}
 public void setRaisedSurface(boolean enabled){customSurface=enabled;repaint();}
 public float hoverFeedbackProgress(){advanceHover();return hover;}
 private void setHoverTarget(float goal){if(hoverGoal==goal)return;advanceHover();hoverFrom=hover;hoverGoal=goal;hoverStart=System.nanoTime();
  if(hoverTimer==null){hoverTimer=new javax.swing.Timer(16,e->{advanceHover();repaintPress();});hoverTimer.setCoalesce(true);}hoverTimer.restart();
 }
 private void advanceHover(){if(hoverStart==0)return;float t=Math.min(1,(System.nanoTime()-hoverStart)/145000000f),k=1-(1-t)*(1-t)*(1-t);
  hover=hoverFrom+(hoverGoal-hoverFrom)*k;if(t>=1){hover=hoverGoal;hoverStart=0;if(hoverTimer!=null)hoverTimer.stop();}
 }
 private View findHoverOwner(){
   // Only explicit clickable controls and explicitly marked art surfaces may lift.
   // In particular an opted-out window control never propagates hover to the shell.
   for(java.awt.Component c=this;c instanceof View;c=c.getParent()){
    View v=(View)c;if(!v.isEnabled()||v.stableSurface)return null;
    if(v.click!=null)return v.pressFeedbackEnabled?v:null;
    if(v.customSurface&&v.raised())return v;
   }return null;
 }
 private void updateHoverOwner(){View next=findHoverOwner();if(next==hoveredOwner)return;View prev=hoveredOwner;hoveredOwner=next;
  if(prev!=null)prev.setHoverTarget(0);if(next!=null)next.setHoverTarget(1);
 }
 private void exitHover(MouseEvent e){View owner=hoveredOwner;if(owner==null||owner!=this&&!SwingUtilities.isDescendingFrom(this,owner))return;
  if(!owner.contains(SwingUtilities.convertPoint(this,e.getPoint(),owner))){hoveredOwner=null;owner.setHoverTarget(0);}
 }
 private boolean raised(){return !stableSurface&&getWidth()>=45&&getHeight()>=28&&getParent() instanceof View&&
   (customSurface||(drawable!=null&&drawable.isRaisedSurface()&&(click!=null||elevation>0)));}
 private void paintSoftShadow(Graphics2D g,double x,double y,double w,double h,float rad,double unit){
  Graphics2D s=(Graphics2D)g.create();s.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  // The outside contour is almost transparent. Every contour stays inside
  // the reserved gutter, including the more pronounced hover shadow.
  double lift=(1.4+.65*hover)*unit,spread=(3.8+.35*hover)*unit;
  for(int i=8;i>=0;i--){
   double grow=spread*i/8.0;double inward=(8-i)/8.0;
   int alpha=Math.max(1,(int)Math.round((1+6*inward*inward)*(1+.32*hover)));
   s.setColor(new Color(102,76,124,alpha));
   s.fill(new java.awt.geom.RoundRectangle2D.Double(x-grow,y+lift-grow,w+2*grow,h+2*grow,rad*2+grow*2,rad*2+grow*2));
  }
  s.dispose();
 }
 private javax.swing.Timer animation;private int oldW,oldH;private boolean attached;private final java.util.List<OnLayoutChangeListener> layoutListeners=new ArrayList<>();
 public View(Context c){context=c;setOpaque(false);setLayout(null);MouseAdapter m=new MouseAdapter(){
  public void mousePressed(MouseEvent e){
   if(javax.swing.SwingUtilities.isLeftMouseButton(e)&&queuedPointer(e)&&pendingNavigationOwner!=null)pendingNavigationOwner.cancelNavigationFeedback();
   finishFeedback();pressed=true;gestureParent=null;
   if(touch==null){java.awt.Container p=getParent();while(p instanceof View v){if(v.touch!=null){gestureParent=v;break;}p=p.getParent();}}
   if(javax.swing.SwingUtilities.isLeftMouseButton(e)){feedbackOwner=findFeedbackOwner();if(feedbackOwner!=null)feedbackOwner.pressFeedback();}
   consumed=route(e,MotionEvent.ACTION_DOWN);
  }
  public void mouseDragged(MouseEvent e){route(e,MotionEvent.ACTION_MOVE);if(feedbackOwner!=null&&!feedbackContains(e))finishFeedback();}
  public void mouseEntered(MouseEvent e){updateHoverOwner();}public void mouseMoved(MouseEvent e){if(gameSurface){syncSizeHook();onMouseMove(new MotionEvent(MotionEvent.ACTION_MOVE,e));}else updateHoverOwner();}public void mouseExited(MouseEvent e){exitHover(e);if(feedbackOwner!=null&&!feedbackContains(e))finishFeedback();}
  public void mouseReleased(MouseEvent e){
   boolean b=route(e,MotionEvent.ACTION_UP),activate=pressed&&!consumed&&!b&&contains(e.getPoint());
   View owner=feedbackOwner;
   // A real fast pointer tap must still display the press before a page
   // removes its button. Programmatic clicks retain their synchronous API.
   if(activate&&owner!=null&&owner.pressNavigation&&owner.isShowing()&&queuedPointer(e)){
    feedbackOwner=null;owner.deferNavigationFeedback();
   }else{finishFeedback();if(activate)performClick();}
   pressed=false;gestureParent=null;
  }
 };addMouseListener(m);addMouseMotionListener(m);if(hasSizeHook(getClass()))listenForSize();}
 /** Select the actual click owner, so an image or caption shrinks its entire
  * card and a non-interactive descendant never becomes a separate button. */
 private static boolean queuedPointer(MouseEvent e){
  // Lightweight Swing retargeting may create a new event object for a child.
  // Match the current queued pointer's action/instant/button, not object identity.
  AWTEvent current=EventQueue.getCurrentEvent();
  return current instanceof MouseEvent m&&m.getID()==e.getID()&&m.getWhen()==e.getWhen()&&m.getButton()==e.getButton();
 }
 private boolean feedbackContains(MouseEvent e){
  View owner=feedbackOwner;if(owner==null)return false;
  if(owner!=this&&!SwingUtilities.isDescendingFrom(this,owner))return false;
  return owner.contains(SwingUtilities.convertPoint(this,e.getPoint(),owner));
 }
 private View findFeedbackOwner(){
  for(java.awt.Component c=this;c instanceof View;c=c.getParent()){
   View v=(View)c;if(!v.isEnabled())return null;
   if(v.click!=null)return v.pressFeedbackEnabled?v:null;
  }return null;
 }
 public void setPressFeedbackEnabled(boolean enabled){pressFeedbackEnabled=enabled;if(!enabled){cancelNavigationFeedback();resetPressFeedback();}}
 public void setPressNavigation(boolean enabled){pressNavigation=enabled;if(!enabled)cancelNavigationFeedback();}
 private void deferNavigationFeedback(){
  if(pendingNavigationOwner!=null&&pendingNavigationOwner!=this)pendingNavigationOwner.cancelNavigationFeedback();
  if(navPressTimer!=null)navPressTimer.stop();
  pendingNavigationOwner=this;
  navPressTimer=new javax.swing.Timer(55,e->{
   ((javax.swing.Timer)e.getSource()).stop();
   releaseFeedback();
   // The 55ms squash is followed by a short visible rebound before navigation.
   navPressTimer=new javax.swing.Timer(78,finish->{
     ((javax.swing.Timer)finish.getSource()).stop();navPressTimer=null;
     if(pendingNavigationOwner==this)pendingNavigationOwner=null;
     if(isShowing()&&isEnabled())performClick();
   });navPressTimer.setRepeats(false);navPressTimer.start();
  });navPressTimer.setRepeats(false);navPressTimer.start();repaintPress();
 }
 private void cancelNavigationFeedback(){
  if(navPressTimer!=null){navPressTimer.stop();navPressTimer=null;releaseFeedback();}
  if(pendingNavigationOwner==this)pendingNavigationOwner=null;
 }

 private void repaintPress(){repaint();java.awt.Container parent=getParent();if(parent!=null)parent.repaint(getX(),getY(),getWidth(),getHeight());}
 private void pressFeedback(){if(pressTimer!=null)pressTimer.stop();pressReleaseNanos=0;pressScale=.94f;repaintPress();}
 private void finishFeedback(){View owner=feedbackOwner;feedbackOwner=null;if(owner!=null)owner.releaseFeedback();}
 private void releaseFeedback(){
  if(pressScale>=.999f)return;
  pressFrom=pressScale;pressReleaseNanos=System.nanoTime();
  if(pressTimer==null){pressTimer=new javax.swing.Timer(16,e->{advancePress();repaintPress();});pressTimer.setCoalesce(true);}
  pressTimer.restart();repaintPress();
 }
 private void advancePress(){if(pressReleaseNanos==0)return;float t=Math.max(0,Math.min(1,(System.nanoTime()-pressReleaseNanos)/100000000f));float k=1-(1-t)*(1-t)*(1-t);pressScale=pressFrom+(1-pressFrom)*k;if(t>=1){pressScale=1;pressReleaseNanos=0;if(pressTimer!=null)pressTimer.stop();}}
 public float pressFeedbackScale(){advancePress();return pressScale;}
 private void resetPressFeedback(){if(pressTimer!=null)pressTimer.stop();pressReleaseNanos=0;pressScale=1;repaintPress();}
 @Override public void setEnabled(boolean enabled){super.setEnabled(enabled);if(!enabled){if(hoveredOwner==this){hoveredOwner=null;setHoverTarget(0);}cancelNavigationFeedback();finishFeedback();resetPressFeedback();}}

 private boolean sizeListener;
 private static final ClassValue<Boolean> sizeHooks=new ClassValue<>(){protected Boolean computeValue(Class<?> type){for(Class<?> c=type;c!=View.class;c=c.getSuperclass())try{c.getDeclaredMethod("onSizeChanged",int.class,int.class,int.class,int.class);return true;}catch(NoSuchMethodException ignored){}return false;}};
 private static boolean hasSizeHook(Class<?> c){return sizeHooks.get(c);}
 private void listenForSize(){if(sizeListener)return;sizeListener=true;addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){syncSizeHook();}});}
 /** Dispatch Android size hooks before painting or hit-testing, not just on queued AWT resize events. */
 public void syncSizeHook(){if(!sizeListener)return;int w=getWidth(),h=getHeight();if((gameSurface&&(w<=0||h<=0))||w==oldW&&h==oldH)return;int a=oldW,b=oldH;oldW=w;oldH=h;onSizeChanged(w,h,a,b);for(var l:layoutListeners)l.onLayoutChange(this,getX(),getY(),getX()+w,getY()+h,0,0,a,b);}
 private boolean route(MouseEvent e,int a){if(gestureParent!=null)return gestureParent.event(SwingUtilities.convertMouseEvent(this,e,gestureParent),a);return event(e,a);}private boolean event(MouseEvent e,int a){if(gameSurface)syncSizeHook();if(!isEnabled()||javax.swing.SwingUtilities.isRightMouseButton(e))return true;MotionEvent ev=new MotionEvent(a,e);return (touch!=null&&touch.onTouch(this,ev))||onTouchEvent(ev);}
 public Shape windowShape(int w,int h){return null;}
 public Context getContext(){return context;}public android.content.res.Resources getResources(){return context.getResources();} public void setClickable(boolean b){}public void setFocusableInTouchMode(boolean b){setFocusable(b);}public void setOnClickListener(OnClickListener c){click=c;setCursor(c==null?Cursor.getDefaultCursor():Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));}public void setOnTouchListener(OnTouchListener l){touch=l;}public interface OnClickListener{void onClick(View v);}public interface OnTouchListener{boolean onTouch(View v,MotionEvent e);}public boolean performClick(){if(!isEnabled())return false;if(click!=null){click.onClick(this);return true;}if(getParent() instanceof View v)return v.performClick();return false;} public boolean onTouchEvent(MotionEvent e){return false;} protected void onMouseMove(MotionEvent e){} public void setContentDescription(CharSequence s){setToolTipText(s==null?null:s.toString());}
 public void setVisibility(int v){visibility=v;setVisible(v==VISIBLE);if(getParent()==null||getParent() instanceof JRootPane){ }java.awt.Window w=SwingUtilities.getWindowAncestor(this);if(w instanceof JWindow j&&j.getContentPane()==this)j.setVisible(v==VISIBLE);}public int getVisibility(){return visibility;}public void setPadding(int l,int t,int r,int b){pl=l;pt=t;pr=r;pb=b;revalidate();} public int getPaddingLeft(){return pl;}public int getPaddingTop(){return pt;}public int getPaddingRight(){return pr;}public int getPaddingBottom(){return pb;}
 public void setBackground(GradientDrawable d){drawable=d;repaint();}public void setBackgroundColor(int c){drawable=new GradientDrawable();drawable.setColor(c);repaint();}public void setElevation(float f){elevation=Math.max(0,f);repaint();}public void setClipToOutline(boolean b){clipOutline=b;repaint();}public void setClipChildren(boolean b){}public void setClipToPadding(boolean b){}public void setWillNotDraw(boolean b){}public void setLayerType(int a,Object b){}public void setStateListAnimator(Object a){}public void setAlpha(float a){viewAlpha=Math.max(0,Math.min(1,a));repaint();}public void setScaleX(float a){scaleX=a;repaint();}public void setScaleY(float a){scaleY=a;repaint();}public void setTranslationX(float a){}public void setTranslationY(float a){}public Animator animate(){return new Animator(this);}public static class Animator{
    View v;Runnable end;float a=Float.NaN,x=Float.NaN,y=Float.NaN;long duration=130;Animator(View v){this.v=v;}
    public Animator alpha(float z){a=z;return this;}public Animator scaleX(float z){x=z;return this;}public Animator scaleY(float z){y=z;return this;}public Animator translationX(float z){return this;}public Animator translationY(float z){return this;}public Animator setDuration(long z){duration=z;return this;}public Animator withEndAction(Runnable z){end=z;return this;}
    public void start(){cancel();float a0=v.viewAlpha,x0=v.scaleX,y0=v.scaleY,af=Float.isNaN(a)?a0:a,xf=Float.isNaN(x)?x0:x,yf=Float.isNaN(y)?y0:y;
      if(GraphicsEnvironment.isHeadless()||duration<=0){v.setAlpha(af);v.setScaleX(xf);v.setScaleY(yf);if(end!=null)end.run();return;}
      long start=System.nanoTime();v.animation=new javax.swing.Timer(16,e->{float n=Math.min(1,(System.nanoTime()-start)/(duration*1000000f));float k=1-(1-n)*(1-n)*(1-n);v.viewAlpha=a0+(af-a0)*k;v.scaleX=x0+(xf-x0)*k;v.scaleY=y0+(yf-y0)*k;v.repaint();if(n>=1){((javax.swing.Timer)e.getSource()).stop();if(end!=null)end.run();}});v.animation.start();}
    public void cancel(){if(v.animation!=null)v.animation.stop();}
}
 public void setLayoutParams(ViewGroup.LayoutParams p){lp=p;if(getParent()!=null){getParent().invalidate();getParent().revalidate();}revalidate();}public ViewGroup.LayoutParams getLayoutParams(){return lp;} public void addOnLayoutChangeListener(OnLayoutChangeListener l){listenForSize();layoutListeners.add(l);}public interface OnLayoutChangeListener{void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob);}
 public interface OnApplyWindowInsetsListener{WindowInsets onApplyWindowInsets(View v,WindowInsets i);}public void setOnApplyWindowInsetsListener(OnApplyWindowInsetsListener l){} public Object getWindowToken(){return this;}public void setImportantForAutofill(int v){}public void setSaveEnabled(boolean b){}public void requestLayout(){revalidate();}public void getLocationOnScreen(int[] p){Point a=super.getLocationOnScreen();p[0]=a.x;p[1]=a.y;}
 private javax.swing.Timer redraw; private boolean gameSurface; private GameFrameClock gameClock;
 public void setGameSurface(boolean enabled){gameSurface=enabled;setOpaque(enabled);if(enabled)setStableSurface(true);else if(gameClock!=null)gameClock.stop();}
 public boolean isGameSurface(){return gameSurface;}
 public void postInvalidateOnAnimation(){if(!gameSurface){postInvalidateDelayed(16);return;}if(gameClock==null)gameClock=new GameFrameClock(this::repaint);gameClock.request();}public boolean post(Runnable r){SwingUtilities.invokeLater(r);return true;}public boolean postDelayed(Runnable r,long n){return new android.os.Handler().postDelayed(r,n);}public void invalidate(){if(!gameSurface)super.invalidate();repaint();}protected void onDraw(Canvas c){} protected void onSizeChanged(int w,int h,int ow,int oh){}protected void onAttachedToWindow(){}protected void onDetachedFromWindow(){}
 @Override public void addNotify(){super.addNotify();if(!attached){attached=true;onAttachedToWindow();}}@Override public void removeNotify(){if(redraw!=null)redraw.stop();if(gameClock!=null)gameClock.stop();if(hoveredOwner==this)hoveredOwner=null;if(hoverTimer!=null)hoverTimer.stop();hover=hoverGoal=0;hoverStart=0;cancelNavigationFeedback();finishFeedback();resetPressFeedback();if(attached){attached=false;onDetachedFromWindow();}super.removeNotify();}
 @Override public void paint(Graphics a){if(gameSurface)syncSizeHook();Graphics2D g=(Graphics2D)a.create();float inherited=g.getComposite() instanceof AlphaComposite ac?ac.getAlpha():1f;g.setComposite(AlphaComposite.SrcOver.derive(Math.max(0,Math.min(1,viewAlpha*inherited))));advancePress();advanceHover();
 boolean elevated=raised();int w=getWidth(),h=getHeight();
 // Press the entire card AND its shadow as one object, rather than shrinking
 // the picture inside an immobile shadow frame.
 float lift=elevated?1f:1f+.025f*hover;
 float sx=scaleX*pressScale*lift,sy=scaleY*pressScale*lift;
 if(sx!=1f||sy!=1f){g.translate(w/2.0,h/2.0);g.scale(sx,sy);g.translate(-w/2.0,-h/2.0);}
 if(elevated){
  java.awt.geom.Rectangle2D.Double r=surfaceBounds(w,h);
  double unit=Math.min(1.0,Math.min(w,h)/64.0);
  float radius=drawable!=null?drawable.surfaceRadius():15;
  if(customSurface){
   // Illustrated full-bleed surfaces scale uniformly to keep art and text
   // in their original aspect ratio. Never independently squash X/Y.
   double k=Math.min(r.width/w,r.height/h),cw=w*k,ch=h*k;
   double x=(w-cw)/2,y=r.y+(r.height-ch)/2;
   paintSoftShadow(g,x,y,cw,ch,radius,unit);
   g.translate(x,y);g.scale(k,k);
  }else{
   // Normal cards reserve an inset for the background/shadow only. Their
   // children, glyph strokes and geometric controls keep their measured
   // pixel size; the old independent scale destroyed font aspect ratios.
   paintSoftShadow(g,r.x,r.y,r.width,r.height,radius,unit);
   if(clipOutline)g.clip(new java.awt.geom.RoundRectangle2D.Double(r.x,r.y,r.width,r.height,2*radius,2*radius));
  }
 }
 if(clipOutline&&drawable!=null&&(!elevated||customSurface))g.clip(drawable.outline(getWidth(),getHeight()));super.paint(g);g.dispose();}
 private java.awt.geom.Rectangle2D.Double surfaceBounds(int w,int h){
  double unit=Math.min(1.0,Math.min(w,h)/64.0);
  double mx=(7.4-1.55*hover)*unit,my=(6.6-1.25*hover)*unit,bottom=(9.0-1.0*hover)*unit;
  return new java.awt.geom.Rectangle2D.Double(mx,my,Math.max(1,w-2*mx),Math.max(1,h-my-bottom));
 }
 @Override protected void paintComponent(Graphics a){Graphics2D g=(Graphics2D)a.create();
  if(drawable!=null){if(raised()&&!customSurface){var r=surfaceBounds(getWidth(),getHeight());Graphics2D bg=(Graphics2D)g.create();bg.translate(r.x,r.y);drawable.draw(bg,Math.max(1,(int)Math.floor(r.width)),Math.max(1,(int)Math.floor(r.height)));bg.dispose();}
   else drawable.draw(g,getWidth(),getHeight());}
  onDraw(new Canvas(g));g.dispose();
 }
 public int getMeasuredWidth(){return getPreferredSize().width;}public int getMeasuredHeight(){return getPreferredSize().height;}public void measure(int w,int h){}public static class MeasureSpec{public static int AT_MOST=1,UNSPECIFIED=0,EXACTLY=2;public static int makeMeasureSpec(int s,int m){return s;}}public Dimension measureFor(int w){return new Dimension(Math.max(0,w),Math.max(0,pt+pb+20));}public void setImportantForAccessibility(int i){} public void postInvalidateDelayed(long ms){int delay=(int)Math.max(1,Math.min(ms,Integer.MAX_VALUE));if(redraw==null){redraw=new javax.swing.Timer(delay,e->repaint());redraw.setRepeats(false);redraw.setCoalesce(true);}else if(redraw.isRunning())return;redraw.setInitialDelay(delay);redraw.start();}public void setMinimumWidth(int w){setMinimumSize(new Dimension(w,getMinimumSize().height));}public void setMinimumHeight(int h){setMinimumSize(new Dimension(getMinimumSize().width,h));}public void requestDisallowInterceptTouchEvent(boolean b){}
}
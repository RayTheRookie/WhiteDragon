package android.view;
import java.awt.*;
import java.awt.event.*;
import java.util.function.BooleanSupplier;
import javax.swing.*;
import java.util.*;
/** A window is attached once; navigation changes its existing content in place. */
public class WindowManager {
 public static class LayoutParams extends ViewGroup.LayoutParams{
  public static final int TYPE_APPLICATION_OVERLAY=1,FLAG_NOT_FOCUSABLE=1,FLAG_NOT_TOUCH_MODAL=2,FLAG_LAYOUT_IN_SCREEN=4,FLAG_NOT_TOUCHABLE=8,FLAG_SECURE=16,SOFT_INPUT_ADJUST_RESIZE=32,SOFT_INPUT_STATE_ALWAYS_HIDDEN=64;
  public int flags,x,y,gravity,softInputMode;public float alpha=1;
  public LayoutParams(int w,int h,int t,int flags,int f){super(w,h);this.flags=flags;}
 }
 private final Map<View,java.awt.Window> windows=new IdentityHashMap<>();
 public static View lastView;
 public void addView(View v,LayoutParams p){addView(v,p,null,null);}
 /** A real focusable modeless dialog is required for outside-click dismissal.
  * Ownerless JWindow cannot reliably activate on Windows. No global input hook,
  * invisible fullscreen layer or pointer history is involved. */
 public void addDismissibleView(View v,LayoutParams p,BooleanSupplier protect,Runnable dismiss){addView(v,p,protect,dismiss);}
 private void addView(View v,LayoutParams p,BooleanSupplier protect,Runnable dismiss){
  lastView=v;if(GraphicsEnvironment.isHeadless()){v.setSize(p.width,p.height);v.doLayout();if(v.isGameSurface())v.syncSizeHook();return;}
  java.awt.Window w;
  if(dismiss!=null){
   JDialog d=new JDialog((Frame)null,false);d.setUndecorated(true);d.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
   d.setModalityType(Dialog.ModalityType.MODELESS);w=d;
  }else w=new JWindow();
  w.setType(java.awt.Window.Type.UTILITY);w.setAlwaysOnTop(true);
  w.setFocusableWindowState((p.flags&LayoutParams.FLAG_NOT_FOCUSABLE)==0);w.setAutoRequestFocus((p.flags&LayoutParams.FLAG_NOT_FOCUSABLE)==0);
  boolean shaped=v.windowShape(p.width,p.height)!=null &&
      w.getGraphicsConfiguration().getDevice().isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT);
  w.setBackground(shaped||v.isGameSurface()?new Color(0xF8F7FA):new Color(0,0,0,0));((RootPaneContainer)w).setContentPane(v);windows.put(v,w);
  try{
  if(dismiss!=null)w.addWindowFocusListener(new DismissOnOutside(v,w,protect,dismiss));
  updateViewLayout(v,p);w.setVisible(v.getVisibility()==View.VISIBLE);
  if(dismiss!=null&&w.isVisible()&&(p.flags&LayoutParams.FLAG_NOT_FOCUSABLE)==0)w.requestFocus();
  }catch(RuntimeException ex){windows.remove(v);w.dispose();throw ex;}
 }
 /** Delay until AWT has resolved the receiving window. A focus transfer to a
  * local owned/child popup or confirmation is not an outside click. Removal and
  * navigation invalidate stale callbacks through the identity of the peer. */
 final class DismissOnOutside extends WindowAdapter {
  private final View view;private final java.awt.Window peer;
  private final BooleanSupplier protect;private final Runnable dismiss;
  private boolean armed,queued;
  DismissOnOutside(View v,java.awt.Window w,BooleanSupplier protect,Runnable dismiss){view=v;peer=w;this.protect=protect;this.dismiss=dismiss;}
  private boolean held(){return protect!=null&&protect.getAsBoolean();}
  @Override public void windowGainedFocus(WindowEvent e){armed=true;}
  @Override public void windowLostFocus(WindowEvent e){
   if(!armed||queued||held()||!peer.isEnabled()||!view.isEnabled()||internal(peer,e.getOppositeWindow()))return;
   queued=true;SwingUtilities.invokeLater(()->{
    queued=false;
    if(windows.get(view)!=peer||!peer.isShowing()||!peer.isEnabled()||!view.isEnabled()||held()||peer.isFocused())return;
    java.awt.Window active=KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
    if(internal(peer,active)||hasConfirmation(peer)||MenuSelectionManager.defaultManager().getSelectedPath().length>0)return;
    armed=false;dismiss.run();
   });
  }
 }
 static boolean internal(java.awt.Window menu,java.awt.Window destination){
  for(java.awt.Window w=destination;w!=null;w=w.getOwner())if(w==menu)return true;
  // Swing confirmation/input dialogs can be owned by the shared hidden frame.
  return destination instanceof Dialog&&destination.isShowing();
 }
 static boolean hasConfirmation(java.awt.Window menu){
  for(java.awt.Window w:java.awt.Window.getWindows())if(w!=menu&&w.isShowing()&&w instanceof Dialog d&&d.isModal())return true;
  return false;
 }

 public void updateViewLayout(View v,LayoutParams p){
  if(GraphicsEnvironment.isHeadless()){if(v.getWidth()!=p.width||v.getHeight()!=p.height){v.setSize(p.width,p.height);v.doLayout();}if(v.isGameSurface())v.syncSizeHook();return;}
  java.awt.Window w=windows.get(v);if(w==null)return;
  if(p.width<=1||p.height<=1||p.alpha==0){w.setVisible(false);return;}
  boolean resize=w.getWidth()!=p.width||w.getHeight()!=p.height;
  if(resize||w.getX()!=p.x||w.getY()!=p.y)w.setBounds(p.x,p.y,p.width,p.height);
  if(resize)applyShape(w,v,p);
  if(resize||v.getWidth()!=p.width||v.getHeight()!=p.height){v.setSize(p.width,p.height);v.doLayout();}
  if(v.isGameSurface()){if(!w.isDisplayable())w.addNotify();w.validate();v.doLayout();v.syncSizeHook();}
  if(v.getVisibility()==View.VISIBLE&&!w.isVisible())w.setVisible(true);
  v.repaint();
 }
 private void applyShape(java.awt.Window w,View v,LayoutParams p){
  if(!w.isOpaque())return;
  Shape shape=v.windowShape(p.width,p.height);
  if(shape!=null)try{w.setShape(shape);}catch(UnsupportedOperationException ignored){/* rectangular fallback */}
 }
 /** Swap page children while retaining the same native peer and bounds. */
 public void relayoutView(View v,LayoutParams p){
  lastView=v;
  java.awt.Window w=windows.get(v);boolean resized=w!=null&&(w.getWidth()!=p.width||w.getHeight()!=p.height);
  if(w!=null&&(resized||w.getX()!=p.x||w.getY()!=p.y))w.setBounds(p.x,p.y,p.width,p.height);
  if(w!=null&&(resized||v.getWidth()!=p.width||v.getHeight()!=p.height))applyShape(w,v,p);
  v.setSize(p.width,p.height);
  if(w==null)v.doLayout();
  else {v.revalidate();w.validate();}
  v.repaint();
 }
 public void removeViewImmediate(View v){java.awt.Window w=windows.remove(v);if(w!=null)w.dispose();}
 public void removeView(View v){removeViewImmediate(v);}
 public static java.awt.Rectangle workArea(){
  if(GraphicsEnvironment.isHeadless())return new java.awt.Rectangle(0,0,1280,800);
  GraphicsConfiguration gc=GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();java.awt.Rectangle r=gc.getBounds();java.awt.Insets i=Toolkit.getDefaultToolkit().getScreenInsets(gc);return new java.awt.Rectangle(r.x+i.left,r.y+i.top,r.width-i.left-i.right,r.height-i.top-i.bottom);
 }
}

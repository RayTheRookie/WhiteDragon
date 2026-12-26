package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.widget.ScrollView;
import java.awt.Component;
import java.awt.event.*;
import javax.swing.SwingUtilities;
import java.lang.reflect.Method;

/** Production temple district hotspot -> ritual scene -> actual result view. */
public final class TempleTownEntryTest {
    static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    static void call(PetService p,String n)throws Exception{Method m=PetService.class.getDeclaredMethod(n);m.setAccessible(true);m.invoke(p);}
    static void tap(View v,int x,int y){
        for(MouseListener m:v.getMouseListeners()){m.mousePressed(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,100,0,x,y,x,y,1,false,MouseEvent.BUTTON1));m.mouseReleased(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,180,0,x,y,x,y,1,false,MouseEvent.BUTTON1));}
    }
    static View icon(Component c,String name){
        if(c instanceof View&&name.equals(((View)c).getToolTipText()))return (View)c;
        if(c instanceof java.awt.Container)for(Component child:((java.awt.Container)c).getComponents()){View match=icon(child,name);if(match!=null)return match;}
        return null;
    }
    static ScrollView scroll(View v){for(Component x=v.getParent();x!=null;x=x.getParent())if(x instanceof ScrollView)return (ScrollView)x;throw new AssertionError("no scroll");}
    static TownHudStatus hud(Component root,boolean detail){
        if(root instanceof TownHudStatus&&((TownHudStatus)root).detailed==detail)return (TownHudStatus)root;
        if(root instanceof java.awt.Container)for(Component child:((java.awt.Container)root).getComponents()){TownHudStatus match=hud(child,detail);if(match!=null)return match;}
        return null;
    }
    static android.widget.TextView checkModalHeader(View shell,TempleView v,String label){
        android.widget.TextView close=TempleRitualUiTest.find(v,"关闭"),title=TempleRitualUiTest.find(v,"小龙的仪式结果");
        for(android.widget.TextView control:new android.widget.TextView[]{close,title}){
            check(control!=null&&control.getWidth()>0&&control.getHeight()>0,"modal header laid out "+label);
            java.awt.Point at=SwingUtilities.convertPoint(control,control.getWidth()/2,control.getHeight()/2,shell);
            Component covering=SwingUtilities.getDeepestComponentAt(shell,at.x,at.y);
            check(covering!=null&&(covering==control||SwingUtilities.isDescendingFrom(covering,control)),"result header real hit not covered: "+label+" actual "+covering);
        }
        return close;
    }
    public static void main(String[] args)throws Exception{
        SwingUtilities.invokeAndWait(()->{
            PetService p=null;try{
                p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
                String[] ids={"daily","slip","bazi","astrology","qimen","tarot"};
                String[] primary={"领取今日小笺","摇签筒 · 抽一签","推算四柱","绘制星座小卡","排一张九宫简盘","洗牌并抽三张"};
                for(int[] size:new int[][]{{380,740},{800,550},{1041,723}})for(int n=0;n<6;n++){
                    call(p,"showTemple");View shell=WindowManager.lastView;shell.setSize(size[0],size[1]);shell.doLayout();
                    DistrictSceneView district=TempleRitualUiTest.findType(shell,DistrictSceneView.class);
                    check(district!=null,"actual temple lobby");
                    int target=-1;for(int i=0;i<district.data.targets.length;i++)if(ids[n].equals(district.data.targets[i].id)){target=i;break;}
                    check(target>=0,"hotspot "+ids[n]);float[] pt=district.point(target);
                    tap(district,Math.round(pt[0]),Math.round(pt[1]));
                    shell=WindowManager.lastView;shell.setSize(size[0],size[1]);shell.doLayout();
                    TempleView v=TempleRitualUiTest.findType(shell,TempleView.class);
                    check(v!=null&&TempleRitualUiTest.findType(v,TempleIllustrationView.class)!=null,"native ritual entry "+ids[n]);
                    check(TempleRitualUiTest.findType(v,TempleIllustrationView.class).runtimeArtReady()&&TempleRitualUiTest.findType(v,TempleIllustrationView.class).backdropReady(),"all generated art plus dedicated altar backdrop "+ids[n]);
                    check(v.getWidth()==scroll(v).getWidth(),"ritual full-width scene "+v.getWidth()+" / "+scroll(v).getWidth());
                    check(v.getHeight()>=scroll(v).getHeight()-2,"ritual fills viewport height "+v.getHeight()+" / "+scroll(v).getHeight());
                    android.widget.TextView primaryButton=TempleRitualUiTest.firstAction(v);
                    check(primaryButton!=null&&primaryButton.isEnabled(),"initial step action visible "+ids[n]);
                    java.awt.Point lower=SwingUtilities.convertPoint(primaryButton,0,primaryButton.getHeight(),scroll(v));
                    check(lower.y<=scroll(v).getHeight()+2,"primary action visible without scrolling "+ids[n]+" "+lower.y+" / "+scroll(v).getHeight());
                    TempleRitualUiTest.capture(shell,"town-"+ids[n]+"-"+size[0]);
                    TempleIllustrationView art=TempleRitualUiTest.findType(v,TempleIllustrationView.class);
                    android.graphics.RectF bb=art.bubbleBounds();check(bb.width()>0&&bb.height()>0,"guide balloon rendered");
                    android.graphics.RectF prop=art.propBounds(),person=art.personBounds();
                    check(art.ritualArtReady()&&prop.width()>art.getWidth()*.22f&&prop.height()>art.getHeight()*.17f,"initial prop large and rendered "+ids[n]+" "+prop);
                    if(art.getWidth()>=520){
                        java.awt.Point button=SwingUtilities.convertPoint(primaryButton,primaryButton.getWidth()/2,primaryButton.getHeight()/2,art);
                        check(button.x>=art.getWidth()*.34f&&button.x<=art.getWidth()*.66f&&button.y>=person.bottom-art.getHeight()*.12f,"step controls centered on altar "+ids[n]+" "+button+" "+person);
                        check(bb.centerX()<art.getWidth()*.5f&&prop.centerX()>art.getWidth()*.5f,"left speech and right prop separated "+ids[n]);
                        check(person.centerX()>art.getWidth()*.29f&&prop.centerX()<art.getWidth()*.7f&&prop.centerX()-person.centerX()<art.getWidth()*.35f,"centered character-prop ensemble");
                    }
                    TownHudStatus hud=TempleRitualUiTest.findType(shell,TownHudStatus.class);
                    if(hud!=null&&hud.getVisibility()==View.VISIBLE&&hud.getWidth()>0){
                        java.awt.Point pos=SwingUtilities.convertPoint(art,Math.round(bb.left),Math.round(bb.top),shell);
                        java.awt.Rectangle balloon=new java.awt.Rectangle(pos.x,pos.y,Math.round(bb.width()),Math.round(bb.height()));
                        java.awt.Point hp=SwingUtilities.convertPoint(hud,0,0,shell);
                        java.awt.Rectangle hudBounds=new java.awt.Rectangle(hp.x,hp.y,hud.getWidth(),hud.getHeight());
                        check(!balloon.intersects(hudBounds),"guide balloon avoids HUD "+ids[n]+" "+size[0]+" "+balloon+" "+hudBounds);
                    }
                    if(n==5){
                        primaryButton.performClick();shell.doLayout();
                        android.widget.TextView card=TempleRitualUiTest.firstAction(v);
                        check(v.wizardStep().choices.length==3,"exactly three backs at each draw");
                        check(card.getHeight()>=105,"tarot tile enlarged "+size[0]+" "+card.getHeight());
                        java.awt.Point point=SwingUtilities.convertPoint(card,card.getWidth()/2,card.getHeight()/2,art);
                        if(art.getWidth()>=520)check(point.x>=art.getWidth()*.43f,"tarot cards on right "+point);
                                                TempleRitualUiTest.capture(shell,"town-tarot-backs-"+size[0]);
                        int before=v.wizardStep().index;long start=System.nanoTime();
                        card.performClick();card.performClick();check(v.cardMotionPhase()==1&&v.wizardStep().index==before,"native card click is locked during collection");
                        TempleRitualUiTest.waitFor(()->System.nanoTime()-start>=115_000_000L,900,"selection frame");
                        check(v.cardMotionPhase()==1,"chosen-card animation visible");TempleRitualUiTest.capture(shell,"town-tarot-collect-"+size[0]);
                        TempleRitualUiTest.waitFor(()->v.cardMotionPhase()==2,1800,"native new-group entrance");
                        shell.doLayout();TempleRitualUiTest.capture(shell,"town-tarot-arrive-"+size[0]);
                        TempleRitualUiTest.awaitCards(v);check(v.wizardStep().index==before+1,"exactly one actual group committed");
                        shell.doLayout();TempleRitualUiTest.capture(shell,"town-tarot-next-"+size[0]);
                    }
                    TempleRitualUiTest.completeLocal(v);shell.doLayout();
                    check(TempleRitualUiTest.has(v,"小龙的仪式结果"),"result modal "+ids[n]);
                    TempleRitualUiTest.capture(shell,"town-result-"+ids[n]+"-"+size[0]);
                    checkModalHeader(shell,v,ids[n]+" "+size[0]);
                    if(n==5){
                        TownHudStatus compact=hud(shell,false),details=hud(shell,true);check(compact!=null&&details!=null&&compact.isVisible(),"persistent HUD");
                        tap(compact,compact.getWidth()/2,compact.getHeight()/2);shell.doLayout();
                        check(details.isVisible(),"expanded HUD");checkModalHeader(shell,v,"expanded tarot "+size[0]);
                        TempleRitualUiTest.capture(shell,"town-result-tarot-expanded-"+size[0]);
                        tap(compact,compact.getWidth()/2,compact.getHeight()/2);shell.doLayout();
                        check(!details.isVisible(),"collapsed HUD");checkModalHeader(shell,v,"collapsed tarot "+size[0]);
                    }
                    if(n==2&&size[0]==380){
                        View bag=icon(shell,"打开背包");check(bag!=null,"backpack visible during result");
                        tap(bag,bag.getWidth()/2,bag.getHeight()/2);
                        shell=WindowManager.lastView;bag=icon(shell,"打开背包");check(bag!=null,"bag return icon");
                        tap(bag,bag.getWidth()/2,bag.getHeight()/2);
                        shell=WindowManager.lastView;check(TempleRitualUiTest.findType(shell,TempleView.class)==v,"exact ritual view restored");
                        check(TempleRitualUiTest.has(v,"小龙的仪式结果"),"open local result retained through bag visit");
                    }
                    TempleRitualUiTest.click(v,"关闭");
                }
                call(p,"showTemple");View narrow=WindowManager.lastView;narrow.setSize(285,520);narrow.doLayout();
                DistrictSceneView district=TempleRitualUiTest.findType(narrow,DistrictSceneView.class);
                int target=-1;for(int i=0;i<district.data.targets.length;i++)if("tarot".equals(district.data.targets[i].id))target=i;
                check(target>=0,"narrow tarot hotspot");float[] pt=district.point(target);tap(district,Math.round(pt[0]),Math.round(pt[1]));
                narrow=WindowManager.lastView;narrow.setSize(285,520);narrow.doLayout();TempleView tarot=TempleRitualUiTest.findType(narrow,TempleView.class);
                TempleRitualUiTest.completeLocal(tarot);narrow.doLayout();checkModalHeader(narrow,tarot,"narrow tarot");
                TownHudStatus compact=hud(narrow,false),details=hud(narrow,true);tap(compact,compact.getWidth()/2,compact.getHeight()/2);narrow.doLayout();
                check(details.isVisible(),"narrow HUD expands");android.widget.TextView close=checkModalHeader(narrow,tarot,"narrow expanded tarot");
                TempleRitualUiTest.capture(narrow,"town-result-tarot-expanded-285");
                tap(close,close.getWidth()/2,close.getHeight()/2);check(!TempleRitualUiTest.has(tarot,"小龙的仪式结果"),"actual close hit dismisses modal");
                System.out.println("PASS TempleTownEntry: all six actual district hotspot routes at 380x740, 800x550 and 1041x723; initial props and enlarged tarot, no gutters, real result modal.");
            }catch(Throwable ex){ex.printStackTrace();System.exit(1);}finally{if(p!=null)p.onDestroy();}
        });System.exit(0);
    }
}


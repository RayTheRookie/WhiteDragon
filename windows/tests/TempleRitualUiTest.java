package com.peachice.whitedragon;

import android.content.Context;
import android.view.View;
import android.widget.TextView;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Paths;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;

/** Real desktop view tree and modal interactions; transport is intentionally mocked. */
public final class TempleRitualUiTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static <T extends Component> T findType(Component v,Class<T> kind){
        if(kind.isInstance(v))return kind.cast(v);
        if(v instanceof Container)for(Component c:((Container)v).getComponents()){T t=findType(c,kind);if(t!=null)return t;}return null;
    }
    static TextView find(Component v,String s){
        if(v instanceof TextView&&((TextView)v).getText().toString().equals(s))return (TextView)v;
        if(v instanceof Container)for(Component c:((Container)v).getComponents()){TextView t=find(c,s);if(t!=null)return t;}return null;
    }
    static boolean has(Component v,String s){
        if(v instanceof TextView&&((TextView)v).getText().toString().contains(s))return true;
        if(v instanceof Container)for(Component c:((Container)v).getComponents())if(has(c,s))return true;return false;
    }
    static void click(View v,String s){TextView t=find(v,s);check(t!=null&&t.isEnabled(),"active control "+s);t.performClick();}
    static void layout(View v,int w){v.setSize(w,v.measureFor(w).height);v.doLayout();}
    static void capture(View v,String name)throws Exception{
        BufferedImage image=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();v.paint(g);g.dispose();
        Files.createDirectories(Paths.get("previews/temple-ritual"));
        ImageIO.write(image,"png",Paths.get("previews/temple-ritual",name+".png").toFile());
    }
    static TextView firstAction(TempleView v){
        TempleWizard.Step step=v.wizardStep();if(step.kind==TempleWizard.Kind.CHOICE){
            for(String choice:step.choices){TextView t=find(v,choice);if(t!=null&&t.isEnabled())return t;}
            throw new AssertionError("no active choice");
        }
        return find(v,step.action);
    }
    // Pump the native EDT while the real monotonic animation timer runs.
    static void waitFor(java.util.function.BooleanSupplier ready,int timeout,String message){
        if(ready.getAsBoolean())return;
        java.awt.SecondaryLoop loop=java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        long deadline=System.nanoTime()+timeout*1_000_000L;
        javax.swing.Timer poll=new javax.swing.Timer(10,e->{if(ready.getAsBoolean()||System.nanoTime()>=deadline)loop.exit();});
        poll.start();loop.enter();poll.stop();check(ready.getAsBoolean(),message);
    }
    static void awaitCards(TempleView v){waitFor(()->!v.cardMotionRunning(),2200,"card exchange finishes");}
    static void toRitual(TempleView v){
        for(int i=0;v.wizardStep().kind!=TempleWizard.Kind.RITUAL;i++){
            check(i<9,"finite wizard flow");TextView action=firstAction(v);check(action!=null&&action.isEnabled(),"reachable next step");
            action.performClick();awaitCards(v);v.doLayout();
        }
    }
    static void completeLocal(TempleView v){
        toRitual(v);String action=v.wizardStep().action;click(v,action);
        check(v.ritualRunning()&&v.wizardStep().kind==TempleWizard.Kind.RITUAL,"animation precedes calculation");
        check(find(v,"给小白龙看看")==null,"review not exposed before completion");
        v.finishPendingRitual();v.doLayout();
        check(v.wizardStep().kind==TempleWizard.Kind.RESULT&&!v.ritualRunning()&&has(v,"小龙的仪式结果"),"one result reveals");
    }
    public static void main(String[] args)throws Exception{
        List<ActivityResult> records=new ArrayList<>();AtomicInteger calls=new AtomicInteger();
        AtomicReference<JSONObject> payload=new AtomicReference<>();AtomicReference<TempleView> active=new AtomicReference<>();
        CountDownLatch reply=new CountDownLatch(1);ChatApi.Config cfg=new ChatApi.Config(ChatApi.OPENAI,"https://example.invalid/v1","mock","fake");
        SwingUtilities.invokeAndWait(()->{
            try{
                TempleView v=new TempleView(new Context(),()->cfg,records::add,(used,body)->{calls.incrementAndGet();payload.set(body);reply.countDown();return "单独文化解读样本。\\n"+"长篇解读内容需要滚动阅读。\\n".repeat(80);});
                active.set(v);
                for(int n=0;n<6;n++){
                    v.openSceneMode(n);int w=n%2==0?330:800;layout(v,w);TempleIllustrationView hero=findType(v,TempleIllustrationView.class);
                    check(hero!=null&&hero.getHeight()*2>=v.getHeight()&&hero.runtimeArtReady()&&hero.backdropReady(),"scene illustration primary "+n);
                    check(hero.getToolTipText()!=null&&!hero.getToolTipText().isEmpty(),"guide bubble prompt "+n);
                    capture(v,"wizard-intro-"+n+"-"+w);
                    if(n==2){android.widget.EditText year=findType(v,android.widget.EditText.class);check(year!=null,"editable birth date");year.setText("1800");click(v,v.wizardStep().action);check(v.wizardStep().kind==TempleWizard.Kind.DATE,"invalid date stays on date step");year.setText("2001");}
                    if(n==5){
                        firstAction(v).performClick();layout(v,w);
                        check(v.wizardStep().choices.length==3,"three actual backs before pick");capture(v,"wizard-card-backs-"+w);
                        TextView old=find(v,v.wizardStep().choices[1]),first=firstAction(v);first.performClick();
                                                int revision=v.wizardStep().index;old.performClick();check(v.cardMotionRunning()&&v.wizardStep().index==revision,"rapid repeat cannot advance");
                        capture(v,"tarot-out-start-"+w);
                        waitFor(()->v.cardMotionPhase()==2,1800,"new-group entrance");capture(v,"tarot-in-start-"+w);
                        firstAction(v).performClick();check(v.wizardStep().index==revision+1,"entrance protects new group");
                        awaitCards(v);capture(v,"tarot-in-complete-"+w);
                        old.performClick();check(!v.cardMotionRunning()&&v.wizardStep().index==revision+1,"stale card tile cannot choose next stage");
                        firstAction(v).performClick();check(v.cardMotionPhase()==1,"second pick starts motion");
                        // Resize while leaving and verify exactly one commitment.
                        layout(v, w<520?670:330);awaitCards(v);check(v.wizardStep().index==revision+2,"resize commits only selected card");
                        layout(v,w);firstAction(v).performClick();check(v.cardMotionPhase()==1&&v.wizardStep().kind==TempleWizard.Kind.CHOICE,"third card collects before reveal");
                        awaitCards(v);check(v.wizardStep().kind==TempleWizard.Kind.RITUAL,"third motion leads to existing reveal");
                    }
                    toRitual(v);layout(v,w);capture(v,"wizard-ready-"+n+"-"+w);
                    completeLocal(v);layout(v,w);capture(v,"wizard-result-"+n+"-"+w);
                    check(records.size()==n+1&&calls.get()==0,"one local record and no automatic API "+n);
                    click(v,"关闭");layout(v,w);click(v,"再看结果");layout(v,w);check(has(v,"小龙的仪式结果")&&records.size()==n+1,"reopen same result without duplicate");
                    click(v,"关闭");
                }
                v.openSceneMode(5);layout(v,670);firstAction(v).performClick();layout(v,670);
                firstAction(v).performClick();check(v.cardMotionRunning(),"pending choice before Back");
                click(v,"上一步");check(!v.cardMotionRunning()&&v.wizardStep().choices.length==1,"Back cancels pending uncommitted choice");
                firstAction(v).performClick();layout(v,670);firstAction(v).performClick();v.onDetachedFromWindow();check(!v.cardMotionRunning()&&v.wizardStep().choices.length==3,"detach cancels pending choice");
                v.onAttachedToWindow();v.openSceneMode(5);layout(v,670);firstAction(v).performClick();layout(v,670);firstAction(v).performClick();v.openSceneMode(0);check(!v.cardMotionRunning(),"leave cancels timer");
                v.openSceneMode(2);layout(v,330);completeLocal(v);layout(v,330);click(v,"给小白龙看看");check(!find(v,"给小白龙看看").isEnabled(),"duplicate review blocked");
            }catch(Exception ex){throw new RuntimeException(ex);}
        });
        check(reply.await(3,TimeUnit.SECONDS),"mock transport called");
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);AtomicReference<Boolean> ready=new AtomicReference<>(false);
        while(System.nanoTime()<deadline&&!ready.get()){SwingUtilities.invokeAndWait(()->ready.set(has(active.get(),"单独文化解读样本")));if(!ready.get())Thread.sleep(25);}
        check(ready.get()&&calls.get()==1,"separate API response displayed");
        JSONObject msg=new JSONObject(payload.get().getJSONArray("messages").getJSONObject(1).getString("content"));
        check("bazi".equals(msg.getString("method"))&&!msg.toString().contains("2000-01-01"),"raw date omitted");
        SwingUtilities.invokeAndWait(()->{
            TempleView v=active.get();layout(v,330);TextView close=find(v,"关闭");
            java.awt.Point at=SwingUtilities.convertPoint(close,0,0,v);
            check(at.y>=0&&at.y+close.getHeight()<=v.getHeight(),"fixed close remains visible");
            android.widget.ScrollView scroll=findType(v,android.widget.ScrollView.class);scroll.fullScroll(android.view.Gravity.BOTTOM);
            check(scroll.getScrollY()>0&&at.equals(SwingUtilities.convertPoint(close,0,0,v)),"long result scroll keeps close stable");
            check(records.size()==7,"AI interpretation never enters activity ledger");
            click(v,"关闭");click(v,"再来一次");layout(v,330);
            check(v.wizardStep().kind==TempleWizard.Kind.DATE&&find(v,"给小白龙看看")==null&&!has(v,"单独文化解读样本"),"retry invalidates old result");
            v.openSceneMode(1);layout(v,330);toRitual(v);click(v,v.wizardStep().action);
            check(v.ritualRunning(),"actual timer started");int before=records.size();v.openSceneMode(0);
            v.finishPendingRitual();check(records.size()==before&&!v.ritualRunning(),"stale ritual ticket cancelled");
            toRitual(v);click(v,v.wizardStep().action);
        });
        // Real asynchronous animation timer (not the direct helper path).
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);AtomicReference<Boolean> completed=new AtomicReference<>(false);
        while(System.nanoTime()<end&&!completed.get()){SwingUtilities.invokeAndWait(()->completed.set(active.get().wizardStep().kind==TempleWizard.Kind.RESULT));if(!completed.get())Thread.sleep(30);}
        check(completed.get()&&records.size()==8&&calls.get()==1,"actual timer completed once; cancelled prior ticket never emitted");
        System.out.println("PASS TempleRitualUi: six staged scene rituals, invalid input, actual animation timer, stale ticket cancellation, exact opt-in API and scrollable result.");
        System.exit(0);
    }
}

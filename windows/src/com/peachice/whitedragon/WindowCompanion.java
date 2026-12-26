package com.peachice.whitedragon;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.concurrent.*;
import java.util.function.*;

/** All controls and PetService callbacks run on Swing's EDT. */
final class WindowCompanion {
    private final Supplier<ChatApi.Config> load;
    private final BooleanSupplier available;
    private final Consumer<String> speech;
    private final Runnable start;
    interface MemoryVision {String describe(ChatApi.Config config,byte[] jpeg,BooleanSupplier allowed)throws Exception;}
    private final MemoryVision memoryVision;
    private final WindowFeed feed=new WindowFeed();
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->{
        Thread t=new Thread(r,"dragon-window-watch");t.setDaemon(true);return t;
    });
    private final WatchBudget budget;
    private JDialog picker;
    private JWindow badge;
    private JLabel status;
    private javax.swing.Timer timer;
    private WatchSession session;
    private volatile boolean closed;
    private ChatApi.Config cfg;
    private static final Color PLUM=new Color(0x684196);
    WindowCompanion(Supplier<ChatApi.Config> load,BooleanSupplier available,Consumer<String> speech,Runnable start,MemoryVision memoryVision){
        budget=new WatchBudget(android.content.SharedPreferences.get("window_watch_v1"),new java.util.Random(),System.currentTimeMillis());
        this.load=load;this.available=available;this.speech=speech;this.start=start;this.memoryVision=memoryVision;
    }
    boolean active(){return !closed&&session!=null;}
    private static boolean same(ChatApi.Config a,ChatApi.Config b){
        return a!=null&&b!=null&&a.provider==b.provider&&a.baseUrl.equals(b.baseUrl)&&a.model.equals(b.model)&&a.key.equals(b.key);
    }
    private static JLabel note(String text,Font f){
        JLabel l=new JLabel(text);l.setFont(f);l.setForeground(new Color(0x504462));return l;
    }
    private static void line(JPanel p,JComponent c,int y,int gap){
        GridBagConstraints a=new GridBagConstraints();a.gridy=y;a.gridx=0;a.weightx=1;a.fill=GridBagConstraints.HORIZONTAL;
        a.insets=new Insets(gap,0,0,0);p.add(c,a);
    }
    void open(){
        cfg=load.get();
        if(cfg==null){closed=true;worker.shutdownNow();speech.accept("先在设置里的 API 聊天工坊配置支持图片的模型哦。");return;}
        Font font=DesktopTray.menuFont().deriveFont(14f);
        picker=new JDialog((Frame)null,"小白龙 · 窗口陪看",false);
        picker.setAlwaysOnTop(true);picker.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        picker.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){stop();}});
        JPanel body=new JPanel(new GridBagLayout());body.setBorder(BorderFactory.createEmptyBorder(18,22,18,22));
        body.setBackground(new Color(0xFAF7FF));picker.setContentPane(body);
        line(body,note("选一个窗口，陪你看一会儿",font.deriveFont(Font.BOLD,19f)),0,0);
        JComboBox<String> list=new JComboBox<>(new String[]{"正在读取窗口列表…"});
        list.setFont(font);list.setEnabled(false);list.setPreferredSize(new Dimension(458,34));
        line(body,list,1,14);
        JPanel options=new JPanel(new FlowLayout(FlowLayout.LEFT,0,0));options.setOpaque(false);
        JSpinner limit=new JSpinner(new SpinnerNumberModel(budget.limit(),1,WatchBudget.MAX,1));
        limit.setFont(font);limit.setPreferredSize(new Dimension(82,30));
        options.add(note("过去 24 小时最多看  ",font));options.add(limit);
        JLabel used=note("  次    已看 "+budget.count()+" 次",font);options.add(used);
        line(body,options,2,12);
        String endpoint=ChatApi.endpoint(cfg).getHost();
        JLabel model=note("发送至 "+endpoint+"  ·  "+cfg.model,font.deriveFont(Font.BOLD,13f));
        model.setToolTipText(endpoint+" / "+cfg.model.replace('<','＜'));model.setPreferredSize(new Dimension(458,23));
        line(body,model,3,14);
        line(body,note("本次持续 24 小时。随机看，切走暂停，不补拍。",font),4,5);
        line(body,note("每张图都计次数。代码、聊天等可能发给模型，按 API 计费。",font),5,5);
        line(body,note("同一窗口切换标签也会入图，请避开隐私。原图不保存。",font),6,5);
        line(body,note("非敏感事件摘要纳入聊天记忆，后续发送至同一 API。",font),7,5);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));actions.setOpaque(false);
        JButton cancel=new JButton("取消"),go=new JButton("开始陪看");
        go.setEnabled(false);go.setForeground(PLUM);go.setFont(font.deriveFont(Font.BOLD));cancel.setFont(font);
        actions.add(cancel);actions.add(go);line(body,actions,8,18);cancel.addActionListener(e->stop());
        picker.getRootPane().registerKeyboardAction(e->stop(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        list.addActionListener(e->go.setEnabled(list.isEnabled()&&list.getSelectedIndex()>0));
        go.addActionListener(e->{
            int id=list.getSelectedIndex()-1;if(closed||id<0||!list.isEnabled())return;
            if(!same(cfg,load.get())){stop();speech.accept("模型配置变了，请重新选择陪看窗口。");return;}
            try{limit.commitEdit();}catch(java.text.ParseException ex){used.setText("  请输入 1～1440");return;}
            if(!budget.configure((Integer)limit.getValue())){used.setText("  无法保存上限");return;}
            String app=list.getItemAt(id+1).split("   [|]   ",2)[0];
            picker.dispose();picker=null;
            begin(id,app,font);
        });
        picker.pack();picker.setLocationRelativeTo(null);picker.setVisible(true);
        worker.execute(()->{
            try{
                String[] rows=feed.open();
                SwingUtilities.invokeLater(()->{
                    if(closed)return;
                    list.removeAllItems();list.addItem(rows.length==0?"暂时没有可用窗口，请打开应用后重试":"请选择具体窗口…");
                    for(String row:rows)list.addItem(row);
                    list.setEnabled(rows.length>0);list.setSelectedIndex(0);
                });
            }catch(Exception ex){endLater("读取窗口失败，请检查平台脚本和系统 PowerShell。");}
        });
    }
    private void begin(int id,String app,Font font){
        long wall=System.currentTimeMillis(),nano=System.nanoTime();
        WatchSession s=new WatchSession(id,budget,()->Math.max(System.currentTimeMillis(),wall+(System.nanoTime()-nano)/1000000),
            feed::query,(jpeg,ok)->{
                if(!same(cfg,load.get()))throw new IllegalStateException();
                return memoryVision.describe(cfg,jpeg,ok);
            });
        session=s;
        badge=new JWindow();badge.setFocusableWindowState(false);badge.setAutoRequestFocus(false);badge.setAlwaysOnTop(true);
        JPanel row=new JPanel(new BorderLayout(7,0));row.setBackground(new Color(0xF8F3FF));
        row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xCDBCDF)),BorderFactory.createEmptyBorder(4,10,4,5)));
        status=note("",font.deriveFont(13f));status.setPreferredSize(new Dimension(305,27));
        JButton off=new JButton("停止");off.setFont(font);off.setForeground(PLUM);off.addActionListener(e->stop());
        row.add(status,BorderLayout.CENTER);row.add(off,BorderLayout.EAST);badge.setContentPane(row);badge.pack();
        Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        badge.setLocation(screen.x+screen.width-badge.getWidth()-12,screen.y+12);
        String name=ChatApi.shorten(app,10);
        timer=new javax.swing.Timer(350,e->{
            if(closed)return;
            if(!s.live()){String msg=s.remaining()==0?"时间到啦，陪看结束～":s.status+"，已结束陪看。";stop();speech.accept(msg);return;}
            s.available=available.getAsBoolean();
            long sec=(s.remaining()+999)/1000;
            status.setText(String.format("%s  %02d:%02d:%02d  %d/%d  %s",name,sec/3600,sec/60%60,sec%60,budget.count(),budget.limit(),s.status));
        });
        status.setToolTipText("点停止可立即结束。重新选择窗口时可以修改次数，过去 24 小时的次数会保留。");
        timer.setInitialDelay(0);timer.start();badge.setVisible(true);start.run();
        worker.scheduleWithFixedDelay(()->{
            if(!s.live())return;
            try{
                String text=s.poll();
                if(text!=null)SwingUtilities.invokeLater(()->{
                    if(!closed&&s.live()&&available.getAsBoolean())speech.accept(text);
                });
            }catch(Exception ex){
                endLater(ex instanceof ChatApi.ApiFailure?"模型未能看图，请检查 API 和视觉支持。":"陪看中断，请检查窗口和模型连接。");
            }
        },1,2,TimeUnit.SECONDS);
    }
    private void endLater(String msg){
        SwingUtilities.invokeLater(()->{if(!closed){stop();speech.accept(msg);}});
    }
    void stop(){
        closed=true;
        if(session!=null)session.stop();
        if(timer!=null)timer.stop();
        worker.shutdownNow();feed.close();
        if(picker!=null)picker.dispose();
        if(badge!=null)badge.dispose();
        cfg=null;
    }
}

package com.peachice.whitedragon;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import com.peachice.whitedragon.desktop.WindowsDesktop;

public class DesktopMain {
    static PetService pet;
    static java.nio.channels.FileChannel singletonChannel;
    static java.nio.channels.FileLock singletonLock;
    static final WindowsDesktop desktop=new WindowsDesktop(Path.of(System.getProperty("dragon.home","."),"platform","WindowsDesktop.ps1"));
    private static DesktopTray tray;

    public static void main(String[] a){
        try{
            java.nio.file.Path folder=android.content.SharedPreferences.folder();
            java.nio.file.Files.createDirectories(folder);
            singletonChannel=java.nio.channels.FileChannel.open(folder.resolve("instance.lock"),java.nio.file.StandardOpenOption.CREATE,java.nio.file.StandardOpenOption.WRITE);
            singletonLock=singletonChannel.tryLock();
            if(singletonLock==null){
                JOptionPane.showMessageDialog(null,"小白龙已经在桌面上啦，请在系统托盘找它。");return;
            }
        }catch(Exception e){JOptionPane.showMessageDialog(null,"无法建立桌宠本地存储。");return;}
        System.setProperty("sun.java2d.uiScale.enabled","true");
        SwingUtilities.invokeLater(()->{
            try{
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                pet=new PetService();pet.onCreate();pet.onStartCommand(new android.content.Intent(pet,PetService.class),0,0);
                try{
                    if(SystemTray.isSupported()){
                        var img=javax.imageio.ImageIO.read(DesktopMain.class.getResourceAsStream("/assets/pet_icon.png"));
                        tray=DesktopTray.install(img,
                                ()->pet.onStartCommand(new android.content.Intent(pet,PetService.class).setAction(PetService.ACTION_RECALL),0,0),
                                ()->pet.showSettings(),
                                DesktopMain::stop);
                    }
                }catch(Exception trayError){
                    // Native tray failures must not make an already-visible pet unusable.
                    trayError.printStackTrace();
                }
            }catch(Exception e){e.printStackTrace();JOptionPane.showMessageDialog(null,"启动失败："+e);}
        });
    }
    private static void stop(){
        if(tray!=null){tray.close();tray=null;}
        if(pet!=null)pet.onDestroy();
        desktop.close();System.exit(0);
    }
}

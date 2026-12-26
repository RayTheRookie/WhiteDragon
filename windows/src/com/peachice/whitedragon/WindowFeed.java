package com.peachice.whitedragon;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

/** Private child process bound to a single picker. No paths, titles or keys in the protocol commands. */
final class WindowFeed implements AutoCloseable {
    private volatile Process process;
    private volatile boolean closed;
    private final BlockingQueue<String> replies=new ArrayBlockingQueue<>(3);
    String[] open()throws Exception{
        if(closed||System.getenv("SystemRoot")==null)throw new IOException();
        Path exe=Path.of(System.getenv("SystemRoot"),"System32","WindowsPowerShell","v1.0","powershell.exe");
        Path script=Path.of(System.getProperty("dragon.home","."),"platform","DragonWindow.ps1");
        Process child=new ProcessBuilder(exe.toString(),"-NoLogo","-NoProfile","-NonInteractive","-ExecutionPolicy","Bypass",
                "-File",script.toString(),"-OwnerPid",Long.toString(ProcessHandle.current().pid()))
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        process=child;
        if(closed){child.destroyForcibly();throw new IOException();}
        Thread reader=new Thread(()->{
            try(var r=new BufferedReader(new InputStreamReader(child.getInputStream(),StandardCharsets.US_ASCII))){
                String s;
                while((s=r.readLine())!=null){
                    if(s.length()>700000||!replies.offer(s)){child.destroyForcibly();break;}
                }
            }catch(IOException ignored){}finally{replies.offer("END");}
        },"window-feed-input");
        reader.setDaemon(true);reader.start();
        String line=read(16);
        if(!line.startsWith("LIST "))throw new IOException();
        if(line.length()==5)return new String[0];
        String[] items=line.substring(5).split(",");
        for(int i=0;i<items.length;i++){
            String label=new String(Base64.getDecoder().decode(items[i]),StandardCharsets.UTF_8);
            // Keep window titles plain text, even if the target tries to inject Swing HTML.
            items[i]=label.replace('<','＜').replaceAll("[\\p{Cntrl}\\p{Cf}]"," ");
        }
        return items;
    }
    private String read(int seconds)throws Exception{
        String line=replies.poll(seconds,TimeUnit.SECONDS);
        if(closed||line==null||line.equals("END"))throw new IOException();
        return line;
    }
    String query(int id,boolean grab)throws Exception{
        if(closed||id<0||id>255)throw new IOException();
        OutputStream output=process.getOutputStream();
        output.write(((grab?"frame ":"state ")+id+"\n").getBytes(StandardCharsets.US_ASCII));
        output.flush();return read(6);
    }
    @Override public void close(){
        closed=true;Process p=process;if(p!=null)p.destroyForcibly();
        replies.clear();replies.offer("END");
    }
}

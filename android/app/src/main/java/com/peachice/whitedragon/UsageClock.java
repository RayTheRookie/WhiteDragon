package com.peachice.whitedragon;
import java.util.HashSet;
/** Pure accumulator for only the target application's transient activity state. */
final class UsageClock {
 private final HashSet<String> resumed=new HashSet<>();
 private long cursor,end,total;
 void reset(){resumed.clear();cursor=end=total=0;}
 void begin(long start,long finish){cursor=start;end=finish;total=0;}
 void event(int type,String clazz,long at){
  at=Math.max(cursor,Math.min(end,at));if(!resumed.isEmpty())total+=at-cursor;cursor=at;
  String key=clazz==null?"":clazz;
  if(type==1)resumed.add(key);else if(type==2||type==23)resumed.remove(key);
 }
 long finish(){if(!resumed.isEmpty())total+=end-cursor;cursor=end;return total;}
}

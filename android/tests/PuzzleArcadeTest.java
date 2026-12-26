package com.peachice.whitedragon;
public class PuzzleArcadeTest{
 public static void main(String[]args){
 int swaps=0;
 for(int s=0;s<200;s++){
  PuzzleArcadeEngine m=new PuzzleArcadeEngine(10,s);
  while(!m.finished){
   if(m.matches()!=0||!m.hasSwap())throw new AssertionError("dead/matched");
   boolean ok=false;outer:for(int y=0;y<7;y++)for(int x=0;x<7;x++)for(int[]d:new int[][]{{1,0},{0,1}})if(m.swap(x,y,x+d[0],y+d[1])){ok=true;break outer;}
   if(!ok)throw new AssertionError("no move");swaps++;
  }
  if(m.actions!=30||m.score<90)throw new AssertionError("scoring");
  PuzzleArcadeEngine t=new PuzzleArcadeEngine(11,s);
  for(PuzzleArcadeEngine.Tile p:t.solution)if(!t.take(p)||t.tray.size()>2)throw new AssertionError("impossible seed "+s);
  if(!t.won||!t.finished||t.score!=66||t.remaining()!=0)throw new AssertionError("win");
 }
 System.out.println("PuzzleArcadeTest: 200 match-three rounds / "+swaps+" swaps, 200 solvable tile layouts");
 }
}

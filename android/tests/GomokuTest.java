package com.peachice.whitedragon;

public final class GomokuTest {
 static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
 private static void place(GomokuEngine g,int br,int bc,int wr,int wc){
  check(g.play(br,bc,GomokuEngine.BLACK),"black valid");check(g.play(wr,wc,GomokuEngine.WHITE),"white valid");
 }
 static void win(int dr,int dc){
  GomokuEngine g=new GomokuEngine(1);int r=dr>0?3:7,c=dc<0?10:3;
  for(int i=0;i<4;i++)place(g,r+i*dr,c+i*dc,0,i*2);
  check(g.wouldWin(r+4*dr,c+4*dc,GomokuEngine.BLACK),"win prediction");
  check(g.human(r+4*dr,c+4*dc)&&g.result==GomokuEngine.BLACK,"five anywhere");
  check(g.finished()&&g.winStart>=0&&g.winEnd>=0,"winning line available");
  check(!g.human(14,14)&&!g.aiMove(),"finished locked");
 }
 public static void main(String[] args){
  GomokuEngine g=new GomokuEngine(42);
  check(g.turn==GomokuEngine.BLACK&&!g.aiMove(),"black first");
  check(g.difficulty==GomokuEngine.EASY&&g.setDifficulty(GomokuEngine.NORMAL),"easy default, selectable normal");
  check(!g.setDifficulty(-1)&&!g.setDifficulty(3),"invalid mode");
  check(!g.human(-1,0)&&!g.human(15,0)&&!g.play(2,2,GomokuEngine.WHITE),"bounds and side");
  check(g.human(7,7)&&g.humanMoves==1&&g.turn==GomokuEngine.WHITE,"human placement");
  check(!g.human(7,8)&&!g.play(7,7,GomokuEngine.WHITE),"turn and duplicate");
  check(!g.setDifficulty(GomokuEngine.HARD),"difficulty locked mid-round");
  check(g.aiMove()&&g.turn==GomokuEngine.BLACK&&g.moves==2&&g.humanMoves==1,"AI legal");
  g.reset();check(g.moves==0&&g.humanMoves==0&&g.last==-1&&g.at(7,7)==0&&g.turn==1&&g.difficulty==GomokuEngine.NORMAL,"restart fresh, preserve selected difficulty");
  win(0,1);win(1,0);win(1,1);win(1,-1);
  GomokuEngine gap=new GomokuEngine(2);
  for(int i=0;i<4;i++)place(gap,7,3+i+(i>=2?1:0),0,i*2);
  check(!gap.finished(),"gapped four not win");check(gap.human(7,5)&&gap.result==1,"filling gap wins");
  GomokuEngine over=new GomokuEngine(2);
  for(int i=0;i<5;i++)place(over,7,3+i+(i>=3?1:0),0,i*2);
  check(!over.finished(),"five separated not win");check(over.human(7,6)&&over.result==1,"six wins");
  GomokuEngine ai=new GomokuEngine(3);ai.setDifficulty(GomokuEngine.HARD);
  for(int i=0;i<4;i++)place(ai,0,i*2,7,i+4);
  check(ai.human(14,14),"AI turn");
  int chosen=ai.chooseAiMove();
  check(ai.wouldWin(chosen/15,chosen%15,GomokuEngine.WHITE),"AI takes immediate win");
  check(ai.aiMove()&&ai.result==GomokuEngine.WHITE,"AI completes win");
  GomokuEngine defense=new GomokuEngine(4);defense.setDifficulty(GomokuEngine.HARD);
  // Black open end at (8,7); other end (8,2) is occupied by white.
  place(defense,8,3,8,2);place(defense,8,4,0,1);place(defense,8,5,0,3);
  check(defense.human(8,6),"black threat");
  check(defense.chooseAiMove()==8*15+7,"AI blocks single threat");
  check(defense.aiMove()&&defense.at(8,7)==GomokuEngine.WHITE,"block placed");
  int easyBlocks=0,easyMisses=0,normalBlocks=0;
  for(int i=0;i<100;i++){
   long seed=9871234L+i*49999L;
   for(int level=GomokuEngine.EASY;level<=GomokuEngine.HARD;level++){
    GomokuEngine q=new GomokuEngine(seed);check(q.setDifficulty(level),"select");
    place(q,8,3,8,2);place(q,8,4,0,1);place(q,8,5,0,3);check(q.human(8,6),"threat ready");
    int m=q.chooseAiMove();check(q.empty(m/15,m%15),"difficulty legal decision");
    if(level==GomokuEngine.EASY){if(m==8*15+7)easyBlocks++;else{easyMisses++;check(q.play(m/15,m%15,GomokuEngine.WHITE)&&q.human(8,7)&&q.result==GomokuEngine.BLACK,"easy allows win on missed threat");}}
    else if(level==GomokuEngine.NORMAL){check(m==8*15+7,"normal blocks");normalBlocks++;}
    else check(m==8*15+7,"hard blocks");
   }
  }
  check(easyMisses>=30&&easyBlocks>=15&&normalBlocks==100,"clear difficulty difference");
  for(int level=0;level<=2;level++){
   GomokuEngine q=new GomokuEngine(42);q.setDifficulty(level);
   for(int i=0;i<4;i++)place(q,0,i*2,7,i+4);
   check(q.human(14,14)&&q.aiMove()&&q.result==GomokuEngine.WHITE,"all levels take immediate win");
   check(q.setDifficulty(GomokuEngine.EASY),"level can change after game");q.reset();
   check(q.difficulty==GomokuEngine.EASY&&q.moves==0,"new round selected level");
  }
  System.out.println("Easy threat fixture: "+easyBlocks+" blocks, "+easyMisses+" playable openings; normal blocks "+normalBlocks+"/100.");
  GomokuEngine draw=new GomokuEngine(11);
  int[][] black=new int[113][2],white=new int[112][2];int b=0,w=0;
  // 2-black/2-white periodic arrangement prevents five in all four directions.
  for(int r=0;r<15;r++)for(int c=0;c<15;c++){
   boolean x=((r+2*c)%4)<2;
   if(x){black[b][0]=r;black[b++][1]=c;}else{white[w][0]=r;white[w++][1]=c;}
  }
  check(b==113&&w==112,"draw pattern balance");
  for(int i=0;i<112;i++)place(draw,black[i][0],black[i][1],white[i][0],white[i][1]);
  check(draw.human(black[112][0],black[112][1])&&draw.result==GomokuEngine.DRAW&&draw.moves==225,"full board draw");
  // AI always selects a legal empty point and never touches board while choosing.
  java.util.Random rng=new java.util.Random(9);
  for(int run=0;run<12;run++){
   GomokuEngine test=new GomokuEngine(run);test.setDifficulty(run%3);
   while(!test.finished()){
    int point=rng.nextInt(225);if(!test.human(point/15,point%15))continue;
    if(test.finished())break;
    int before=test.moves;int decision=test.chooseAiMove();
    check(test.empty(decision/15,decision%15)&&test.moves==before,"tactical think no board mutation");
    check(test.aiMove(),"legal AI move");
   }
  }
  System.out.println("PASS: Gomoku black first, turns/bounds/duplicate, horizontal/vertical/diagonal/overline, gapped lines, AI win/block, restart, draw, legal AI fuzz across 3 difficulties.");
 }
}

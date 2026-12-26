package com.peachice.whitedragon;

import java.util.Arrays;
import java.util.Random;

/** Offline freestyle Gomoku (15 intersections per side, any line of >=5 wins). */
final class GomokuEngine {
    static final int SIZE=15, EMPTY=0, BLACK=1, WHITE=2, DRAW=3;
    static final int EASY=0,NORMAL=1,HARD=2;
    private static final int[][] DIR={{1,0},{0,1},{1,1},{1,-1}};
    private final int[] board=new int[SIZE*SIZE];
    private final Random random;
    int difficulty=EASY;
    int turn=BLACK,result=EMPTY,moves=0,humanMoves=0,last=-1,winStart=-1,winEnd=-1;

    GomokuEngine(long seed){random=new Random(seed);}
    static boolean valid(int row,int col){return row>=0&&row<SIZE&&col>=0&&col<SIZE;}
    int at(int row,int col){return valid(row,col)?board[row*SIZE+col]:-1;}
    boolean empty(int row,int col){return valid(row,col)&&at(row,col)==EMPTY;}
    boolean finished(){return result!=EMPTY;}
    // Difficulty cannot change in the middle of an ongoing round.
    boolean setDifficulty(int value){
        if(value<EASY||value>HARD||moves>0&&!finished())return false;
        difficulty=value;return true;
    }
    void reset(){Arrays.fill(board,EMPTY);turn=BLACK;result=EMPTY;moves=humanMoves=0;last=winStart=winEnd=-1;}
    boolean human(int row,int col){return play(row,col,BLACK);}
    boolean aiMove(){int index=chooseAiMove();return index>=0&&play(index/SIZE,index%SIZE,WHITE);}

    /** Public-to-package contract deliberately rejects out-of-turn or duplicate placement. */
    boolean play(int row,int col,int stone){
        if(finished()||stone!=turn||!empty(row,col))return false;
        board[row*SIZE+col]=stone;last=row*SIZE+col;moves++;
        if(stone==BLACK)humanMoves++;
        for(int[] d:DIR){
            int left=count(row,col,-d[0],-d[1],stone),right=count(row,col,d[0],d[1],stone);
            if(left+right+1>=5){
                result=stone;winStart=(row-left*d[0])*SIZE+col-left*d[1];
                winEnd=(row+right*d[0])*SIZE+col+right*d[1];return true;
            }
        }
        if(moves==board.length){result=DRAW;return true;}
        turn=stone==BLACK?WHITE:BLACK;return true;
    }
    private int count(int row,int col,int dr,int dc,int stone){
        int n=0;
        for(int r=row+dr,c=col+dc;valid(r,c)&&at(r,c)==stone;r+=dr,c+=dc)n++;
        return n;
    }
    boolean wouldWin(int row,int col,int stone){
        if(!empty(row,col)||(stone!=BLACK&&stone!=WHITE))return false;
        for(int[] d:DIR)if(count(row,col,d[0],d[1],stone)+count(row,col,-d[0],-d[1],stone)+1>=5)return true;
        return false;
    }

    private int immediate(int stone){
        for(int r=0;r<SIZE;r++)for(int c=0;c<SIZE;c++)if(wouldWin(r,c,stone))return r*SIZE+c;
        return -1;
    }
    int chooseAiMove(){
        if(finished()||turn!=WHITE)return -1;
        // Taking a winning move teaches the basic rule in every mode.
        int win=immediate(WHITE);if(win>=0)return win;
        int block=immediate(BLACK);
        // Friendly mode intentionally doesn't see every threat. Normal/hard never
        // miss a visible one-move threat when a blocking move exists.
        if(block>=0&&(difficulty!=EASY||random.nextInt(100)<38))return block;
        int best=-1;
        long bestValue=Long.MIN_VALUE;
        int[] candidates=new int[10];long[] rankings=new long[10];int count=0;
        for(int r=0;r<SIZE;r++)for(int c=0;c<SIZE;c++){
            if(!empty(r,c)||!nearStone(r,c))continue;
            long center=(14-Math.abs(r-7)-Math.abs(c-7));
            long value;
            if(difficulty==HARD){
                long own=potential(r,c,WHITE),opponent=potential(r,c,BLACK);
                value=own*11+opponent*10+center*4L+random.nextInt(12);
            }else if(difficulty==NORMAL){
                value=simplePotential(r,c,WHITE)*11L+simplePotential(r,c,BLACK)*8L+center*3+random.nextInt(25);
            }else{
                // Broad local preference only; randomly choose among ten good moves.
                int own=0,foe=0;
                for(int dr=-1;dr<=1;dr++)for(int dc=-1;dc<=1;dc++)if(dr!=0||dc!=0){
                    int cell=at(r+dr,c+dc);if(cell==WHITE)own++;else if(cell==BLACK)foe++;
                }
                value=own*7L+foe*3L+center+random.nextInt(18);
                int n=0;while(n<count&&rankings[n]>=value)n++;
                if(n<candidates.length){
                    for(int j=Math.min(count,candidates.length-1);j>n;j--){
                        rankings[j]=rankings[j-1];candidates[j]=candidates[j-1];
                    }
                    rankings[n]=value;candidates[n]=r*SIZE+c;if(count<candidates.length)count++;
                }
            }
            if(value>bestValue){bestValue=value;best=r*SIZE+c;}
        }
        if(difficulty==EASY&&count>0)return candidates[random.nextInt(count)];
        if(best>=0)return best;
        if(empty(7,7))return 7*SIZE+7;
        for(int i=0;i<board.length;i++)if(board[i]==EMPTY)return i;
        return -1;
    }
    private int simplePotential(int row,int col,int stone){
        int total=0;
        for(int[] d:DIR){
            int dr=d[0],dc=d[1];
            int a=count(row,col,-dr,-dc,stone),b=count(row,col,dr,dc,stone),length=a+b+1;
            int opens=(empty(row-(a+1)*dr,col-(a+1)*dc)?1:0)+(empty(row+(b+1)*dr,col+(b+1)*dc)?1:0);
            if(opens==0)continue;
            if(length==4)total+=opens==2?240:90;
            else if(length==3)total+=opens==2?36:12;
            else if(length==2)total+=opens==2?8:3;
            else total+=opens;
        }
        return total;
    }
    private boolean nearStone(int row,int col){
        if(moves==0)return true;
        for(int dr=-2;dr<=2;dr++)for(int dc=-2;dc<=2;dc++)if(valid(row+dr,col+dc)&&at(row+dr,col+dc)>0)return true;
        return false;
    }
    private long potential(int row,int col,int stone){
        long total=0;int threeLines=0,fourLines=0;
        for(int[] d:DIR){
            int dr=d[0],dc=d[1];
            int a=count(row,col,-dr,-dc,stone),b=count(row,col,dr,dc,stone),length=a+b+1;
            int opens=(empty(row-(a+1)*dr,col-(a+1)*dc)?1:0)+(empty(row+(b+1)*dr,col+(b+1)*dc)?1:0);
            long value=0;
            if(length>=5)value=1000000;
            else if(length==4&&opens==2)value=32000;
            else if(length==4&&opens==1)value=7000;
            else if(length==3&&opens==2)value=3500;
            else if(length==3&&opens==1)value=320;
            else if(length==2&&opens==2)value=140;
            else if(length==2&&opens==1)value=35;
            else if(length==1)value=opens*3;
            // Every possible five-cell window through this candidate, even with gaps.
            for(int start=-4;start<=0;start++){
                int own=1,holes=0;boolean blocked=false;
                for(int k=start;k<start+5;k++)if(k!=0){
                    int q=at(row+k*dr,col+k*dc);
                    if(q==stone)own++;
                    else if(q==EMPTY)holes++;
                    else{blocked=true;break;}
                }
                if(!blocked){
                    if(own==4&&holes==1)value=Math.max(value,4800);
                    else if(own==3&&holes==2)value=Math.max(value,260);
                    else if(own==2&&holes==3)value=Math.max(value,30);
                }
            }
            if(value>=4800)fourLines++;
            else if(value>=3500)threeLines++;
            total+=value;
        }
        if(fourLines>=2)total+=50000;
        else if(threeLines>=2)total+=12000;
        return total;
    }
}

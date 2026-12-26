package com.peachice.whitedragon;

import java.util.*;

/** Deterministic seeded puzzle rules, independent of Android and rendering. */
final class PuzzleArcadeEngine {
    static final int N=7,TYPES=4;
    final Random random;
    final int[][] board = new int[N][N];
    int score, actions, moves=30, combos, lastCount;
    boolean finished, won;
    final ArrayList<Tile> tiles = new ArrayList<>();
    final ArrayList<Integer> tray = new ArrayList<>();
    final ArrayList<Tile> solution=new ArrayList<>();
    final int mode;
    // Read-only presentation snapshots: no RNG or rule changes.
    static final class ClearFrame {
        final int[][] tiles; final boolean[][] marked;
        ClearFrame(int[][] board, boolean[][] marks){
            tiles=new int[N][N]; marked=new boolean[N][N];
            for(int y=0;y<N;y++){System.arraycopy(board[y],0,tiles[y],0,N);System.arraycopy(marks[y],0,marked[y],0,N);}
        }
    }
    final ArrayList<ClearFrame> clearFrames=new ArrayList<>();
    int[][] beforeSwap;
    int[] trayBeforeClear=new int[0];
    static int[][] copyBoard(int[][] src){
        int[][] result=new int[N][N];for(int i=0;i<N;i++)System.arraycopy(src[i],0,result[i],0,N);return result;
    }
    static final class Tile {
        final int x,y,layer;
        int kind;
        boolean removed;
        Tile(int x,int y,int l){this.x=x;this.y=y;layer=l;}
    }
    PuzzleArcadeEngine(int mode,long seed){this.mode=mode;random=new Random(seed);if(mode==10)fillNew();else makeTiles();}
    void fillNew(){
        do{
            for(int y=0;y<N;y++)for(int x=0;x<N;x++){
                int k;
                do{k=random.nextInt(TYPES);}while((x>=2&&board[y][x-1]==k&&board[y][x-2]==k)||(y>=2&&board[y-1][x]==k&&board[y-2][x]==k));
                board[y][x]=k;
            }
        }while(!hasSwap());
    }
    private void exchange(int x,int y,int u,int v){int t=board[y][x];board[y][x]=board[v][u];board[v][u]=t;}
    private boolean inside(int x,int y){return x>=0&&y>=0&&x<N&&y<N;}
    boolean swap(int x,int y,int u,int v){
        if(finished||!inside(x,y)||!inside(u,v)||Math.abs(u-x)+Math.abs(v-y)!=1)return false;
        clearFrames.clear();beforeSwap=copyBoard(board);
        exchange(x,y,u,v);
        if(matches()==0){exchange(x,y,u,v);return false;}
        actions++;moves--;lastCount=0;combos=0;
        while(true){boolean[][] marked=marked();int count=0;
            for(int j=0;j<N;j++)for(int i=0;i<N;i++)if(marked[j][i])count++;
            if(count==0)break;
            clearFrames.add(new ClearFrame(board,marked));
            combos++;lastCount+=count;score+=count*combos;
            for(int i=0;i<N;i++){
                int bottom=N-1;
                for(int j=N-1;j>=0;j--)if(!marked[j][i])board[bottom--][i]=board[j][i];
                while(bottom>=0)board[bottom--][i]=random.nextInt(TYPES);
            }
        }
        if(moves<=0){finished=true;won=true;}else if(!hasSwap())fillNew();
        return true;
    }
    boolean[][] marked(){
        boolean[][] m=new boolean[N][N];
        for(int y=0;y<N;y++)for(int x=0;x<N-2;x++)if(board[y][x]==board[y][x+1]&&board[y][x]==board[y][x+2])m[y][x]=m[y][x+1]=m[y][x+2]=true;
        for(int x=0;x<N;x++)for(int y=0;y<N-2;y++)if(board[y][x]==board[y+1][x]&&board[y][x]==board[y+2][x])m[y][x]=m[y+1][x]=m[y+2][x]=true;
        return m;
    }
    int matches(){int count=0;for(boolean[] row:marked())for(boolean b:row)if(b)count++;return count;}
    boolean hasSwap(){
        for(int y=0;y<N;y++)for(int x=0;x<N;x++)for(int[] d:new int[][]{{1,0},{0,1}}){
            int u=x+d[0],v=y+d[1];if(!inside(u,v))continue;
            if(board[y][x]==board[v][u])continue;
            exchange(x,y,u,v);boolean ok=matches()>0;exchange(x,y,u,v);if(ok)return true;
        }return false;
    }
    private void makeTiles(){
        // Actual exposed-order solution: assign kinds in triples to a randomized topological removal order.
        for(int l=0;l<3;l++){
            ArrayList<Tile> candidates=new ArrayList<>();
            int n=6-l;
            for(int y=0;y<n;y++)for(int x=0;x<n;x++)candidates.add(new Tile(48+x*44+l*22,153+y*44+l*22,l));
            Collections.shuffle(candidates,random);
            int count=l==0?36:l==1?18:12;
            tiles.addAll(candidates.subList(0,count));
        }
        while(solution.size()<tiles.size()){
            ArrayList<Tile> available=new ArrayList<>();
            for(Tile t:tiles)if(open(t))available.add(t);
            Tile t=available.get(random.nextInt(available.size()));t.removed=true;solution.add(t);
        }
        int kind=0;
        for(int i=0;i<solution.size();i++){
            if(i%3==0)kind=random.nextInt(TYPES);
            Tile t=solution.get(i);t.kind=kind;t.removed=false;
        }
    }
    boolean open(Tile t){
        if(t.removed)return false;
        for(Tile u:tiles)if(!u.removed&&u.layer>t.layer&&Math.abs(u.x-t.x)<42&&Math.abs(u.y-t.y)<42)return false;
        return true;
    }
    boolean take(Tile t){
        if(finished||t==null||!open(t))return false;
        t.removed=true;actions++;tray.add(t.kind);lastCount=0;
        trayBeforeClear=new int[tray.size()];for(int i=0;i<tray.size();i++)trayBeforeClear[i]=tray.get(i);
        int number=0;for(int k:tray)if(k==t.kind)number++;
        if(number==3){for(Iterator<Integer> i=tray.iterator();i.hasNext();)if(i.next()==t.kind)i.remove();score+=3;lastCount=3;}
        if(remaining()==0&&tray.isEmpty()){finished=true;won=true;}
        else if(tray.size()>=5){finished=true;won=false;}
        return true;
    }
    int remaining(){int n=0;for(Tile t:tiles)if(!t.removed)n++;return n;}
    Tile hit(float x,float y){
        for(int i=tiles.size()-1;i>=0;i--){Tile t=tiles.get(i);if(!t.removed&&x>=t.x&&x<t.x+42&&y>=t.y&&y<t.y+42)return t;}return null;
    }
}

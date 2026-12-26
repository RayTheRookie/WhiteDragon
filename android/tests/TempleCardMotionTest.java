package com.peachice.whitedragon;

import java.util.Random;

public final class TempleCardMotionTest {
    static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    static TempleWizard wizard(){TempleWizard w=new TempleWizard(5,new Random(41411));check(w.choose(0,w.step().revision),"shuffle");return w;}
    public static void main(String[] args){
        int combinations=0;
        for(int a=0;a<3;a++)for(int b=0;b<3;b++)for(int c=0;c<3;c++){
            TempleWizard w=wizard();TempleCardMotion m=new TempleCardMotion();int[] picks={a,b,c};
            for(int i=0;i<3;i++){
                long ticket=m.begin(w,picks[i]);check(ticket>=0&&m.outgoing(),"begin one choice");
                check(w.selectedCards().length==i+1&&w.selectedCards()[i]==3*i+picks[i],"actual grouped selection");
                check(m.begin(w,0)<0,"rapid taps cannot consume next spread");
                check(!m.swap(ticket,w,.3f),"outgoing anim remains");
                check(m.swap(ticket,w,TempleCardMotion.SWAP)&&!m.swap(ticket,w,1),"exactly one swap");
                check(m.finish(ticket,w)&&!m.finish(ticket,w),"exactly one finish");
                check(!m.valid(ticket,w),"late frame rejected");
            }
            check(w.step().kind==TempleWizard.Kind.RITUAL,"third collection precedes reveal");
            long ritual=w.beginRitual();check(w.finishRitual(ritual)!=null&&w.finishRitual(ritual)==null,"one real result");
            combinations++;
        }
        TempleWizard w=wizard();TempleCardMotion m=new TempleCardMotion();long old=m.begin(w,1);
        m.cancel();check(w.selectedCards().length==1&&!m.valid(old,w),"rotation/detach keeps accepted choice but invalidates old animation");
        long next=m.begin(w,2);check(next>=0&&!m.swap(old,w,1)&&!m.finish(old,w),"stale callback cannot act on new stage");
        m.cancel();check(w.back()&&w.selectedCards().length==1,"back after cancel undoes only latest choice");
        check(m.begin(w,0)>=0&&w.selectedCards()[1]==3,"redo stays in same grouped deck");m.cancel();
        TempleWizard another=wizard();check(!m.valid(old,another),"page replacement rejects old ticket");
        TempleCardMotion.Frame lifted=TempleCardMotion.outgoing(.20f,1,1),other=TempleCardMotion.outgoing(.20f,0,1);
        check(lifted.scale>1.1f&&lifted.y<-15&&lifted.elevation>8&&other.scale<=1,"visibly distinct chosen lift");
        for(int i=0;i<3;i++){
            check(TempleCardMotion.outgoing(TempleCardMotion.SWAP,i,1).alpha<=.001f,"old spread fully retracts");
            check(TempleCardMotion.incoming(TempleCardMotion.SWAP,i).alpha==0,"new backs enter from zero");
            TempleCardMotion.Frame f=TempleCardMotion.incoming(1,i);check(f.alpha==1&&f.scale==1&&f.x==0&&f.y==0,"new cards exact final geometry");
        }
        System.out.println("PASS TempleCardMotion: "+combinations+" three-round journeys, rapid presses, swap once, resize/detach/back, actual result once, visible lift/retract/entry");
    }
}
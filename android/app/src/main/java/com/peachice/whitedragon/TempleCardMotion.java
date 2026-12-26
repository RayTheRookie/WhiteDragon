package com.peachice.whitedragon;

/** One accepted wizard choice, one visual swap. No RNG or result submission here. */
final class TempleCardMotion {
    static final long DURATION_MS=680;
    static final float SWAP=.56f;
    private long generation;
    private TempleWizard owner;
    private boolean active,swapped;
    private int chosen=-1;
    long begin(TempleWizard wizard,int option){
        if(active||wizard==null)return -1;
        TempleWizard.Step step=wizard.step();
        if(step.kind!=TempleWizard.Kind.CHOICE||!"tarot".equals(step.animation)||step.choices.length!=3||!wizard.choose(option,step.revision))return -1;
        owner=wizard;active=true;swapped=false;chosen=option;return ++generation;
    }
    boolean active(){return active;}
    boolean outgoing(){return active&&!swapped;}
    int chosen(){return chosen;}
    boolean valid(long ticket,TempleWizard wizard){return active&&ticket==generation&&owner==wizard;}
    boolean swap(long ticket,TempleWizard wizard,float progress){
        if(!valid(ticket,wizard)||swapped||progress<SWAP)return false;swapped=true;return true;
    }
    boolean finish(long ticket,TempleWizard wizard){
        if(!valid(ticket,wizard))return false;cancel();return true;
    }
    void cancel(){generation++;active=swapped=false;owner=null;chosen=-1;}
    static final class Frame {
        final float alpha,scale,x,y,rotation,elevation;
        Frame(float a,float s,float x,float y,float r,float z){alpha=a;scale=s;this.x=x;this.y=y;rotation=r;elevation=z;}
    }
    private static float clamp(float p){return Math.max(0,Math.min(1,p));}
    private static float ease(float p){p=clamp(p);return p*p*(3-2*p);}
    /** x/y/elevation in dp; selected card plucks forward before the spread collects. */
    static Frame outgoing(float progress,int index,int selected){
        float t=clamp(progress/SWAP);
        if(index==selected){
            if(t<.43f){float f=ease(t/.43f);return new Frame(1,1+.15f*f,0,-24*f,0,14*f);}
            float f=ease((t-.43f)/.57f);return new Frame(1-f,1.15f-.77f*f,(1-index)*28*f,-24-48*f,4*(index-1)*f,14*(1-f));
        }
        float f=ease((t-.21f)/.79f);return new Frame(1-f,1-.42f*f,(1-index)*22*f,-34*f,7*(index-1)*f,0);
    }
    static Frame incoming(float progress,int index){
        float t=clamp((progress-SWAP)/(1-SWAP)),wait=.10f*index;
        float f=ease((t-wait)/(1-wait));return new Frame(f,.74f+.26f*f,(1-index)*16*(1-f),-28*(1-f),4*(index-1)*(1-f),0);
    }
}
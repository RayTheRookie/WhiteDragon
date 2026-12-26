package com.peachice.whitedragon;

/** Pure deterministic motion filter, on-demand sensor readings only. */
final class TiltModel {
    float gx,gy,vx,vy;
    private boolean seeded;
    private float deviceX,deviceY; private int rotation;
    static float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    void reset(){gx=gy=vx=vy=deviceX=deviceY=0;seeded=false;}
    void setRotation(int value){
        int next=value&3;
        if(next!=rotation){rotation=next;vx=vy=0;}
        // Filter in the fixed hardware coordinate space, then transform once.
        // Surface.ROTATION_90 = phone turned counter-clockwise:
        // hardware +X points upward in the displayed screen.
        switch(rotation){
            case 1:gx=-deviceY;gy=deviceX;break;
            case 2:gx=-deviceX;gy=-deviceY;break;
            case 3:gx=deviceY;gy=-deviceX;break;
            default:gx=deviceX;gy=deviceY;break;
        }
    }
    void gravity(float x,float y,int rotation){
        if(!Float.isFinite(x)||!Float.isFinite(y))return;
        if(!seeded){deviceX=x;deviceY=y;seeded=true;}
        else{deviceX+=.18f*(x-deviceX);deviceY+=.18f*(y-deviceY);}
        setRotation(rotation);
    }
    private float speed(float g){float dead=1.2f;return Math.copySign(clamp((Math.abs(g)-dead)*23f,0,125),g);}
    void step(float dt){
        float alpha=1f-(float)Math.exp(-Math.max(.001f,Math.min(.06f,dt))*7f);
        vx+=alpha*(speed(-gx)-vx);vy+=alpha*(speed(gy)-vy);
        if(Math.abs(vx)<.5f)vx=0;if(Math.abs(vy)<.5f)vy=0;
    }
}

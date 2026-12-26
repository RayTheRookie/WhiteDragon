package com.peachice.whitedragon;

/** Pure deterministic motion filter, on-demand sensor readings only. */
final class TiltModel {
    float gx,gy,vx,vy;
    private boolean seeded;
    static float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    void reset(){gx=gy=vx=vy=0;seeded=false;}
    void gravity(float x,float y,int rotation){
        if(!Float.isFinite(x)||!Float.isFinite(y))return;
        float rx=x,ry=y;
        switch(rotation){case 1:rx=y;ry=-x;break;case 2:rx=-x;ry=-y;break;case 3:rx=-y;ry=x;break;default:break;}
        if(!seeded){gx=rx;gy=ry;seeded=true;}
        else{gx+=.18f*(rx-gx);gy+=.18f*(ry-gy);}
    }
    private float speed(float g){float dead=1.2f;return Math.copySign(clamp((Math.abs(g)-dead)*23f,0,125),g);}
    void step(float dt){
        float alpha=1f-(float)Math.exp(-Math.max(.001f,Math.min(.06f,dt))*7f);
        vx+=alpha*(speed(-gx)-vx);vy+=alpha*(speed(gy)-vy);
        if(Math.abs(vx)<.5f)vx=0;if(Math.abs(vy)<.5f)vy=0;
    }
}

package com.peachice.whitedragon;
/** Fixed sprite dimensions inside a rotation-safe square. Rotation never rescales the artwork. */
final class FixedSpriteGeometry {
    final int spriteW,spriteH,window;
    FixedSpriteGeometry(int w,int h,int window){spriteW=w;spriteH=h;this.window=window;}
    static FixedSpriteGeometry compute(int preferred,int screenW,int screenH){
        int max=Math.max(1,Math.min(screenW,screenH));
        // 15% reserve for rotating a 192:208 character and its plump/squash effect.
        double ratio=208d/192d;
        int w=Math.max(1,Math.min(preferred,(int)Math.floor(Math.max(1,max-2)/(Math.hypot(1,ratio)*1.15))));
        int h=Math.max(1,(int)Math.round(w*ratio));
        int box=Math.min(max,Math.max(Math.max(w,h),(int)Math.ceil(Math.hypot(w,h)*1.15)+2));
        return new FixedSpriteGeometry(w,h,box);
    }
    static float rotatedWidth(float w,float h,float angle){double a=Math.toRadians(angle);return (float)(Math.abs(Math.cos(a))*w+Math.abs(Math.sin(a))*h);}
    static float rotatedHeight(float w,float h,float angle){double a=Math.toRadians(angle);return (float)(Math.abs(Math.sin(a))*w+Math.abs(Math.cos(a))*h);}
    static float sensitivity(int percent){return Math.max(50,Math.min(150,percent))/100f;}
}

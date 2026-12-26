package com.peachice.whitedragon;

/** Android-native stage geometry, all dimensions in dp. */
final class TempleStageLayout {
    final int width,height,artHeight,controlX,controlY,controlWidth,cardX,cardY,cardWidth,cardRow,cardColumns;
    final boolean wide,picking;
    // Center the paired artwork rather than separating two edge-aligned actors.
    static final float DRAGON_LEFT=.06f,DRAGON_RIGHT=.54f,PROP_LEFT=.46f,PROP_RIGHT=.94f,BUBBLE_CENTER=.30f,BUBBLE_WIDTH=.52f;
    TempleStageLayout(int width,boolean picking,int controlHeight){
        this.width=Math.max(1,width);this.picking=picking;wide=width>=520;cardColumns=3;
        int inset=8;
        controlWidth=wide?Math.max(1,Math.min(480,Math.round(width*.64f))):Math.max(1,Math.min(420,width-2*inset));controlX=(width-controlWidth)/2;
        cardX=wide?Math.round(width*.53f):inset;cardWidth=wide?Math.max(1,Math.round(width*.40f)):Math.max(1,width-cardX-inset);
        cardRow=Math.max(110,Math.min(188,(int)((cardWidth/3f-4)*1.43f)));
        int cardHeight=picking?cardRow+8:0;
        if(wide){
            height=Math.max(Math.max(465,Math.round(width/1.45f)),picking?172+cardHeight+controlHeight+16:0);
            artHeight=height;controlY=height-controlHeight-8;cardY=picking?controlY-cardHeight-6:height-8;
        }else{
            artHeight=Math.max(365,Math.min(455,width+52));
            controlY=artHeight+2;cardY=controlY+controlHeight+4;
            height=cardY+cardHeight+8;
        }
    }
}
package com.peachice.whitedragon;

/** Exact pixel insets used before Android children are measured. Ratios map
 * to the verified pale inner rectangle of each irregular skin. */
final class SpeechBubbleGeometry {
    private SpeechBubbleGeometry(){}
    static float x(int skin){switch(skin){case 1:case 3:return .18f;case 4:return .23f;case 5:return .20f;default:return 0;}}
    static float y(int skin){switch(skin){case 1:return .18f;case 3:return .21f;case 4:case 5:return .20f;default:return 0;}}
    static int inset(int full,int outer,float fraction){return outer+(int)Math.ceil(Math.max(0,full-2*outer)*fraction);}
    static int contentWidth(int full,int left,int right){return Math.max(1,full-left-right-1);}
}
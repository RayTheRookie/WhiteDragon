package com.peachice.whitedragon;

import java.util.Arrays;

/** Read-only snapshot of actual pet attributes, independent of map travel animation. */
final class MapHudState {
    static final String[] LABELS={"好感","健康","饱腹","精力","知识","体能","心情","洁净"};
    final int tokens,expression;
    final int[] values;
    final String tier,status;
    private MapHudState(int tokens,int[] values,String tier,int expression,String status){
        this.tokens=tokens;this.values=values;this.tier=tier;this.expression=expression;this.status=status;
    }
    static MapHudState capture(CareModel c,boolean sleeping,boolean dizzy,boolean upset,boolean busy){
        int[] v={CareModel.clamp(c.affection),CareModel.clamp(c.health),CareModel.clamp(c.fullness),CareModel.clamp(c.energy),CareModel.clamp(c.knowledge),CareModel.clamp(c.fitness),CareModel.clamp(c.mood),CareModel.clamp(c.cleanliness)};
        int face=0;String state="精神不错";
        if(sleeping){face=7;state="正在睡觉";}
        else if(dizzy){face=4;state="晕乎乎的";}
        else if(upset){face=5;state="有点不舒服";}
        else if(v[2]<15){face=5;state="肚子饿啦";}
        else if(v[3]<20){face=7;state="有点困";}
        else if(v[1]<25){face=5;state="需要休息";}
        else if(v[7]<25){face=5;state="想洗澡啦";}
        else if(busy){face=3;state="正在忙碌";}
        else if(v[6]<35){face=5;state="有点闷闷的";}
        else if(v[6]>=85&&v[0]>=65){face=6;state="心情超好";}
        else if(v[6]>=80){face=2;state="今天很开心";}
        return new MapHudState(Math.max(0,c.coins),v,c.tierName(),face,state);
    }
    String tokenText(){return CareModel.tokenLabel(tokens)+" Tokens";}
    /** Compare only fields actually painted by this HUD variant. */
    boolean sameVisual(MapHudState o,boolean detail){if(o==null)return false;if(detail)return tier.equals(o.tier)&&status.equals(o.status)&&Arrays.equals(values,o.values);return tokens==o.tokens&&expression==o.expression&&status.equals(o.status)&&values[0]==o.values[0];}
    @Override public boolean equals(Object obj){if(!(obj instanceof MapHudState))return false;MapHudState o=(MapHudState)obj;return tokens==o.tokens&&expression==o.expression&&tier.equals(o.tier)&&status.equals(o.status)&&Arrays.equals(values,o.values);}
    @Override public int hashCode(){return 31*(31*tokens+expression)+Arrays.hashCode(values)+tier.hashCode()+status.hashCode();}
}

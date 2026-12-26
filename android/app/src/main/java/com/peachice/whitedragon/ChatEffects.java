package com.peachice.whitedragon;
/** Model suggestions are never authoritative. Only these eight local care properties may change. */
final class ChatEffects {
    static final String[] LABELS={"好感","健康","饱腹","精力","知识","体能","心情","洁净"};
    // mode 0 manual, 1 interaction auto, 2 idle auto. No idle penalties.
    static String apply(CareModel care,int[] proposed,int mode){
        if(proposed==null||proposed.length!=8)return "";
        int[] before={care.affection,care.health,care.fullness,care.energy,care.knowledge,care.fitness,care.mood,care.cleanliness};
        int remaining=mode==0?6:mode==1?3:1;
        for(int i=0;i<8&&remaining>0;i++){
            int d=Math.max(-2,Math.min(2,proposed[i]));
            if(mode==2)d=i==6?Math.max(0,Math.min(1,d)):0;
            else if(mode==1){d=Math.max(-1,Math.min(1,d));if(i==0||i==1)d=Math.max(0,d);}
            d=Math.max(-remaining,Math.min(remaining,d));remaining-=Math.abs(d);
            if(d==0)continue;
            switch(i){
                case 0:if(d>0)care.gainAffection(d);else care.affection=CareModel.clamp(care.affection+d);break;
                case 1:care.health=CareModel.clamp(care.health+d);break;
                case 2:care.fullness=CareModel.clamp(care.fullness+d);break;
                case 3:care.energy=CareModel.clamp(care.energy+d);break;
                case 4:if(d>0)care.gainKnowledge(d);else care.knowledge=CareModel.clamp(care.knowledge+d);break;
                case 5:care.fitness=CareModel.clamp(care.fitness+d);break;
                case 6:care.mood=CareModel.clamp(care.mood+d);break;
                case 7:care.cleanliness=CareModel.clamp(care.cleanliness+d);break;
            }
        }
        int[] after={care.affection,care.health,care.fullness,care.energy,care.knowledge,care.fitness,care.mood,care.cleanliness};
        StringBuilder b=new StringBuilder();for(int i=0;i<8;i++){int n=after[i]-before[i];if(n!=0){if(b.length()>0)b.append(" · ");b.append(LABELS[i]).append(n>0?"+":"").append(n);}}
        return b.toString();
    }
}

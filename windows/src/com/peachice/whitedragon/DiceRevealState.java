package com.peachice.whitedragon;

/** A reveal-only presentation state. The mutation callback chooses and durably settles the round
 * before SHAKE; stop never calls the random model, pays out or modifies a committed result. */
final class DiceRevealState {
    static final int READY=0,COMMITTING=1,SHAKING=2,RESULT=3,FAILED=4;
    static final class Round {
        private final int[] dice;
        final long spent,received;
        final String betName;
        Round(int[] values,long spent,long received,String betName){
            if(values==null||values.length!=3||spent<=0||received<0)throw new IllegalArgumentException("dice result");
            this.dice=values.clone();
            for(int n:dice)if(n<1||n>6)throw new IllegalArgumentException("die face");
            this.spent=spent;this.received=received;this.betName=betName==null?"":betName;
        }
        int[] faces(){return dice.clone();}
        int total(){return dice[0]+dice[1]+dice[2];}
        long net(){return received-spent;}
    }
    interface Commit {Round commit();}
    private int stage=READY;
    private Round round;
    int stage(){return stage;}
    boolean ready(){return stage==READY;}
    boolean shaking(){return stage==SHAKING;}
    boolean showingResult(){return stage==RESULT;}
    boolean begin(Commit commit){
        if(stage!=READY)return false;
        stage=COMMITTING;
        try {
            Round result=commit.commit();
            if(result==null){stage=READY;return false;}
            round=result;stage=SHAKING;return true;
        } catch(RuntimeException failure) {
            // A callback may have changed the wallet but failed to persist. Never retry automatically.
            stage=FAILED;return false;
        }
    }
    boolean stop(){
        if(stage!=SHAKING)return false;
        stage=RESULT;return true;
    }
    Round revealed(){return stage==RESULT?round:null;}
    boolean dismiss(){
        if(stage!=RESULT)return false;
        round=null;stage=READY;return true;
    }
}

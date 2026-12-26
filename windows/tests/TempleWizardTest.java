package com.peachice.whitedragon;
import java.util.*;
public final class TempleWizardTest {
    static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    static final TempleModel.Moment NOW=new TempleModel.Moment(2026,12,26,14,37);
    static final class CountingRandom extends Random {
        private static final long serialVersionUID=1L; int draws;CountingRandom(long seed){super(seed);}
        @Override public int nextInt(int bound){draws++;return super.nextInt(bound);}
        @Override public boolean nextBoolean(){draws++;return super.nextBoolean();}
    }
    static TempleWizard create(int mode,long seed){return new TempleWizard(mode,new Random(seed),NOW);}
    static void assertPrivateEvent(TempleWizard.Result r){
        String json=r.event.json(1000,1200,7);
        check(!json.contains("public_numbers")&&!json.contains("public_symbols")&&!json.contains("public_reading")&&!json.contains("2000-02-29")&&!json.contains("2020-02-29"),"private chart event is method completion only");
    }
    static void cleanCopy(String s){
        for(String jargon:new String[]{"虚拟","虚构","UTC","时区","演示","不预测","游戏寄语","（近似）","仅供娱乐","不代表现实"})
            check(!s.contains(jargon),"technical primary copy: "+jargon);
    }
    static TempleWizard.Result finish(TempleWizard w){
        check(w.step().kind==TempleWizard.Kind.RITUAL&&w.result()==null,"ready, no premature result");cleanCopy(w.step().prompt+w.step().hint);
        long t=w.beginRitual();
        check(t>=0&&w.ritualRunning()&&w.beginRitual()==-1,"one animation ticket");
        check(w.finishRitual(t+1)==null&&w.ritualRunning(),"wrong ticket ignored");
        TempleWizard.Result r=w.finishRitual(t);
        check(r!=null&&r.event!=null&&w.result()==r&&w.step().kind==TempleWizard.Kind.RESULT&&!w.ritualRunning(),"visible result exactly once");
        check(w.finishRitual(t)==null&&w.beginRitual()==-1,"duplicate reveal rejected");cleanCopy(r.display);cleanCopy(w.step().prompt+w.step().hint);
        return r;
    }
    static void testCardSpecificReadings(){
        Set<String> all=new HashSet<>();
        for(int id=0;id<78;id++)for(boolean reversed:new boolean[]{false,true})for(int phase=0;phase<3;phase++){
            String line=new TempleModel.Card(id,reversed).meaning(phase);
            check(line.length()>=12&&line.length()<=75&&all.add(line),"distinct short card/orientation/phase "+id+" "+reversed+" "+phase+" "+line);
            cleanCopy(line);
        }
        check(all.size()==468,"all 78 x 2 x 3 readings authored");
        TempleModel.Card swords7=new TempleModel.Card(22+2*14+6,false),coins9=new TempleModel.Card(22+3*14+8,false),hermitReverse=new TempleModel.Card(9,true);
        check(swords7.meaning(0).contains("悄悄")&&swords7.meaning(0).contains("过去"),"seven of swords retrospective meaning");
        check(coins9.meaning(1).contains("积累")&&coins9.meaning(1).contains("现在"),"nine of pentacles present meaning");
        check(hermitReverse.meaning(2).contains("信得过的人"),"reversed hermit next step connection");
        int mask=0;
        for(int seed=0;seed<256;seed++){
            TempleWizard w=create(5,seed);check(w.choose(0)&&w.choose(seed%3)&&w.choose((seed/3)%3)&&w.choose((seed/9)%3),"seeded actual three-card reading");
            TempleWizard.Result r=finish(w);Set<String> spread=new HashSet<>();int orientations=0;
            for(int i=0;i<3;i++){
                TempleModel.Card card=r.cards[i];String line=card.meaning(i);if(card.reversed)orientations|=1<<i;
                check(spread.add(line)&&r.raw.contains(line)&&r.display.contains(line),"only distinct position-specific lines in actual spread");
            }
            mask|=1<<orientations;
        }
        check(mask==255,"all 8 orientation combinations in actual readings");
    }
    public static void main(String[] args){
        testCardSpecificReadings();
        TempleWizard daily=create(0,7);
        check(daily.step().kind==TempleWizard.Kind.CHOICE&&daily.step().choices.length==4&&daily.step().index==1&&daily.step().count==3,"daily topic");
        check(!daily.choose(-1)&&!daily.choose(4)&&!daily.next()&&daily.beginRitual()==-1,"invalid daily inputs");
        check(daily.choose(2)&&daily.topic()==2,"choose daily topic");TempleWizard.Result a=finish(daily);
        daily.retry();daily.choose(2);check(finish(daily).raw.equals(a.raw),"stable same day/topic");
        CountingRandom slipRng=new CountingRandom(42);
        TempleWizard slip=new TempleWizard(1,slipRng,NOW);
        check(slip.step().kind==TempleWizard.Kind.CHOICE&&slip.step().choices.length==1&&slipRng.draws==0,"silent question");
        check(!slip.choose(1)&&slip.choose(0),"ready shake");
        long old=slip.beginRitual();check(slipRng.draws==0&&slip.back()&&slip.finishRitual(old)==null&&slipRng.draws==0,"back cancels stale animation without draw");
        slip.choose(0);TempleWizard.Result drawn=finish(slip);
        check(slipRng.draws==1&&drawn.slip.id==TempleModel.drawSlip(new Random(42)).id,"same slip distribution");
        for(int mode=2;mode<=3;mode++){
            TempleWizard w=create(mode,8);check(w.step().kind==TempleWizard.Kind.DATE,"date first");cleanCopy(w.step().hint);
            check(!w.setDate(1899,1,1)&&!w.setDate(2001,2,29)&&!w.setDate(2000,13,1)&&!w.setTime(12,0),"strict date input");
            check(w.setDate(2000,2,29)&&w.next()&&w.step().kind==TempleWizard.Kind.TIME,"leap accepted");cleanCopy(w.step().hint);
            check(!w.setTime(24,0)&&!w.setTime(0,60)&&!w.setDate(2000,3,1),"strict time");
            check(w.setTime(23,59)&&w.back()&&w.step().kind==TempleWizard.Kind.DATE&&w.moment().day==29,"back retains selection");
            check(w.next()&&w.moment().hour==23&&w.next(),"explicit time confirm");
            TempleWizard.Result r=finish(w);String expected=mode==2?TempleModel.bazi(w.moment()):TempleModel.astrology(w.moment());
            check(r.raw.equals(expected)&&r.display.length()<r.raw.length(),"unchanged model and concise display");assertPrivateEvent(r);
            w.retry();check(w.result()==null&&w.moment().year==2000&&w.moment().month==1,"retry no prior date");
        }
        TempleWizard q=create(4,8);check(q.step().choices.length==2&&!q.choose(2)&&q.choose(0),"now chart");
        TempleWizard.Result current=finish(q);check(current.qimen.heading().equals(TempleModel.qimen(NOW).heading()),"same current chart");
        for(int i=1;i<=9;i++)check(current.raw.contains(current.qimen.cell(i)),"full qimen cell payload");
        q.retry();check(q.choose(1)&&q.step().count==5&&q.step().kind==TempleWizard.Kind.DATE,"custom chart");
        check(q.setDate(2020,2,29)&&q.next()&&q.setTime(0,1)&&q.next(),"custom chart date and time");
        TempleWizard.Result custom=finish(q);check(custom.qimen.heading().equals(TempleModel.qimen(q.moment()).heading()),"same custom chart");assertPrivateEvent(custom);assertPrivateEvent(current);
        CountingRandom tarotRng=new CountingRandom(199);
        TempleWizard tarot=new TempleWizard(5,tarotRng,NOW);
        check(tarot.step().choices.length==1&&tarot.step().index==1&&tarot.step().count==6&&tarotRng.draws==0,"tarot shuffle prompt");
        check(tarot.choose(0)&&tarot.step().choices.length==3&&tarotRng.draws==18,"nine hidden, three visible");
        long first=tarot.step().revision;
        check(tarot.choose(0,first)&&!tarot.choose(0,first)&&tarot.step().choices.length==3,"same-stage duplicate ignored");
        check(tarot.choose(1)&&tarot.back()&&tarot.selectedCards().length==1&&tarot.step().choices.length==3,"undo one selection");
        check(tarot.choose(1)&&tarot.choose(2)&&tarot.step().kind==TempleWizard.Kind.RITUAL,"three picks");
        check(Arrays.equals(tarot.selectedCards(),new int[]{0,4,8}),"absolute hidden positions");
        TempleWizard.Result cards=finish(tarot);
        check(tarotRng.draws==18,"reveal uses picked cards, no reroll");
        // Independently generate expected hidden deal and exhaust all 27 three-stage choices.
        Random sample=new Random(199);int[] deck=new int[78];for(int i=0;i<78;i++)deck[i]=i;
        TempleModel.Card[] hidden=new TempleModel.Card[9];
        for(int i=0;i<9;i++){int k=i+sample.nextInt(78-i),swap=deck[i];deck[i]=deck[k];deck[k]=swap;hidden[i]=new TempleModel.Card(deck[i],sample.nextBoolean());}
        for(int i=0;i<3;i++)for(int j=0;j<3;j++)for(int k=0;k<3;k++){
            TempleWizard other=create(5,199);check(other.choose(0),"shuffle");
            String firstCopy=other.step().prompt+other.step().hint;
            check(firstCopy.contains("先挑")&&firstCopy.contains("过去"),"first round natural past");
            check(!other.choose(3)&&other.step().choices.length==3&&other.choose(i),"first three");
            String secondCopy=other.step().prompt+other.step().hint;
            check(secondCopy.contains("再挑")&&secondCopy.contains("当下"),"second round natural present");
            check(other.step().choices.length==3&&other.choose(j),"second three");
            String thirdCopy=other.step().prompt+other.step().hint;
            check(thirdCopy.contains("最后一张")&&thirdCopy.contains("接下来"),"third round natural next step");
            for(String copy:new String[]{firstCopy,secondCopy,thirdCopy}){
                cleanCopy(copy);check(!copy.contains("/")&&!copy.contains("已选")&&!copy.matches(".*[0-9].*"),"no numeric counter in spoken dialogue");
            }
            check(other.step().choices.length==3&&other.choose(k),"third three");
            TempleWizard.Result r=finish(other);int[] indexes={i,j+3,k+6};Set<Integer> unique=new HashSet<>();
            for(int b=0;b<3;b++){TempleModel.Card want=hidden[indexes[b]];check(r.cards[b].id==want.id&&r.cards[b].reversed==want.reversed,"selected hidden card exact");unique.add(r.cards[b].id);}
            check(unique.size()==3,"disjoint three stage choices");
        }
        check(tarot.back()&&tarot.result()==null&&tarot.back()&&tarot.selectedCards().length==2,"back from reveal retains earlier selection");
        tarot.retry();check(tarot.selectedCards().length==0&&tarot.step().choices.length==1,"tarot retry resets hidden selection");
        for(int mode=0;mode<6;mode++){
            TempleWizard w=create(mode,17);check(w.step().animation.equals(TempleWizard.METHODS[mode]),"method animation ID");cleanCopy(w.step().prompt+w.step().hint);
            String before=w.step().prompt;w.step().choices.clone();check(w.step().prompt.equals(before)&&!before.isEmpty(),"copy step");
        }
        System.out.println("PASS six temple guided rituals: strict inputs, explicit local results, async stale tickets, no rerolls, same calculations, actual selected tarot backs and all nine chart cells.");
    }
}


package com.peachice.whitedragon;
import java.util.HashMap;
import java.util.Random;
/** Local authored dialogue, no network or generated-chat claim. Avoid consecutive repeats. */
final class DragonLines {
 private final Random random;
 private final HashMap<String,Integer> last=new HashMap<>();
 DragonLines(Random random){this.random=random;}
 String pick(String key,String... choices){if(choices.length==0)return "";int n=random.nextInt(choices.length);Integer old=last.get(key);
   if(choices.length>1&&old!=null&&n==old)n=(n+1+random.nextInt(choices.length-1))%choices.length;last.put(key,n);return choices[n];}
 String study(int v){switch(v){
 case 0:return pick("paper","这页好有意思！","换一本看看～","这段要记下来。","书里居然还有小龙！","嘘，翻到精彩的地方啦。","再看一会儿就懂了。");
 case 1:return pick("laptop","噼里啪啦，键盘要冒烟啦！","正在认真敲字。","这个小程序好像有点意思。","刚整理完笔记，再查一点。","先保存一下，免得忘了。","代码，给本小姐乖乖通过！");
 case 2:return pick("write","今天的笔记要画得漂亮一点。","画一只胖乎乎的小龙。","这一笔写歪啦，重来！","小本子又填满一页。","把灵感留在纸上。","认真练字中～");
 default:return pick("think","让我想想……","唔，这两个问题有关联吗？","脑袋在转，别急哦。","灵感快来了！","这个思路值得再看看。","想明白啦，再试一次！");
 }}
 String train(int v){switch(v){
 case 0:return pick("running","跑起来！小翅膀也要动。","今天比昨天快一点！","慢慢调整呼吸。","一二一、小龙冲刺！","呼～还可以再跑一小段。");
 case 1:return pick("pushups","一、二、三！","小爪子快撑不住啦。","背挺直，稳稳来。","做一个，再做一个。","别笑我，我在认真锻炼！");
 case 2:return pick("weights","举起来，再放下！","小小哑铃，不在话下。","龙爪力量训练开始！","这组做得不错。","慢慢放，别把地板震坏啦。");
 default:return pick("aerobics","伸展左翅膀、右翅膀！","跟着节奏来～","嘿咻，舒展一下。","一二三四，换动作！","今天也要活动活动！");
 }}
 String touch(int zone){return touch(zone,0);}
 String touch(int zone,int affection){
  int tier=CareModel.trustTier(affection);
  switch(zone){
  case TouchZones.NONE:return "";
  case TouchZones.HEAD:
    if(tier>=CareModel.TRUSTING)return pick("headTrust","咕噜～摸头的感觉刚刚好。","嘿嘿，龙毛都变蓬松了！","头顶收到一个小小的拍拍。","眯起眼睛，舒服～","小龙的呆毛又翘起来啦！");
    if(tier==CareModel.WARM)return pick("headWarm","嘿嘿，头发被摸乱噜！","这个力道刚刚好。","软乎乎的小白龙上线啦。","安静地晃晃脑袋～");
    return pick("head","呼噜～轻轻摸头很舒服。","诶，摸头？","小龙的头顶软软的。","这一拍轻轻的。","嘿，呆毛可别压扁啦！");
  case TouchZones.HORN:
    if(tier==CareModel.WARM)return pick("hornWarm","咦？龙角有点痒呢。","小心一点，龙角硬硬的。","好啦，轻轻碰一下。","呀，龙角被碰到了。");
    return pick("horn","诶！龙角不能拽哦。","那是龙角，不是把手啦。","咦？角有点痒。","轻轻碰就好。");
  case TouchZones.HORN_HAPPY:
    if(tier==CareModel.VERY_HIGH)return pick("hornPeak","呼噜呼噜！龙角被摸得亮闪闪啦！","呀，角角的快乐开关被按到了！","嘿嘿，角角今天也要闪耀！","叮～龙角开心到冒小星星！","小龙喜欢这种轻轻的触碰！","眯眼笑啦！龙角软趴趴……不对，硬邦邦的！");
    return pick("hornTrust","咦～轻轻摸龙角还挺舒服的。","小龙角要闪闪发光啦。","呼噜，龙角今天心情不错！","角角收到一颗小星星。");
  case TouchZones.BELLY:
  case TouchZones.BELLY_SHY:return pick("bellyShy","诶？小龙还不习惯碰肚肚。","裙子前面有点怕痒，先摸摸头吧。","唔，捧着自己的肚肚躲一躲。","这里怕痒呢，轻一点就好。");
  case TouchZones.BELLY_HAPPY:
    if(tier==CareModel.VERY_HIGH)return pick("bellyPeak","呼噜噜，圆滚滚的小肚肚！","嘿嘿，小龙趴下来休息一下～","小裙子软乎乎的，舒服。","肚肚痒痒的，忍不住笑啦！","摸摸肚肚，肚肚咕噜咕噜。");
    return pick("bellyTrust","嘿嘿，小肚肚轻轻碰一下就好。","小龙的裙摆晃了一晃～","咕噜，舒服得眯眼睛啦。","肚肚怕痒，哈哈！");
  case TouchZones.WING:return pick("wing","扑棱扑棱！","小翅膀舒展开啦。","这边翅膀好痒！","呼啦～扇一下风。");
  case TouchZones.WING_HAPPY:return pick("wingTrust","扑棱！小翅膀开心地扇了扇。","看，小翅膀正在做伸展操！","呼啦～舒展开两只翅膀啦。","这一下像清风吹过小翅膀。");
  case TouchZones.TAIL:
    if(tier==CareModel.WARM)return pick("tailWarm","尾巴晃了晃，轻轻的就好。","呀，尾巴正在保持平衡呢！","看！尾巴卷成小问号。","尾巴今天有点怕痒。");
    return pick("tail","呀，别吓我的尾巴！","尾巴是用来保持平衡的。","轻一点啦，我护住了！","尾巴碰不得那么用力呀。");
  case TouchZones.TAIL_HAPPY:return pick("tailTrust","嘿嘿，尾巴摇摇晃晃。","小龙尾巴卷成了一个圈。","看这条尾巴，摇得可欢啦！","咕噜～尾巴轻轻摆一下。");
  case TouchZones.FEET:return pick("feet","哎呀，爪爪怕痒！","嘿咻！跳一下。","站稳，站稳！","鞋子差点歪啦。");
  case TouchZones.FEET_HAPPY:return pick("feetTrust","嘿嘿，爪爪又被逗痒啦！","蹦哒！小鞋子点点地。","爪爪轻轻踏了两下。","咿呀，脚尖的小跳舞！");
  case TouchZones.ANNOYED:return pick("annoyed","刚才提醒过啦，哼。","这里不太舒服，换个地方吧。","小龙有点气鼓鼓。","先让小龙缓一缓！");
  default:return pick("body","嗯？怎么啦？","收到一下小小的戳戳。","有什么好玩的？","小龙在这里呀。");
 }}
 String hunger(boolean pout){return pout?pick("hunger_pout","哼唧，肚肚又咕咕叫了。","皱起小鼻子，今天好想吃点心～","肚子在抗议！先歇歇爪。","咕噜……本龙要坐一会儿。"):pick("hunger_tummy","咕噜噜……是小龙肚肚在唱歌。","唔，小肚肚有点空。","想起香香的饭团啦！","今天的点心会是什么呢？","小爪子先抱抱肚肚～","有点饿啦，慢悠悠歇一会儿。");}
 String sleep(){return pick("sleep","有点困了，打个盹。","尾巴当小被子……呼噜。","让我充一会儿电。","闭眼休息一下啦。","呼噜噜……");}
 String wake(){return pick("wake","唔，睡醒啦！","哈欠～精神好多了。","睁眼，伸个懒腰。","小龙重新开机！","舒服，准备继续玩。");}
 String dizzy(boolean food){return food?pick("full","吃撑啦，我去歇会儿。","肚子圆滚滚了……","让我消化一下嘛！"):pick("dizzy","呜哇，眼前都是小星星！","晕乎乎的，先去躲一下。","转太多圈，本小姐要歇歇。","地面怎么还在旋转呀！");}
 String recovered(boolean food){return food?pick("foodback","肚子好多啦。","呼，缓过来了。","下次少吃一点点！"):pick("back","呼，地面终于不转啦！","小龙回来啦！","我眼前的星星消失了。","重新站稳，嘿咻！");}
 String peek(boolean emerge){return emerge?pick("emerge","嘿咻，出来啦！","蹦！小龙登场～","我回到桌面啦！","抓稳了，看我跳！"):pick("peek","嘘……偷偷看看。","这里藏得下半个脑袋呀。","被发现了？再戳一下我就出来！","哎呀，你看到小龙角了。","嘿嘿，探头成功。");}
}

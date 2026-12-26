#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/unit
# Test-only dependency (not packaged in Android; runtime uses native org.json).
test -f toolchain/json-test.jar || { curl -fLS --retry 2 https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar -o toolchain/json-test.jar; }
echo '3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  toolchain/json-test.jar' | sha256sum -c
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp toolchain/json-test.jar -d build/unit app/src/main/java/com/peachice/whitedragon/{MenuMotionPolicy,MotionPriority,IdleRoutine,CasinoModel,PokerNpcPolicy,DiceRevealState,RouletteSelection,LotteryModel,LotteryInput,ScratchGrid,LotteryStageGeometry,TarotReading,TempleModel,DisplayGeometry,DragonPhysics,CareModel,DragonLines,TouchZones,UsageClock,GameEngine,AnimationController,TiltModel,OverlayGeometry,PanelGeometry,FixedSpriteGeometry,EdgeOrientation,GomokuEngine,SkiEngine,SkiFlow,ActionArcadeEngine,AngryDragonEngine,PhysicsArcadeEngine,PuzzleArcadeEngine,RescueDragonEngine,TierBehavior,InventoryDrop,InventoryGesture,WorkshopEconomy,BankModel,TownCatalog,ShopSceneGeometry,Nicknames,ActivityResult,GameAction,ChatContext,PetTapGate,AutoChatPolicy,ChatEffects,NotificationRedaction,Cosmetics,BubbleTail,SpeechLineBreak,CasinoSpeechLayout,SlotSceneGeometry}.java tests/{MenuMotionPolicyTest,GradedShakeTest,ShakeRecoveryTest,MotionProbe,MotionPriorityTest,IdleRoutineTest,CasinoTest,PokerOpponentStylesTest,PokerNpcPolicyTest,BlackjackShoeTest,DiceRevealStateTest,RouletteSelectionTest,LotteryTempleTest,LotteryInteractionTest,WorkshopSlotsTest,DisplayRotationTest,DragonV2Test,AnimationTest,GameEngineTest,DragonV25PhysicsTest,DragonV26PhysicsTest,TrustTouchTest,FixedSpriteGeometryTest,EdgeOrientationTest,GomokuTest,SkiTest,OverfeedTest,HungerTest,CarePacingTest,ProgressionTest,ActionArcadeTest,PlatformPowerTest,AngryDragonPhysicsTest,PhysicsArcadeTest,PuzzleArcadeTest,RescueDragonTest,InventoryTest,TierBehaviorTest,InventoryDropTest,InventoryGestureTest,WorkshopEconomyTest,BankModelTest,TownCatalogTest,ShopSceneGeometryTest,ActivityResultTest,ChatContextTest,PetTapGateTest,AutoChatPolicyTest,ChatEffectsTest,NotificationRedactionTest,CosmeticsTest,BubbleTailTest,CasinoSpeechLayoutTest,SlotSceneGeometryTest}.java
java -cp build/unit com.peachice.whitedragon.MenuMotionPolicyTest
java -cp build/unit com.peachice.whitedragon.DragonV2Test
java -cp build/unit com.peachice.whitedragon.MotionPriorityTest
java -cp build/unit com.peachice.whitedragon.ShakeRecoveryTest
java -cp build/unit com.peachice.whitedragon.GradedShakeTest
java -cp build/unit com.peachice.whitedragon.MotionProbe
java -cp build/unit com.peachice.whitedragon.AnimationTest
java -cp build/unit com.peachice.whitedragon.DisplayRotationTest
java -cp build/unit com.peachice.whitedragon.GameEngineTest
java -cp build/unit com.peachice.whitedragon.DragonV25PhysicsTest
java -cp build/unit com.peachice.whitedragon.DragonV26PhysicsTest
java -cp build/unit com.peachice.whitedragon.TrustTouchTest
java -cp build/unit com.peachice.whitedragon.FixedSpriteGeometryTest
java -cp build/unit com.peachice.whitedragon.EdgeOrientationTest
java -cp build/unit com.peachice.whitedragon.GomokuTest
java -cp build/unit com.peachice.whitedragon.SkiTest
java -cp build/unit com.peachice.whitedragon.OverfeedTest
java -cp build/unit com.peachice.whitedragon.HungerTest
java -cp build/unit com.peachice.whitedragon.CarePacingTest
java -cp build/unit com.peachice.whitedragon.IdleRoutineTest
java -cp build/unit com.peachice.whitedragon.ProgressionTest
java -cp build/unit com.peachice.whitedragon.ActionArcadeTest
java -cp build/unit com.peachice.whitedragon.PlatformPowerTest
java -cp build/unit com.peachice.whitedragon.AngryDragonPhysicsTest
java -cp build/unit com.peachice.whitedragon.PhysicsArcadeTest
java -cp build/unit com.peachice.whitedragon.PuzzleArcadeTest
java -cp build/unit com.peachice.whitedragon.RescueDragonTest
java -cp build/unit com.peachice.whitedragon.InventoryTest
java -cp build/unit com.peachice.whitedragon.TierBehaviorTest
java -cp build/unit com.peachice.whitedragon.InventoryDropTest
java -cp build/unit com.peachice.whitedragon.InventoryGestureTest
java -cp build/unit com.peachice.whitedragon.WorkshopEconomyTest
java -cp build/unit com.peachice.whitedragon.BankModelTest
java -cp build/unit com.peachice.whitedragon.TownCatalogTest
java -cp build/unit com.peachice.whitedragon.ShopSceneGeometryTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.ChatContextTest
java -cp build/unit com.peachice.whitedragon.ActivityResultTest
java -cp build/unit com.peachice.whitedragon.PetTapGateTest
java -cp build/unit com.peachice.whitedragon.AutoChatPolicyTest
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit:toolchain/json-test.jar -d build/unit app/src/main/java/com/peachice/whitedragon/{ChatApi,ChatReply,PhoneAction,ChatMemory,TempleAnalysis,VisionEvent,GameActionExecutor}.java tests/{ChatApiTest,ChatReplyTest,GameActionProtocolTest,AndroidGameActionExecutorTest,PhoneActionTest,ChatVisionTest,ActivityResultPayloadTest,TempleAnalysisTest,ChatMemoryTest,NicknameTest,ChatMemoryGameActionTest}.java
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.ChatApiTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.ChatMemoryTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.ChatMemoryGameActionTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.ActivityResultPayloadTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.TempleAnalysisTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.NicknameTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.ChatReplyTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.GameActionProtocolTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.AndroidGameActionExecutorTest
java -cp build/unit com.peachice.whitedragon.ChatEffectsTest
java -cp build/unit com.peachice.whitedragon.NotificationRedactionTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.PhoneActionTest
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.ChatVisionTest
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp toolchain/android-35/android.jar:build/unit -d build/unit app/src/main/java/com/peachice/whitedragon/{PhoneTools,UsageReward}.java tests/PhoneToolsTest.java
java -cp build/unit:toolchain/android-35/android.jar com.peachice.whitedragon.PhoneToolsTest
java -cp build/unit com.peachice.whitedragon.CosmeticsTest
java -cp build/unit com.peachice.whitedragon.BubbleTailTest

java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -d build/unit app/src/main/java/com/peachice/whitedragon/{AtlasCache,FramePolicy}.java tests/PerformanceTest.java
java -cp build/unit com.peachice.whitedragon.PerformanceTest

java -cp build/unit com.peachice.whitedragon.WorkshopSlotsTest
java -cp build/unit com.peachice.whitedragon.CasinoTest
java -cp build/unit com.peachice.whitedragon.PokerOpponentStylesTest
java -cp build/unit com.peachice.whitedragon.PokerNpcPolicyTest
java -cp build/unit com.peachice.whitedragon.BlackjackShoeTest
java -cp build/unit com.peachice.whitedragon.DiceRevealStateTest
java -cp build/unit com.peachice.whitedragon.RouletteSelectionTest
java -cp build/unit com.peachice.whitedragon.LotteryTempleTest
java -cp build/unit com.peachice.whitedragon.LotteryInteractionTest

java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit:toolchain/json-test.jar -d build/unit app/src/main/java/com/peachice/whitedragon/{TownMapGeometry,MapHudState}.java tests/TownMapGeometryTest.java
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.TownMapGeometryTest

java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -d build/unit app/src/main/java/com/peachice/whitedragon/TownPageLayout.java tests/TownPageLayoutTest.java
java -cp build/unit com.peachice.whitedragon.TownPageLayoutTest

# Test callback sequencing with lightweight Android-view stubs, separate from real SDK compile.
mkdir -p build/press-test
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -d build/press-test tests/stubs/android/view/{View,MotionEvent}.java app/src/main/java/com/peachice/whitedragon/PressFeedback.java tests/PressFeedbackTest.java
java -cp build/press-test com.peachice.whitedragon.PressFeedbackTest

java -cp build/unit com.peachice.whitedragon.CasinoSpeechLayoutTest
java -cp build/unit com.peachice.whitedragon.SlotSceneGeometryTest

# Fictional casino initial stake cap and legacy escrow compatibility.
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit -d build/unit tests/CasinoTierCapTest.java
java -cp build/unit com.peachice.whitedragon.CasinoTierCapTest

# Existing idle speech text substitution, no extra timer or external model call.
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit -d build/unit app/src/main/java/com/peachice/whitedragon/IdleDragonTips.java tests/IdleDragonTipsTest.java
java -cp build/unit com.peachice.whitedragon.IdleDragonTipsTest


# Deterministic bounded read-only current world snapshot, including fully populated game holdings.
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit:toolchain/json-test.jar -d build/unit app/src/main/java/com/peachice/whitedragon/WorldSnapshot.java tests/WorldSnapshotTest.java
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.WorldSnapshotTest
 
# Dense anchored memory and pending journal preservation with mock transports.
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit:toolchain/json-test.jar -d build/unit tests/ChatMemoryDenseTest.java
java -cp build/unit:toolchain/json-test.jar com.peachice.whitedragon.ChatMemoryDenseTest

# Reward day rotation cannot reset caps by moving the calendar backwards.
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit -d build/unit tests/RewardDayRollbackTest.java
java -cp build/unit com.peachice.whitedragon.RewardDayRollbackTest

# Multi-seat fictional Holdem: seeded conservation, save migrations and stale actions.
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit -d build/unit tests/PokerMultiTest.java
java -cp build/unit com.peachice.whitedragon.PokerMultiTest

# Independent adversarial multiway settlement, public state and legacy restore.
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit -d build/unit tests/PokerAdversarialTest.java
java -cp build/unit com.peachice.whitedragon.PokerAdversarialTest

# Six guided temple rituals: private local steps, strict dates, tickets and opt-in result review.
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit -d build/unit app/src/main/java/com/peachice/whitedragon/TempleWizard.java tests/TempleWizardTest.java
java -cp build/unit com.peachice.whitedragon.TempleWizardTest
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit -d build/unit app/src/main/java/com/peachice/whitedragon/TempleStageLayout.java tests/TempleStageLayoutTest.java
java -cp build/unit com.peachice.whitedragon.TempleStageLayoutTest
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit -d build/unit app/src/main/java/com/peachice/whitedragon/TempleCardMotion.java tests/TempleCardMotionTest.java
java -cp build/unit com.peachice.whitedragon.TempleCardMotionTest

# Measured Chinese dialogue wrapping, punctuation and density/scale safety.
java -jar toolchain/ecj.jar -1.8 -encoding UTF-8 -cp build/unit -d build/unit app/src/main/java/com/peachice/whitedragon/SpeechLineBreak.java app/src/main/java/com/peachice/whitedragon/SpeechBubbleGeometry.java app/src/main/java/com/peachice/whitedragon/SpeechWrapCache.java tests/SpeechLineBreakTest.java
java -cp build/unit com.peachice.whitedragon.SpeechLineBreakTest

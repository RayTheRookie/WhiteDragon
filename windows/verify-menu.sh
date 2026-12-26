#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
jar="$PWD/dragon.jar"
java -jar dependencies/ecj.jar -17 -encoding UTF-8 -nowarn -proc:none -cp "$jar" -d "$work/classes" tests/*.java tests/original/*.java platform/DesktopBridgeTest.java
mkdir -p "$work/previews"
original=()
for file in tests/original/*.java;do original+=("$(basename "$file" .java)");done
cd "$work"
for name in LotteryInteractionTest LotterySceneUiTest LotteryColorStabilityTest DesktopLotteryEntryTest TempleRitualUiTest TempleTownEntryTest CasinoSceneBitmapCacheTest SceneFullBleedTest DesktopAngryDragonTest DesktopMiniGameBackTest DesktopPersistentHudTest DesktopMenuMotionTest DesktopMiniGameQaTest DesktopGameLatencyTest DesktopGameCadenceTest DesktopGameMenuEntryProbe DesktopBlackjackEntryTest DesktopPokerEntryTest BlackjackLayoutInputTest BlackjackSceneTest DesktopRouletteEntryTest DesktopStablePaintTest DistrictSceneTest ShopSceneTest DailyIconsTest DesktopPolishTest VisionMemoryTest DesktopMemoryStoreTest DesktopPlayTest WindowCompanionTest DesktopAutoRoutineTest IdleDragonTipsTest DesktopIdleTipsIntegrationTest DesktopPressFeedbackTest DesktopArtCardTest DesktopResponsiveCardsTest DistrictModeArtTest DesktopTownMapTest CasinoArtTest TempleAnalysisTest TempleAnalysisUiTest DesktopScrollInputTest DesktopWorkshopTest DesktopBankInteractionTest CasinoTest PokerSceneUiTest PokerMultiTest PokerAdversarialTest PokerMultiSeatUiTest DiceRevealStateTest DiceSceneUiTest SlotSceneUiTest DesktopSlotEntryTest RouletteSceneTest CasinoUiTest LotteryTempleTest LotteryTempleUiTest DesktopBannerTest DesktopNavigationTest DesktopInteractionTest DesktopUiRegression DesktopMotionTest DesktopTrayTest desktop.DesktopBridgeTest "${original[@]}" WindowsSmoke DesktopMenuBenchmark; do
 echo "=== $name ==="
 LOCALAPPDATA="$work/$name" java -Djava.awt.headless=true -Xmx640m -cp "classes:$jar" "com.peachice.whitedragon.$name"
done


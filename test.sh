#!/usr/bin/env bash
# Runs unit tests for the game logic. Deps: sudo apt install default-jdk junit4
set -euo pipefail
cd "$(dirname "$0")"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
CP=/usr/share/java/junit4.jar:/usr/share/java/hamcrest-core.jar
javac -cp "$CP" -d "$out" src/com/blocks/game/{Run,Charm,Boss,TowerMap,Cast,Landlord,Upgrade,Shop,Game,Powerups,Awards,Achievements,Rogue,Gold,Lab,Mother,Notes,Juice,Wav,Save,SaveSlot,Json,Rng,Folk}.java test/com/blocks/game/*.java
java -cp "$out:$CP" org.junit.runner.JUnitCore com.blocks.game.GameTest com.blocks.game.PartyTest com.blocks.game.AwardsTest com.blocks.game.AchievementsTest com.blocks.game.RogueTest com.blocks.game.GoldTest com.blocks.game.LabTest com.blocks.game.NotesTest com.blocks.game.JuiceTest com.blocks.game.WavTest com.blocks.game.SaveTest com.blocks.game.UpgradeTest com.blocks.game.FolkTest

#!/usr/bin/env bash
# Plays the Tower with a bot to check balance. Usage: ./balance.sh runs=2000 noise=0.2 shop=smart charm=4
set -euo pipefail
cd "$(dirname "$0")"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac -d "$out" src/com/blocks/game/{Run,Charm,Boss,TowerMap,Cast,Landlord,Upgrade,Shop,Game,Powerups,Awards,Achievements,Rogue,Gold,Lab,Mother,Notes,Juice,Wav,Save,SaveSlot,Json,Rng,Folk}.java tools/Balance.java
java -cp "$out" com.blocks.game.Balance "$@"

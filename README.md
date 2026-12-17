# Blocks

A small Tetris-style game for Android (7.0+), written in plain Java with no dependencies.

## Controls

- Tap: rotate
- Drag left/right: move
- Drag down slowly: soft drop
- Flick down: hard drop

## Build

On Ubuntu 24.04:

```sh
sudo apt install default-jdk aapt apksigner zipalign dalvik-exchange android-framework-res libandroid-23-java
./build.sh
```

The APK is written to `build/Blocks.apk`. A signing key is generated on first build and is git-ignored.
To update an existing install, sign with the same key: `KEYSTORE=/path/to/key.jks ./build.sh`.

## Test

```sh
sudo apt install default-jdk junit4
./test.sh
```

## Format

```sh
npm ci
npm run format
```

## Roadmap

- [x] Effects: line-clear particles, screen shake, combo popups, haptics, sound
- [x] Home screen
- [x] Modes: Sprint, Blitz
- [ ] Modes: Daily, Zen
- [x] 8-bit music, danger mode, 3-2-1-GO countdown
- [ ] Living home screen (drifting pieces or an attract mode)
- [ ] Squishy pieces that squash on landing and tilt when dragged
- [ ] Escalating combo sounds
- [x] Game over animation (stack crumbles, score counts up, awards)
- [x] New high score celebration
- [x] Achievements, unlockable themes, all-time stats
- [ ] Roguelike mode with perks
- [x] Party mode with powerups (numbers live in `Powerups.java`)
- [x] Party mode gags: four-leaf clover, disco, 64-bit mode, Grieg
- [ ] Experiments: gravity flip, boss fights

## Support

Blocks is free, with no paid features. If you enjoy it, you can [buy me a coffee on Ko-fi](https://ko-fi.com/peakears).

[![Support me on Ko-fi](https://img.shields.io/badge/Ko--fi-buy%20me%20a%20coffee-FF5E5B?logo=ko-fi&logoColor=white)](https://ko-fi.com/peakears)

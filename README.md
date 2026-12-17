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
- [ ] Achievements, themes, stats
- [ ] Roguelike mode with perks
- [ ] Experiments: power-ups, gravity flip, boss fights

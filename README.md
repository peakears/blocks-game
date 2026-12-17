# Crescendo Tower

A falling block roguelike for Android: climb a tower and make the song stop.

_Climb a tower. Make the music stop._

Written in plain Java with no dependencies. Runs on Android 7.0 and up.

## Download

**[Get the latest APK](https://github.com/peakears/crescendo-tower/releases/latest)**, then open `Blocks.apk` on your phone. Android will ask you to allow installs from your browser the first time.

## What's in it

- **The Tower**: beat score targets, buy Charms that multiply your points, then fight a boss
- **Classic**: survive as long as you can
- **Sprint**: clear 40 lines, fast
- **Blitz**: top score in 2 minutes
- **Party**: powerups, some of which are traps
- Achievements, including a few secret ones
- Unlockable and seasonal themes, and gold to spend on them
- 8-bit music, sound effects and haptics

## In progress

- **Lab** (hidden dev feature): an experiment where you customize your pieces with bombs, multipliers and extra squares ([#20](https://github.com/peakears/crescendo-tower/pull/20))
- **Assist mode**: see what a placement will score before you make it ([#19](https://github.com/peakears/crescendo-tower/pull/19))

## How to play

|             | Quick play and boss floors | Tower puzzle floors |
| ----------- | -------------------------- | ------------------- |
| Rotate      | Tap                        | Tap                 |
| Move        | Drag left or right         | Drag left or right  |
| Soft drop   | Drag down slowly           | No gravity          |
| Place piece | Flick down to hard drop    | Press **Place**     |

## Docs

- [Roadmap](docs/roadmap.md)
- [Game design](docs/design.md)
- [Story](docs/story.md) (spoilers)

## Development

On Ubuntu 24.04:

```sh
# build (writes build/Blocks.apk)
sudo apt install default-jdk aapt apksigner zipalign dalvik-exchange android-framework-res libandroid-23-java
./build.sh

# unit tests
sudo apt install junit4
./test.sh

# format
npm ci
npm run format
```

A signing key is generated on the first build and is git-ignored. To update an existing install, sign with the same key: `KEYSTORE=/path/to/key.jks ./build.sh`.

Releases are handled by [release-please](https://github.com/googleapis/release-please). Use [conventional commits](https://www.conventionalcommits.org/), then merge the release PR to publish a signed APK.

## Support

Crescendo Tower is free, with no paid features. If you enjoy it, you can [buy me a coffee on Ko-fi](https://ko-fi.com/peakears).

[![Support me on Ko-fi](https://img.shields.io/badge/Ko--fi-buy%20me%20a%20coffee-FF5E5B?logo=ko-fi&logoColor=white)](https://ko-fi.com/peakears)

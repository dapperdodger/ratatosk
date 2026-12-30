# Ratatosk

A light, free game guide reader for the bottom screen of the AYN Thor. Keep a guide open on one screen while you play on the other.

**In development.** Test builds are unfinished and for testing only.

- Free forever: no subscription, ads, accounts or locked features
- Your guides stay on your device and work offline
- No tracking

In Norse myth, Ratatosk is the squirrel that carries messages up and down the world tree.

## Putting it on the Thor's bottom screen

1. Hold Ratatosk's icon on the Thor's home screen.
2. Choose the option for which screen it opens on, and pick the bottom one.
3. Open Ratatosk, then start your game on the top screen.

The Thor remembers this, including after sleep. Touching Ratatosk doesn't pause the game or take its controls.

Ratatosk also runs on other devices with Android 13 or later, but it's only designed for and tested on the Thor.

## Adding a guide

Tap **Import a file** and choose a TXT, HTML or PDF file, or a web page saved by Chrome (MHTML). Ratatosk keeps its own copy, so you can move or delete the original. Pictures in web pages aren't shown yet, so you'll see their descriptions instead.

## Plans

- [Requirements](docs/REQUIREMENTS.md)
- [Implementation plan](docs/IMPLEMENTATION_PLAN.md)

## Building

You need JDK 17 and the Android SDK.

```
./gradlew assembleDebug
```

## License

[GPL-3.0-or-later](LICENSE)

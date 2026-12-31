# Pasingot

**Pasingot** is a free Android fitness app. The name is Bisaya for working up a sweat. It plans workouts around your
goal, fitness level, time and what you have: nothing at all, household things, home equipment, or the outdoors.

### [Download Pasingot for Android](https://github.com/P1-ng/Pasingot/releases/latest/download/Pasingot.apk)

Needs Android 8.0 or newer. [All versions and what changed](https://github.com/P1-ng/Pasingot/releases)

![Pasingot's home screen, workout list, workout timer and workout maker](docs/screens.png)

## What it does

- **Guided workouts** with an animated figure for every move, a quick demo, timers and a spoken coach
- **At home**, with or without equipment. A chair, a backpack or water bottles will do.
- **Flexibility and mobility** sessions, plus separate stretching
- **Outside**: walking, jogging, running and cycling, with GPS distance and pace even when the screen is off
- **Plans that adjust** when you say a workout was too easy or too hard, and that avoid sore areas
- **Watches and rings** through Health Connect, including workouts done without your phone
- **Tracking** for streaks, steps, weight, water and food, Filipino dishes included
- **Reminders** on your workout days

## Install

1. On your phone, tap the download link above.
2. Open the file. If Android asks, allow your browser to install apps.
3. Open Pasingot and answer a few questions.

**Updates:** from version 1.2 on, Pasingot looks here for a new version each time you open it and offers to install it.
Your history stays. Coming from 1.0 or 1.1? Install the newest version once by hand, over the old one.

## Is my download genuine?

Only download Pasingot from this page. The app accepts an update only if it's signed with the maker's private key, which
isn't on GitHub. A changed copy made by someone else can't replace the Pasingot on your phone.

To check an APK yourself, run `apksigner verify --print-certs Pasingot.apk`. The certificate's SHA-256 must be:

```
965bb8d8a79cfe576a1128210e8da38b930e14321a44b7710b186fe0108ea38a
```

## Privacy

What you record stays on your phone. There are no accounts, ads or tracking. The app goes online only to look for and
download updates from this page. Connecting Health Connect is your choice.

Pasingot gives general fitness guidance, not medical advice. Check with a doctor first if you're pregnant, injured or
have a health condition.

## For developers

You're welcome to use, change and share the code, as long as it isn't for profit: see [License](#license). Only the maker can
publish updates to the official app. If you share a changed version, please give it its own name and app ID, so people can
tell the two apart.

Build a debug version with JDK 17, Gradle 9.9 and the Android 36 SDK: `gradle assembleDebug`. It installs beside the real
app as "Test Watch", because it can also play a watch for testing Health Connect: see `FakeWatchActivity` in
`app/src/debug`.

| Change | File in `app/src/main/java/com/pasingot/app/` |
|---|---|
| Moves and their instructions | `data/Exercises.kt` |
| Figure animations | `figure/Animations.kt` |
| Bisaya phrases | `data/Phrases.kt` |
| Foods and calories | `data/Foods.kt` |
| How plans are put together | `domain/PlanBuilder.kt` |
| GPS distance and pace | `domain/Route.kt`, `player/GpsTracker.kt` |
| Watch and ring sync | `health/HealthLink.kt`, `domain/Import.kt` |
| Updates | `update/Updater.kt` |

The maker publishes with `tools/release.ps1`. **Keep the `signing` folder backed up and private.** Without that key, nobody
can update the app on people's phones.

## License

Copyright Ping. Licensed under the [PolyForm Noncommercial License 1.0.0](LICENSE.md).

In short, you can use, change and share Pasingot for any noncommercial purpose, but you can't sell it or make money from it.
If you share it, include the license and its copyright notice. This summary isn't the license; the full text is what counts.

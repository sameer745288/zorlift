![Zorlift. Lift with Zor. Log on Zorlift. Track your workouts and nutrition. A person sits on a bench, lifts a dumbbell and looks at a phone.](.github/banner.png)

# Zorlift

An offline fitness app for Android. It logs your training, plans your week, keeps a food diary with Indian dishes, and works out what to buy for it. There is no account and no server, and the app does not ask for the internet permission, so your data stays on your phone.

**State:** 1.0.0-rc.1, a release candidate. Everything planned for 1.0 is built, and there is no public build yet. The exercises, plans, foods, recipes and meals are drafts that still have to be checked, and a normal release build refuses them until they are.

## What it does

- **Workout:** routines, supersets, sets by weight, reps or time, a rest timer that counts down on the lock screen, swapping an exercise for today or for good, records, history, and a suggestion when a weight has become easy
- **Planner:** weekly plans with a builder, a month view, moving a missed workout, and reminders
- **Nutrition:** daily targets, a diary with 281 foods and your own, water, recipes with step by step cooking and timers
- **Kitchen:** planned meals, what you have at home, a shopping list, and a monthly budget in rupees with your own prices
- **Progress:** weight and measurements, sets per muscle, and a look back at the week
- **Your data:** backup to a file and back, and export to CSV. A backup is not encrypted

It works in light and dark, with large text and with TalkBack.

Zorlift is not a medical device and gives no medical advice.

## Build it

You need JDK 25 and the Android SDK with platform 37.2. Android 8.0 (API 26) is the oldest version the app runs on.

```sh
./gradlew :app:installDebug
```

The debug app installs next to a release build and has its own data.

The checks that run on every push:

```sh
./gradlew spotlessCheck :app:checkReleasePermissions assembleDebug assembleRelease \
  testDebugUnitTest :domain:test lintDebug -Pzorlift.allowDrafts=true --continue
```

`-Pzorlift.allowDrafts=true` lets a release build contain unchecked drafts. Do not give such a build to anyone else.

## Where things are

| Path | What it holds |
| --- | --- |
| `app` | Screens and view models, in Jetpack Compose |
| `designsystem` | Colours, type and shared parts. Knows nothing about training or food |
| `domain` | The rules and the maths, in plain Kotlin |
| `data` | The database, settings and the backup file |
| `catalogue` | Exercises, plans, foods, recipes and meals as JSON, each with its source and review status |
| `tools` | Builds `catalogue/foods.json` from USDA data |

## Sources

Food values come from [USDA FoodData Central](https://fdc.nal.usda.gov/), which is in the public domain. Every item in `catalogue` names its own source. The app lists the libraries and the font it uses under Settings, Open source licences.

## Licence

The code is under the [GNU General Public License, version 3](LICENSE). The name Zorlift and the logo are not part of that licence.

# Snake

Classic Snake for Android (Kotlin + Jetpack Compose). Steer with on-screen arrow buttons, eat the red apples to grow,
and don't hit the walls or yourself. The game speeds up as you score, and your best score is saved on the phone.

- Arrow buttons steer (they fire the instant you touch them). The middle button and tapping the board pause.
- The gear opens settings: sound effects, retro music, haptics, button size, press delay (how long you hold an arrow before it turns) and snake speed.
- The game pauses itself when you leave the app.

## Install on your phone

Every push to `main` builds a fresh APK and posts it to the **android-preview** release in this repo.
Download `Snake-android-preview.apk` there and tap it to install; new builds install over the old one.

## Build locally

`./gradlew :app:assembleDebug` (needs JDK 21 and the Android SDK).

# Snake

Classic Snake for Android (Kotlin + Jetpack Compose). Swipe to steer, eat the red apples to grow,
and don't hit the walls or yourself. The game speeds up as you score, and your best score is saved on the phone.

- Tap the board to start, pause, or play again.
- The game pauses itself when you leave the app.

## Install on your phone

Every push to `main` builds a fresh APK and posts it to the **android-preview** release in this repo.
Download `Snake-android-preview.apk` there and tap it to install; new builds install over the old one.

## Build locally

`./gradlew :app:assembleDebug` (needs JDK 21 and the Android SDK).

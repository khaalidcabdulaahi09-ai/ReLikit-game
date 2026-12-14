# ReLikit v0.1.0

Test build: the app opens, shows the ReLikit logo (splash), then the city scene.
Movement, camera turning and 3D come in the next phases.

- Kotlin + Jetpack Compose, package `com.relikit.game`
- Build: GitHub Actions (`.github/workflows/build.yml`) -> download the APK from the run's Artifacts (`ReLikit-v0.1.0-debug-apk`).
- Local build: `gradle assembleDebug` (JDK 17, Android SDK 34)

## Roadmap
1. v0.1.0 - APK builds, splash + city view (this version)
2. v0.2.0 - 3D city, player model, walking (joystick)
3. v0.3.0 - Camera rotation (look in any direction)
4. v0.4.0 - Cars, bikes, helicopter, HUD, multiplayer

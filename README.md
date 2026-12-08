# Defender
An Android app that leaves blocked apps and sites as soon as they open, including sites inside other apps' built-in browsers.

- `core`: the rules, in plain Kotlin. Everything app-specific is in `Hardcoded.kt`.
- `app`: screen detection, blocking and settings.

Needs Android 10 or newer. Building needs JDK 21 and the Android SDK.

```bash
./gradlew :core:test
./gradlew :app:installDebug
```

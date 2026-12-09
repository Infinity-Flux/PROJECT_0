# Android app

This standalone Android Studio/Gradle project wraps the ASCII-video converter in a native Android UI. It uses Android's built-in `MediaMetadataRetriever` and video codecs, so it does not need Python, OpenCV, external storage permissions, or a network connection at runtime.

## Build

Open this `android-app/` directory in Android Studio (JDK 17), or run from the repository root:

```bash
cd android-app
gradle :app:assembleDebug
```

The installable debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Select a video through Android's document picker, choose an ASCII character width from 24–140, convert, and export the sampled animation as `.ascii`.

The app samples at most 120 frames to keep export size and memory use bounded. Video access is via Android's system picker and files are processed locally.

## GitHub Actions release APK

The release workflow is intentionally not included in this branch. See [`GITHUB_ACTIONS_RELEASE.md`](GITHUB_ACTIONS_RELEASE.md) for the workflow contents and instructions for adding it at `.github/workflows/android-release.yml`. Once committed, push a version tag such as `v1.0.0` to build and attach the APK to a GitHub Release.

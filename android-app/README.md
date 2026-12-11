# Android app

This standalone Android Studio/Gradle project wraps the ASCII-video converter in a native Android UI. It uses Android's built-in `MediaMetadataRetriever` and video codecs, so it does not need Python, OpenCV, external storage permissions, or a network connection at runtime.

## Build

Open this `android-app/` directory in Android Studio (JDK 17), or run from the repository root:

```bash
cd android-app
gradle :app:assembleDebug
```

The installable debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Select a video through Android's document picker, choose an ASCII character width from 24–140, convert, play or scrub the animated ASCII preview, and export the animation as `.ascii` or as a playable MP4.

The app samples at most 120 frames to keep export size and memory use bounded. Video access is via Android's system picker and files are processed locally. MP4 export uses Android's built-in AVC encoder; it does not depend on Python or FFmpeg, and the exported ASCII animation does not include source audio. The Android UI uses Material theming and includes the ASCII Videos logo asset.

The Python CLI dependencies are managed separately from the Android app. From the repository root, install them in a virtual environment with `python -m pip install -e '.[test]'`, or install runtime dependencies only with `python -m pip install -r requirements.txt`.

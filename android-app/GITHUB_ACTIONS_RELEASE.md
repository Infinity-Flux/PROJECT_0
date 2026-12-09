The APK release workflow belongs at `.github/workflows/android-release.yml`. It is intentionally not included in this branch.

Add the following file to the repository to build and publish an installable debug APK whenever a version tag (`v*`) is pushed:

```yaml
name: Android APK Release

on:
  push:
    tags:
      - 'v*'
  workflow_dispatch:

permissions:
  contents: write

jobs:
  release:
    runs-on: ubuntu-latest
    steps:
      - name: Check out source
        uses: actions/checkout@v4

      - name: Set up Java
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.9'

      - name: Build APK
        run: gradle -p android-app :app:assembleDebug

      - name: Verify APK exists
        run: test -s android-app/app/build/outputs/apk/debug/app-debug.apk

      - name: Publish APK to GitHub Release
        uses: softprops/action-gh-release@v2
        with:
          tag_name: ${{ github.ref_name }}
          name: ASCII Video ${{ github.ref_name }}
          files: android-app/app/build/outputs/apk/debug/app-debug.apk
          generate_release_notes: true
```

Then push the workflow commit followed by a version tag:

```bash
git tag v1.0.0
git push origin v1.0.0
```

The repository's Actions setting must allow workflows to create releases; the workflow requests `contents: write`. A debug APK is signed with the standard debug key and is intended for testing/direct installation, not Play Store distribution. For production distribution, configure a protected signing key using GitHub Actions secrets.

# Run ASCII Video Generator on Termux (Android, no root)

This guide runs the application with Termux's own Python, NumPy, and OpenCV packages. **You do not need root, a Python virtual environment, or a pip install of this project.** Running from the checkout avoids pip trying to resolve, build, or duplicate native libraries.

## 1. Install Termux

Install Termux from a trusted source such as F-Droid or the official Termux GitHub releases. Avoid mixing Termux and its plugins from different sources; their signatures must match.

Open Termux and update its package index:

```bash
pkg update
pkg upgrade
```

## 2. Install system packages

Install Python, Git, NumPy, and OpenCV from Termux:

```bash
pkg install python git python-numpy opencv
```

Some Termux repository versions may use different package names or may not provide OpenCV for your device/repository. Check availability with:

```bash
pkg search numpy
pkg search opencv
```

Use the package names shown by your configured Termux repositories. Do not try to replace missing Termux native packages with `pip install opencv-python`; standard PyPI OpenCV wheels are generally not built for Termux's Android environment.

Verify the modules are importable before continuing:

```bash
python -c 'import numpy, cv2; print("NumPy", numpy.__version__); print("OpenCV", cv2.__version__)'
```

If this command fails, resolve the Termux package/import issue before running the app; the project cannot decode video without OpenCV and does not bundle separate copies of these libraries.

## 3. Get the project

Clone the repository and enter its root directory:

```bash
git clone https://github.com/Infinity-Flux/PROJECT_0.git
cd PROJECT_0
```

If you already have the project, `cd` to the directory containing `ascii_video/` and `pyproject.toml`.

## 4. Run directly — no pip install

Run commands from the project root so Python finds the local `ascii_video` package. On this Termux path, use `python -m ascii_video` instead of the installed `av` shortcut:

```bash
python -m ascii_video --help
python -m ascii_video play --help
python -m ascii_video convert --help
python -m ascii_video play /path/to/video.mp4 --width 50
```

The CLI also supports concise aliases and options: `p` means `play`, `c` means `convert`, `-w` is `--width`, and `-f` is `--fps`:

```bash
python -m ascii_video p /path/to/video.mp4 -w 50 -f 15
```

Interactive playback uses ANSI truecolor when stdout is a compatible TTY. Use `--no-color` for monochrome output, or tune contrast and edge detail to improve legibility:

```bash
python -m ascii_video p /path/to/video.mp4 -w 50 --color
python -m ascii_video p /path/to/video.mp4 -w 50 --no-color
python -m ascii_video p /path/to/video.mp4 -w 50 --contrast 1.3 --detail 0.6
```

Color playback requires ANSI truecolor support. If the terminal does not support it or output is redirected, playback is emitted without color escape sequences. Reduce width on a phone if frames wrap, scroll, or play too slowly; widths around 35–60 are a useful starting point.

## 5. Export ASCII animation or rendered MP4

Convert a video to a portable UTF-8 `.ascii` animation and companion JSON metadata, then play the export:

```bash
mkdir -p output
python -m ascii_video c /path/to/video.mp4 -o output/demo.ascii -w 50 -f 12
python -m ascii_video p output/demo.ascii
```

The output files are `output/demo.ascii` and `output/demo.ascii.json`. Text exports are silent; replay them at a different rate with `-f` if desired:

```bash
python -m ascii_video p output/demo.ascii -f 15
```

You can also render the colored ASCII characters into an MP4:

```bash
python -m ascii_video c /path/to/video.mp4 -o output/demo.mp4 -w 50 -f 12
```

MP4 output requires an OpenCV build with an available `mp4v` encoder. Termux codec support varies by repository and device; if OpenCV cannot open an encoder, the command reports an error. MP4 exports contain no audio. Rendering can use substantial CPU and storage on a phone, so start with a modest width and frame rate.

## 6. Access videos in shared Android storage (optional)

To access files under Android shared storage, grant Termux storage access when prompted:

```bash
termux-setup-storage
```

Approve the Android permission prompt, then use a path such as:

```bash
python -m ascii_video p ~/storage/shared/Movies/sample.mp4 --width 50
```

Storage permission is optional if the video is already in Termux's private home directory. No root permission is needed.

## Why not `pip install -r requirements-termux.txt`?

The Termux instructions are for running directly from the project checkout with the native Termux packages. The requirements file is informational; do not install it with pip. Installing the project with pip is also unnecessary on this path and can cause pip to manage NumPy/OpenCV separately from Termux's native packages. Run `python -m ascii_video` from the project root instead.

## Troubleshooting

### `No module named numpy` or `No module named cv2`

Install the missing package through `pkg`, then verify imports again:

```bash
pkg search numpy
pkg search opencv
pkg install python-numpy opencv
python -c 'import numpy, cv2; print(numpy.__version__, cv2.__version__)'
```

If OpenCV is not available in your configured repository for your Android/Termux version, video input will not work until a compatible Termux OpenCV package is available. If video playback works but MP4 export says no encoder is available, your OpenCV build likely lacks an MP4-capable encoder; use `.ascii` export or a compatible OpenCV package instead.

### `python -m ascii_video` cannot find the package

Check your current directory:

```bash
pwd
ls ascii_video
```

Change directory to the project root, which contains the `ascii_video/` folder, and run the command again.

### Cannot open the video

The file path may be incorrect, Android storage permission may be missing, or the video codec may not be supported by this OpenCV build. Check the path and try a common codec/container available on your device.

### Display is too large or slow

Reduce the character width and/or playback frame rate:

```bash
python -m ascii_video p ~/storage/shared/Movies/sample.mp4 -w 40 -f 12
```

You can also lower `--detail` (or set it to `0`) if image processing is too slow. Make sure the terminal has enough columns to avoid line wrapping.

## Summary

- Install Python, NumPy, and OpenCV with Termux `pkg`.
- Run from the repository root with `python -m ascii_video ...`; `p`/`c`, `-w`, `-f`, and `-o` are available shortcuts.
- Use `--no-color` if ANSI truecolor playback is not wanted or supported.
- `.ascii` exports include JSON metadata; rendered `.mp4` export requires an available OpenCV MP4 encoder and contains no audio.
- Do not use pip to install the project or `requirements-termux.txt` on this Termux path.
- No root access, pip dependency installation, or virtual environment is required.

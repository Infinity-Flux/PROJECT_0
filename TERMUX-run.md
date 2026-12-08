# Run ASCII Video Generator on Termux (Android, no root)

This guide runs the application with Termux's own Python, NumPy, and OpenCV packages. **You do not need root, a Python virtual environment, or a pip install of this project.** Running from the checkout also avoids the `--no-deps` requirements-file error on some Termux pip versions.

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

Run commands from the project root so Python finds the local `ascii_video` package:

```bash
python -m ascii_video --help
python -m ascii_video play /path/to/video.mp4 --width 60
```

Convert a video to an ASCII animation and JSON metadata, then play the export:

```bash
mkdir -p output
python -m ascii_video convert /path/to/video.mp4 --output output/demo.ascii --width 60
python -m ascii_video play output/demo.ascii
```

The output files are `output/demo.ascii` and `output/demo.ascii.json`. Start with a modest width (for example 40–60) on a phone terminal. ASCII playback is silent.

## 5. Access videos in shared Android storage (optional)

To access files under Android shared storage, grant Termux storage access when prompted:

```bash
termux-setup-storage
```

Approve the Android permission prompt, then use a path such as:

```bash
python -m ascii_video play ~/storage/shared/Movies/sample.mp4 --width 50
```

Storage permission is optional if the video is already in Termux's private home directory. No root permission is needed.

## Why not `pip install -r requirements-termux.txt`?

The previous Termux instructions put the pip global option `--no-deps` inside a requirements file. Some Termux pip versions parse that entry as a package requirement and fail with `Invalid requirement: --no-deps`. The corrected Termux instructions no longer ask pip to install the application. `requirements-termux.txt` is retained only as a note and contains no pip directives. The regular `requirements.txt` remains for conventional pip-based environments and is not intended for this Termux workflow.

If you do want to install the Python package metadata in a Termux environment, `python -m pip install --no-deps .` is the command-line form of that option, but it is unnecessary for running the application and may invoke build tooling. Running `python -m ascii_video` from the repository root is the recommended setup.

## Troubleshooting

### `No module named numpy` or `No module named cv2`

Install the missing package through `pkg`, then verify imports again:

```bash
pkg search numpy
pkg search opencv
pkg install python-numpy opencv
python -c 'import numpy, cv2; print(numpy.__version__, cv2.__version__)'
```

If OpenCV is not available in your configured repository for your Android/Termux version, video input will not work until a compatible Termux OpenCV package is available. Export playback for `.ascii` files does not decode video, but the application currently imports OpenCV and NumPy as runtime modules.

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
python -m ascii_video play ~/storage/shared/Movies/sample.mp4 --width 40 --fps 12
```

Make sure the terminal has enough columns to avoid line wrapping.

## Summary

- Install Python, NumPy, and OpenCV with Termux `pkg`.
- Run from the repository root with `python -m ascii_video ...`.
- Do not use the pip-managed `requirements.txt` on this Termux path.
- No root access, pip dependency installation, or virtual environment is required.

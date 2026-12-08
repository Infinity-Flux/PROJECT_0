# ASCII VIDEO GENERATOR

> **Turn moving pictures into living text.**  
> A small, silent Python command-line tool for converting ordinary video into terminal-friendly ASCII animation.

```text
   ▄▀▀▀▄  ASCII VIDEO
  █ ◉ ◉ █  frames → characters → motion
   ▀▄▄▄▀
```

## What it does

- **Play** a video directly in your terminal.
- **Convert** videos into portable UTF-8 `.ascii` animations with companion JSON metadata.
- **Replay exports** later without the original video.
- Tune output width, playback rate, character ramp, and terminal-cell aspect correction.

The first release is intentionally silent. Video format support depends on the codecs available in your OpenCV installation.

## Quick start — pip-managed dependencies

Install into a virtual environment using pip-managed NumPy and OpenCV:

```bash
python -m venv .venv
# macOS/Linux
source .venv/bin/activate
# Windows PowerShell
.venv\\Scripts\\Activate.ps1

python -m pip install -e '.[video]'
```

Alternatively, `python -m pip install -r requirements.txt` installs the runtime libraries. If compatible versions are already installed in the active environment, pip reuses them; it only downloads dependencies that are missing or outside the declared version ranges.

## Termux / Android — use Termux's local libraries

Do not install `requirements.txt` in this setup: that file allows pip to manage NumPy and OpenCV. Instead, install the libraries using Termux's package manager, then use a virtual environment that can see Termux's packages. Package names and availability can vary between Termux repositories/releases; check with `pkg search` if one of these names is unavailable.

```bash
pkg update
pkg install python python-numpy opencv

# Confirm both modules are visible to Termux's Python
python -c 'import numpy, cv2; print("NumPy", numpy.__version__); print("OpenCV", cv2.__version__)'

# Expose those Termux-installed modules inside the project environment
python -m venv --system-site-packages .venv
source .venv/bin/activate

# Installs this app without pip resolving or replacing its dependencies
python -m pip install -r requirements-termux.txt
```

`requirements-termux.txt` uses `--no-deps`, so pip does not create separate NumPy/OpenCV installations for the app. It relies on the modules visible to the active Python environment. If the Termux packages are missing or incompatible, install/fix them through `pkg`; this setup intentionally will not replace them with pip wheels. Build tooling such as setuptools may still be installed in an isolated build environment, but NumPy and OpenCV are not build dependencies.

## Play a video

```bash
python -m ascii_video play path/to/input.mp4 --width 100
```

## Convert and replay

```bash
python -m ascii_video convert path/to/input.mp4 --output output/demo.ascii --width 100
python -m ascii_video play output/demo.ascii
```

The export creates `output/demo.ascii.json` alongside the animation. See every option with:

```bash
python -m ascii_video --help
python -m ascii_video play --help
```

## Controls & options

| Option | Applies to | Description |
| --- | --- | --- |
| `--width N` | `play`, `convert` | Character columns in each frame (default: 100). |
| `--fps N` | `play`, `convert` | Override source frame rate; otherwise source FPS is used, with a 24 FPS fallback. |
| `--ramp TEXT` | `play`, `convert` | Brightness characters from darkest to brightest. |
| `--cell-aspect N` | `play`, `convert` | Character-cell height/width correction (default: 0.5). |
| `--output FILE` | `convert` | Destination `.ascii` file; companion metadata is written as `FILE.json`. |

For example, `--ramp ' .#'` uses a deliberately simple three-character ramp. Use a terminal with enough columns and rows for your chosen frame size; reduce `--width` if the display wraps or scrolls.

## How it works

Each decoded BGR video frame is converted to grayscale, resized to the requested character width while accounting for terminal character proportions, and mapped to a brightness ramp. Playback is paced to the effective frame rate. The versioned text export stores frame blocks; its JSON companion records the frame rate, dimensions, ramp, separator, and frame count.

OpenCV releases the video handle when processing ends, including on errors. During interactive playback, the cursor is restored after normal completion or interruption.

## Development

```bash
python -m pip install -e '.[test]'
python -m pytest
```

Tests use generated NumPy frames and do not depend on a real video codec. If you add a codec fixture, document its source and license in `tests/fixtures/README.md`.

## Limitations

- No audio is included in playback or exports.
- OpenCV codec support varies by platform and package build; an unsupported or unreadable video is reported as an error.
- Terminal fonts, dimensions, and ANSI support affect playback appearance. Non-interactive output is emitted without screen-clearing escape sequences.
- ASCII exports are UTF-8 text plus JSON metadata, not a compressed video format.

## Project layout

```text
ascii_video/   application modules
 tests/        deterministic unit tests
 examples/     usage examples
 output/       local exports (ignored by Git)
```

---

*PROJECT_0 · ASCII motion, one character at a time.*

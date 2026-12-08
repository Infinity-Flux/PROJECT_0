# ASCII VIDEO GENERATOR

> **Turn moving pictures into living text.**
> A silent Python CLI that converts video into more legible ASCII art, with ANSI color in compatible terminals and rendered MP4 export.

## Quick start

```bash
python -m venv .venv
source .venv/bin/activate  # macOS/Linux
python -m pip install -e '.[test]'
```

On Termux, run from the project directory using Termux packages and Python; see [TERMUX-run.md](TERMUX-run.md). No pip install is needed for the Termux path.

## Short commands

Install the project to enable the `av` command (or use `python -m ascii_video`):

```bash
av p input.mp4 -w 80                 # play, width 80
av c input.mp4 -o output/ascii.mp4 -f 15  # colored ASCII-rendered MP4 at 15 FPS
av c input.mp4 -o output/clip.ascii -f 12 # text animation and JSON metadata
av p output/clip.ascii -f 20        # replay text export at custom playback FPS
```

Command aliases: `p` = `play`, `c` = `convert`; `-w`, `-f`, and `-o` are short forms for width, FPS, and output. Without installing the package, substitute `python -m ascii_video` for `av`.

## Color, detail, and readability

Interactive playback uses ANSI truecolor when stdout is a compatible TTY; piped output remains plain text. The MP4 exporter draws the ASCII characters into a colored video frame, so the resulting `.mp4` can be viewed in an ordinary video player.

```bash
av p input.mp4 -w 80 --color
av p input.mp4 -w 80 --no-color
av c input.mp4 -o output/bright.mp4 -w 90 -f 24 --contrast 1.3 --detail 0.6
```

`--contrast` stretches luminance and `--detail` enhances local edges to help preserve recognizable outlines. They cannot recover detail absent from the source; very small widths discard structure. Try widths around 70–120 on desktop and 35–60 on a phone, then adjust. Characters run from dark to bright using the default ramp; use `--ramp ' .#'` for a simple palette.

## Options

```text
play/p INPUT [--width/-w N] [--fps/-f N] [--ramp/-r TEXT]
             [--contrast N] [--detail N] [--color/--no-color]
convert/c INPUT --output/-o FILE [same image and FPS options]
```

The `--fps` setting controls playback pacing, `.ascii` metadata, and the MP4 stream rate. MP4 output resamples by dropping or repeating source frames to keep approximately the original duration. MP4 encoding requires an OpenCV build with an available `mp4v` encoder; Termux codec support may differ by repository/device. If the writer cannot open, the CLI reports an actionable error. Audio is not copied.

## Tests

```bash
python -m pytest
```

The conversion and resampling tests use generated frames; no external video fixture is required.

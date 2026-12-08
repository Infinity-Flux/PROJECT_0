"""Command-line interface for ASCII video."""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

from .config import DEFAULT_RAMP, Settings
from .convert import frame_to_ascii
from .errors import AsciiVideoError
from .export import read_animation, write_animation
from .playback import play_frames
from .terminal import terminal_size
from .video import VideoReader, effective_fps


def _positive_float(value: str) -> float:
    try:
        number = float(value)
    except ValueError as exc:
        raise argparse.ArgumentTypeError("must be a number") from exc
    if number <= 0:
        raise argparse.ArgumentTypeError("must be greater than zero")
    return number


def _settings_options(parser: argparse.ArgumentParser) -> None:
    parser.add_argument("--width", type=int, default=Settings().width, help="output width in characters (default: %(default)s)")
    parser.add_argument("--fps", type=_positive_float, help="playback/export frame rate; defaults to the source rate")
    parser.add_argument("--ramp", default=DEFAULT_RAMP, help="characters ordered from dark to bright")
    parser.add_argument("--cell-aspect", type=_positive_float, default=Settings().cell_aspect, help="terminal character height/width correction (default: %(default)s)")


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="ascii_video",
        description="Convert videos into silent, terminal-friendly ASCII animations.",
        epilog="Playback looks best in a terminal with enough columns and rows for the selected output size.",
    )
    commands = parser.add_subparsers(dest="command", required=True)
    play = commands.add_parser("play", help="play a video or exported .ascii animation")
    play.add_argument("input", type=Path, help="video file or ASCII export")
    _settings_options(play)
    convert = commands.add_parser("convert", help="convert a video to .ascii plus companion JSON metadata")
    convert.add_argument("input", type=Path, help="source video file")
    convert.add_argument("--output", type=Path, required=True, help="destination .ascii file")
    _settings_options(convert)
    return parser


def _make_settings(args: argparse.Namespace) -> Settings:
    try:
        return Settings(width=args.width, fps=args.fps, ramp=args.ramp, cell_aspect=args.cell_aspect)
    except ValueError as exc:
        raise AsciiVideoError(str(exc)) from exc


def _warn_terminal(width: int, height: int | None = None) -> None:
    columns, rows = terminal_size()
    if columns < width or (height is not None and rows < height):
        print(
            f"Note: terminal is {columns}x{rows}; output may exceed its dimensions. "
            "Use a larger terminal or reduce --width.",
            file=sys.stderr,
        )


def _run(args: argparse.Namespace) -> None:
    settings = _make_settings(args)
    if args.command == "play" and args.input.suffix.lower() == ".ascii":
        frames, metadata = read_animation(args.input)
        fps = settings.fps if settings.fps is not None else metadata["fps"]
        _warn_terminal(metadata["width"], metadata["height"])
        play_frames(frames, fps)
        return

    if not args.input.is_file():
        raise AsciiVideoError(f"input file not found: {args.input}")

    with VideoReader(args.input) as video:
        fps = effective_fps(settings.fps, video.fps)
        frames = (frame_to_ascii(frame, settings) for frame in video.frames())
        if args.command == "play":
            _warn_terminal(settings.width)
            play_frames(frames, fps)
        else:
            converted = list(frames)
            if not converted:
                raise AsciiVideoError("video contains no decodable frames")
            metadata = {
                "fps": fps,
                "width": len(converted[0][0]) if converted[0] else 0,
                "height": len(converted[0]),
                "ramp": settings.ramp,
                "frame_count": len(converted),
            }
            write_animation(args.output, converted, metadata)
            print(f"Saved {len(converted)} frames to {args.output} (metadata: {args.output}.json)")


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    try:
        _run(args)
    except (AsciiVideoError, OSError, ValueError) as exc:
        print(f"ascii_video: error: {exc}", file=sys.stderr)
        return 2
    except KeyboardInterrupt:
        print("\nascii_video: playback interrupted", file=sys.stderr)
        return 130
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

"""Command-line interface for ASCII video."""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

from .config import DEFAULT_RAMP, Settings
from .convert import frame_to_ascii, frame_to_ascii_image
from .errors import AsciiVideoError, ExportError
from .export import read_animation, write_animation
from .mp4 import write_ascii_mp4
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
    parser.add_argument("-w", "--width", type=int, default=Settings().width, help="output width in characters")
    parser.add_argument("-f", "--fps", type=_positive_float, help="playback/export frame rate; defaults to source rate")
    parser.add_argument("-r", "--ramp", default=DEFAULT_RAMP, help="brightness characters ordered from dark to bright")
    parser.add_argument("--cell-aspect", type=_positive_float, default=Settings().cell_aspect, help="terminal character height/width correction")
    parser.add_argument("--contrast", type=_positive_float, default=Settings().contrast, help="luminance contrast enhancement (default: 1.15)")
    parser.add_argument("--detail", type=float, default=Settings().detail, help="edge detail enhancement from 0 to 3 (default: 0.35)")
    parser.add_argument("--color", action=argparse.BooleanOptionalAction, default=True, help="use ANSI truecolor in interactive playback (default)")


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="av",
        description="Convert videos into colored, detailed ASCII animations.",
        epilog="Short commands: `av p movie.mp4` to play; `av c movie.mp4 -o output/movie.mp4` to render/export.",
    )
    commands = parser.add_subparsers(dest="command", required=True)
    play = commands.add_parser("play", aliases=["p"], help="play a video or exported .ascii animation")
    play.add_argument("input", type=Path, help="video file or ASCII export")
    _settings_options(play)
    convert = commands.add_parser("convert", aliases=["c"], help="export ASCII animation (.ascii) or rendered video (.mp4)")
    convert.add_argument("input", type=Path, help="source video file")
    convert.add_argument("-o", "--output", type=Path, required=True, help="destination .ascii or .mp4 file")
    _settings_options(convert)
    return parser


def _make_settings(args: argparse.Namespace) -> Settings:
    try:
        return Settings(width=args.width, fps=args.fps, ramp=args.ramp, cell_aspect=args.cell_aspect, contrast=args.contrast, detail=args.detail)
    except ValueError as exc:
        raise AsciiVideoError(str(exc)) from exc


def _warn_terminal(width: int, height: int | None = None) -> None:
    columns, rows = terminal_size()
    if columns < width or (height is not None and rows < height):
        print(f"Note: terminal is {columns}x{rows}; output may exceed its dimensions. Reduce --width.", file=sys.stderr)


def _run(args: argparse.Namespace) -> None:
    settings = _make_settings(args)
    command = "play" if args.command in ("play", "p") else "convert"
    if command == "play" and args.input.suffix.lower() == ".ascii":
        frames, metadata = read_animation(args.input)
        _warn_terminal(metadata["width"], metadata["height"])
        play_frames(frames, settings.fps or metadata["fps"], color=args.color)
        return
    if not args.input.is_file():
        raise AsciiVideoError(f"input file not found: {args.input}")

    with VideoReader(args.input) as video:
        fps = effective_fps(settings.fps, video.fps)
        if command == "play":
            _warn_terminal(settings.width)
            frames = (frame_to_ascii(frame, settings, color=args.color) for frame in video.frames())
            play_frames(frames, fps, color=args.color)
            return

        suffix = args.output.suffix.lower()
        if suffix == ".mp4":
            count = write_ascii_mp4(args.output, video.frames(), effective_fps(settings.fps, video.fps), fps, settings)
            print(f"Rendered {count} ASCII frames at {fps:g} FPS to {args.output}")
        elif suffix == ".ascii":
            converted = [frame_to_ascii(frame, settings) for frame in video.frames()]
            if not converted:
                raise AsciiVideoError("video contains no decodable frames")
            metadata = {"fps": fps, "width": len(converted[0][0]), "height": len(converted[0]), "ramp": settings.ramp, "frame_count": len(converted)}
            write_animation(args.output, converted, metadata)
            print(f"Saved {len(converted)} frames to {args.output} (metadata: {args.output}.json)")
        else:
            raise ExportError("output filename must end in .ascii or .mp4")


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    try:
        _run(args)
    except (AsciiVideoError, OSError, ValueError) as exc:
        print(f"av: error: {exc}", file=sys.stderr)
        return 2
    except KeyboardInterrupt:
        print("\nav: playback interrupted", file=sys.stderr)
        return 130
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

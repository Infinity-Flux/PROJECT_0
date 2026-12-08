import pytest

from ascii_video.cli import build_parser, main
from ascii_video.config import Settings


def test_play_parser_accepts_expected_options_and_alias():
    args = build_parser().parse_args(["p", "movie.mp4", "-w", "80", "-f", "15"])
    assert args.command == "p"
    assert args.width == 80
    assert args.fps == 15


def test_short_convert_alias_accepts_mp4_destination():
    args = build_parser().parse_args(["c", "movie.mp4", "-o", "out.mp4", "-f", "12"])
    assert args.command == "c"
    assert str(args.output) == "out.mp4"
    assert args.fps == 12


def test_invalid_settings_are_rejected():
    for kwargs in ({"width": 0}, {"fps": 0}, {"ramp": "x"}, {"detail": 4}):
        with pytest.raises(ValueError):
            Settings(**kwargs)


def test_missing_video_reports_concise_error(tmp_path, capsys):
    result = main(["play", str(tmp_path / "missing.mp4")])
    assert result == 2
    assert "input file not found" in capsys.readouterr().err


def test_invalid_cli_width_returns_error(capsys):
    result = main(["play", "movie.mp4", "--width", "0"])
    assert result == 2
    assert "width must be greater than zero" in capsys.readouterr().err


def test_help_is_available(capsys):
    with pytest.raises(SystemExit) as exc:
        main(["--help"])
    assert exc.value.code == 0
    assert "convert" in capsys.readouterr().out

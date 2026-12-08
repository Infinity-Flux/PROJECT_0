import pytest

from ascii_video.cli import build_parser, main
from ascii_video.config import Settings


def test_play_parser_accepts_expected_options():
    args = build_parser().parse_args(["play", "movie.mp4", "--width", "80", "--fps", "15"])
    assert args.command == "play"
    assert args.width == 80
    assert args.fps == 15


def test_invalid_settings_are_rejected():
    for kwargs in ({"width": 0}, {"fps": 0}, {"ramp": "x"}):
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

import pytest

from ascii_video.errors import ExportError
from ascii_video.export import read_animation, write_animation


def test_animation_round_trip(tmp_path):
    frames = [[" .#", "#.."], ["###", "   "]]
    metadata = {"fps": 12.5, "ramp": " .#"}
    target = tmp_path / "sample.ascii"
    write_animation(target, frames, metadata)
    loaded, loaded_metadata = read_animation(target)
    assert loaded == frames
    assert loaded_metadata["fps"] == 12.5
    assert loaded_metadata["width"] == 3
    assert loaded_metadata["height"] == 2
    assert loaded_metadata["frame_count"] == 2
    assert loaded_metadata["separator"] == "[frame NNNNNN]"


def test_bad_header_is_rejected(tmp_path):
    target = tmp_path / "bad.ascii"
    target.write_text("not an animation\n", encoding="utf-8")
    (tmp_path / "bad.ascii.json").write_text('{"format_version":1}', encoding="utf-8")
    with pytest.raises(ExportError):
        read_animation(target)


def test_inconsistent_frames_are_rejected(tmp_path):
    with pytest.raises(ExportError):
        write_animation(tmp_path / "bad.ascii", [["##"], ["#"]], {"fps": 24})

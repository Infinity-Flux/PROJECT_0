import numpy as np
import pytest

from ascii_video.config import Settings
from ascii_video.convert import frame_to_ascii, frame_to_ascii_image
from ascii_video.errors import ConversionError


def test_known_grayscale_values_map_dark_to_light():
    image = np.array([[0, 127, 255]], dtype=np.uint8)
    assert frame_to_ascii(image, Settings(width=3, ramp=" .#", cell_aspect=1, contrast=1, detail=0)) == [" .#"]


def test_conversion_resizes_to_requested_dimensions():
    image = np.zeros((2, 4), dtype=np.uint8)
    result = frame_to_ascii(image, Settings(width=8, ramp=".#", cell_aspect=0.5))
    assert len(result) == 2
    assert all(len(row) == 8 for row in result)


def test_small_frames_still_have_one_row_and_column():
    result = frame_to_ascii(np.array([[255]], dtype=np.uint8), Settings(width=1, ramp=".#"))
    assert result == ["#"]


def test_invalid_frame_is_rejected():
    with pytest.raises(ConversionError):
        frame_to_ascii(np.array([]))


def test_ansi_color_is_added_when_requested():
    image = np.array([[[0, 0, 255], [0, 255, 0]]], dtype=np.uint8)
    rows = frame_to_ascii(image, Settings(width=2, cell_aspect=1), color=True)
    assert "\033[38;2;255;0;0m" in rows[0]
    assert "\033[38;2;0;255;0m" in rows[0]
    assert rows[0].endswith("\033[0m")


def test_ascii_image_has_expected_video_frame_shape():
    image = np.zeros((2, 4, 3), dtype=np.uint8)
    result = frame_to_ascii_image(image, Settings(width=4, cell_aspect=0.5), cell_width=8, cell_height=16)
    assert result.shape == (16, 32, 3)

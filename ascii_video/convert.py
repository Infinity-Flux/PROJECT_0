"""Convert image frames into detailed ASCII characters and color."""

from __future__ import annotations

import cv2
import numpy as np

from .config import Settings
from .errors import ConversionError


def _prepare(frame: np.ndarray, settings: Settings):
    if not isinstance(frame, np.ndarray) or frame.size == 0:
        raise ConversionError("frame must be a non-empty NumPy array")
    if frame.ndim == 2:
        gray = frame
        color = cv2.cvtColor(frame, cv2.COLOR_GRAY2BGR)
    elif frame.ndim == 3 and frame.shape[2] == 3:
        color = frame
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
    elif frame.ndim == 3 and frame.shape[2] == 4:
        color = cv2.cvtColor(frame, cv2.COLOR_BGRA2BGR)
        gray = cv2.cvtColor(frame, cv2.COLOR_BGRA2GRAY)
    else:
        raise ConversionError("frame must be grayscale, BGR, or BGRA")

    source_height, source_width = gray.shape
    if source_width < 1 or source_height < 1:
        raise ConversionError("frame dimensions must be positive")
    target_height = max(1, round(source_height / source_width * settings.width * settings.cell_aspect))
    size = (settings.width, target_height)
    interpolation = cv2.INTER_AREA if settings.width < source_width else cv2.INTER_LINEAR
    gray = cv2.resize(gray, size, interpolation=interpolation)
    color = cv2.resize(color, size, interpolation=interpolation)

    # Stretch luminance contrast and add a restrained unsharp/edge pass. This
    # makes silhouettes and fine structures more legible without changing color.
    gray_float = gray.astype(np.float32)
    gray_float = (gray_float - 127.5) * settings.contrast + 127.5
    if settings.detail:
        blur = cv2.GaussianBlur(gray_float, (0, 0), 1.0)
        gray_float += settings.detail * (gray_float - blur)
    gray = np.clip(gray_float, 0, 255).astype(np.uint8)
    return gray, color


def _characters(gray: np.ndarray, ramp: str) -> list[str]:
    indices = np.rint(gray.astype(np.float32) * (len(ramp) - 1) / 255.0).astype(np.int32)
    return ["".join(ramp[index] for index in row) for row in indices]


def frame_to_ascii(frame: np.ndarray, settings: Settings | None = None, *, color: bool = False) -> list[str]:
    """Convert BGR/grayscale input to rows; optional ANSI truecolor per glyph."""
    settings = settings or Settings()
    gray, colors = _prepare(frame, settings)
    rows = _characters(gray, settings.ramp)
    if not color:
        return rows
    result: list[str] = []
    for y, row in enumerate(rows):
        pieces = []
        for x, char in enumerate(row):
            blue, green, red = (int(value) for value in colors[y, x])
            pieces.append(f"\033[38;2;{red};{green};{blue}m{char}")
        result.append("".join(pieces) + "\033[0m")
    return result


def frame_to_ascii_image(frame: np.ndarray, settings: Settings | None = None, *, cell_width: int = 8, cell_height: int = 16) -> np.ndarray:
    """Render a colored ASCII frame as a BGR image suitable for MP4 writing."""
    settings = settings or Settings()
    gray, colors = _prepare(frame, settings)
    rows = _characters(gray, settings.ramp)
    height, width = gray.shape
    canvas = np.zeros((height * cell_height, width * cell_width, 3), dtype=np.uint8)
    font = cv2.FONT_HERSHEY_SIMPLEX
    scale = min(cell_width / 15.0, cell_height / 28.0) * 1.8
    thickness = max(1, round(scale * 1.5))
    for y, row in enumerate(rows):
        baseline = y * cell_height + int(cell_height * 0.8)
        for x, char in enumerate(row):
            if char == " ":
                continue
            color = tuple(int(v) for v in colors[y, x])
            cv2.putText(canvas, char, (x * cell_width, baseline), font, scale, color, thickness, cv2.LINE_AA)
    return canvas

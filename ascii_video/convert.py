"""Convert image frames into rows of ASCII characters."""

from __future__ import annotations

import cv2
import numpy as np

from .config import Settings
from .errors import ConversionError


def frame_to_ascii(frame: np.ndarray, settings: Settings | None = None) -> list[str]:
    """Convert a BGR or grayscale array to ASCII; ramp runs dark to bright."""
    settings = settings or Settings()
    if not isinstance(frame, np.ndarray) or frame.size == 0:
        raise ConversionError("frame must be a non-empty NumPy array")
    if frame.ndim == 2:
        gray = frame
    elif frame.ndim == 3 and frame.shape[2] == 3:
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
    elif frame.ndim == 3 and frame.shape[2] == 4:
        gray = cv2.cvtColor(frame, cv2.COLOR_BGRA2GRAY)
    else:
        raise ConversionError("frame must be grayscale, BGR, or BGRA")
    source_height, source_width = gray.shape
    target_height = max(1, round(source_height / source_width * settings.width * settings.cell_aspect))
    resized = cv2.resize(gray, (settings.width, target_height), interpolation=cv2.INTER_AREA if settings.width < source_width else cv2.INTER_LINEAR)
    indices = np.rint(resized.astype(np.float32) * (len(settings.ramp) - 1) / 255.0).astype(np.int32)
    return ["".join(settings.ramp[index] for index in row) for row in indices]

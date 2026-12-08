"""OpenCV-backed video input."""

from __future__ import annotations

from collections.abc import Iterator
from pathlib import Path

import cv2
import numpy as np

from .errors import VideoError


class VideoReader:
    """Context-managed frame reader which always releases the OpenCV handle."""

    def __init__(self, path: str | Path):
        self.path = Path(path)
        self._capture = None
        self.fps = 0.0
        self.width = 0
        self.height = 0

    def __enter__(self) -> "VideoReader":
        if not self.path.is_file():
            raise VideoError(f"input file not found: {self.path}")
        self._capture = cv2.VideoCapture(str(self.path))
        if not self._capture.isOpened():
            self._capture.release()
            self._capture = None
            raise VideoError(f"cannot open video (unsupported codec or unreadable file): {self.path}")
        self.fps = float(self._capture.get(cv2.CAP_PROP_FPS))
        self.width = int(self._capture.get(cv2.CAP_PROP_FRAME_WIDTH))
        self.height = int(self._capture.get(cv2.CAP_PROP_FRAME_HEIGHT))
        return self

    def frames(self) -> Iterator[np.ndarray]:
        if self._capture is None:
            raise VideoError("video reader is not open")
        while True:
            ok, frame = self._capture.read()
            if not ok:
                break
            yield frame

    def __exit__(self, exc_type, exc, traceback) -> None:
        if self._capture is not None:
            self._capture.release()
            self._capture = None


def effective_fps(override: float | None, source_fps: float) -> float:
    """Choose a valid override/source rate, falling back to 24 FPS."""
    if override is not None:
        if override <= 0:
            raise ValueError("FPS must be greater than zero")
        return float(override)
    if np.isfinite(source_fps) and source_fps > 0:
        return float(source_fps)
    return 24.0

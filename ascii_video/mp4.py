"""Render ASCII video frames into MP4 using OpenCV's available encoder."""

from __future__ import annotations

import math
from pathlib import Path
from collections.abc import Iterable

import cv2
import numpy as np

from .config import Settings
from .convert import frame_to_ascii_image
from .errors import ExportError


def write_ascii_mp4(path: str | Path, source_frames: Iterable[np.ndarray], source_fps: float, output_fps: float, settings: Settings) -> int:
    """Write a colored ASCII-rendered MP4 and resample frames to output_fps.

    The resampler uses the latest decoded source frame at each output timestamp.
    It keeps the approximate input duration while dropping or repeating frames.
    """
    target = Path(path)
    if output_fps <= 0 or source_fps <= 0:
        raise ExportError("source and output FPS must be greater than zero")
    writer = None
    written = 0
    try:
        target.parent.mkdir(parents=True, exist_ok=True)
        for source_index, frame in enumerate(source_frames):
            if writer is None:
                rendered = frame_to_ascii_image(frame, settings)
                height, width = rendered.shape[:2]
                writer = cv2.VideoWriter(str(target), cv2.VideoWriter_fourcc(*"mp4v"), float(output_fps), (width, height))
                if not writer.isOpened():
                    writer.release()
                    writer = None
                    raise ExportError("OpenCV could not open an MP4 encoder; install/enable an MP4-capable OpenCV build")
            else:
                rendered = frame_to_ascii_image(frame, settings)

            frame_end = (source_index + 1) / source_fps
            while written / output_fps < frame_end:
                writer.write(rendered)
                written += 1
        if written == 0:
            raise ExportError("video contains no decodable frames")
    except OSError as exc:
        raise ExportError(f"could not write MP4: {exc}") from exc
    finally:
        if writer is not None:
            writer.release()
    return written

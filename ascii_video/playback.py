"""Terminal frame pacing and playback."""

from __future__ import annotations

import sys
import time
from collections.abc import Iterable

from .terminal import clear_screen, cursor_visibility, supports_ansi


def play_frames(frames: Iterable[list[str]], fps: float, *, stream=None, sleep=time.sleep) -> None:
    """Render frames at a steady cadence and restore cursor state on exit."""
    if fps <= 0:
        raise ValueError("FPS must be greater than zero")
    stream = stream or sys.stdout
    ansi = supports_ansi(stream)
    if ansi:
        stream.write(cursor_visibility(False))
    interval = 1.0 / fps
    try:
        for frame in frames:
            started = time.monotonic()
            if ansi:
                stream.write(clear_screen())
            stream.write("\n".join(frame) + "\n")
            stream.flush()
            remaining = interval - (time.monotonic() - started)
            if remaining > 0:
                sleep(remaining)
    finally:
        if ansi:
            stream.write(cursor_visibility(True))
            stream.flush()

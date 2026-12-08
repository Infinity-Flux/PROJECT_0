"""Terminal frame pacing and playback."""

from __future__ import annotations

import sys
import time
from collections.abc import Iterable

from .terminal import clear_screen, cursor_visibility, supports_ansi


def play_frames(frames: Iterable[list[str]], fps: float, *, stream=None, sleep=time.sleep, color: bool = True) -> None:
    """Render frames at a steady cadence; ANSI colors only on capable TTYs."""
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
            if not color or not ansi:
                frame = [_strip_ansi(row) for row in frame]
            stream.write("\n".join(frame) + "\n")
            stream.flush()
            remaining = interval - (time.monotonic() - started)
            if remaining > 0:
                sleep(remaining)
    finally:
        if ansi:
            stream.write(cursor_visibility(True))
            stream.flush()


def _strip_ansi(text: str) -> str:
    import re
    return re.sub(r"\033\[[0-9;]*m", "", text)

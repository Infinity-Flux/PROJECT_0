"""Terminal frame pacing and playback."""

from __future__ import annotations

import re
import sys
import time
from collections.abc import Iterable

from .terminal import clear_screen, cursor_visibility, supports_ansi


_ANSI_HOME = "\033[H"


def play_frames(frames: Iterable[list[str]], fps: float, *, stream=None, sleep=time.sleep, color: bool = True) -> None:
    """Render complete frames in one write at a steady cadence.

    On ANSI terminals, clear only before the first frame and return to the
    home position for subsequent frames. Repainting in place avoids the
    clear-then-draw flicker caused by clearing the screen for every frame.
    """
    if fps <= 0:
        raise ValueError("FPS must be greater than zero")
    stream = stream or sys.stdout
    ansi = supports_ansi(stream)
    if ansi:
        stream.write(cursor_visibility(False))
    interval = 1.0 / fps
    try:
        for frame_number, frame in enumerate(frames):
            started = time.monotonic()
            rendered = "\n".join(frame) + "\n"
            if not color or not ansi:
                rendered = _strip_ansi(rendered)

            # Compose control sequences and all rows together so each frame
            # reaches the stream with a single write rather than row-by-row.
            if ansi:
                prefix = clear_screen() if frame_number == 0 else _ANSI_HOME
                rendered = prefix + rendered
            stream.write(rendered)
            stream.flush()
            remaining = interval - (time.monotonic() - started)
            if remaining > 0:
                sleep(remaining)
    finally:
        if ansi:
            stream.write(cursor_visibility(True))
            stream.flush()


def _strip_ansi(text: str) -> str:
    return re.sub(r"\033\[[0-9;]*m", "", text)

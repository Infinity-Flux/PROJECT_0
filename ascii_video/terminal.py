"""Terminal sizing and ANSI helpers."""

from __future__ import annotations

import os
import shutil


def terminal_size() -> tuple[int, int]:
    size = shutil.get_terminal_size(fallback=(80, 24))
    return size.columns, size.lines


def supports_ansi(stream) -> bool:
    return bool(getattr(stream, "isatty", lambda: False)()) and os.environ.get("TERM", "") not in ("", "dumb")


def clear_screen() -> str:
    return "\033[2J\033[H"


def cursor_visibility(visible: bool) -> str:
    return "\033[?25h" if visible else "\033[?25l"

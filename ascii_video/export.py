"""Versioned UTF-8 ASCII animation serialization."""

from __future__ import annotations

import json
import re
from pathlib import Path
from typing import Any

from .errors import ExportError

MAGIC = "# ASCII-VIDEO v1"
FRAME_RE = re.compile(r"^\[frame (\d{6,})\]$")


def metadata_path(path: str | Path) -> Path:
    path = Path(path)
    return Path(f"{path}.json")


def write_animation(path: str | Path, frames: list[list[str]], metadata: dict[str, Any]) -> None:
    """Write frame blocks and the companion metadata JSON document."""
    target = Path(path)
    if not frames:
        raise ExportError("cannot export an animation with no frames")
    expected_width = len(frames[0][0]) if frames[0] else 0
    expected_height = len(frames[0])
    if any(len(frame) != expected_height or any(len(row) != expected_width for row in frame) for frame in frames):
        raise ExportError("all frames must have the same non-empty dimensions")
    data = dict(metadata)
    data.update({
        "format_version": 1,
        "separator": "[frame NNNNNN]",
        "fps": float(data.get("fps", 24.0)),
        "width": expected_width,
        "height": expected_height,
        "frame_count": len(frames),
    })
    try:
        target.parent.mkdir(parents=True, exist_ok=True)
        with target.open("w", encoding="utf-8", newline="\n") as handle:
            handle.write(MAGIC + "\n")
            for index, frame in enumerate(frames):
                handle.write(f"[frame {index:06d}]\n")
                handle.write("\n".join(frame) + "\n")
        metadata_path(target).write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    except OSError as exc:
        raise ExportError(f"could not write animation: {exc}") from exc


def read_animation(path: str | Path) -> tuple[list[list[str]], dict[str, Any]]:
    """Load a .ascii file and validate its companion JSON and frame blocks."""
    source = Path(path)
    try:
        content = source.read_text(encoding="utf-8").splitlines()
        metadata = json.loads(metadata_path(source).read_text(encoding="utf-8"))
    except OSError as exc:
        raise ExportError(f"could not read animation or metadata: {exc}") from exc
    except json.JSONDecodeError as exc:
        raise ExportError(f"invalid animation metadata: {exc}") from exc
    if not content or content[0] != MAGIC:
        raise ExportError("unsupported or malformed ASCII animation header")
    if not isinstance(metadata, dict) or metadata.get("format_version") != 1:
        raise ExportError("unsupported animation metadata version")
    frames: list[list[str]] = []
    current: list[str] | None = None
    for line in content[1:]:
        if FRAME_RE.fullmatch(line):
            if current is not None:
                frames.append(current)
            current = []
        elif current is None:
            if line:
                raise ExportError("unexpected text before first frame")
        else:
            current.append(line)
    if current is not None:
        frames.append(current)
    if not frames or any(not frame for frame in frames):
        raise ExportError("animation contains no frames or an empty frame")
    width, height = len(frames[0][0]), len(frames[0])
    if any(len(frame) != height or any(len(row) != width for row in frame) for frame in frames):
        raise ExportError("animation frames have inconsistent dimensions")
    if metadata.get("frame_count") != len(frames) or metadata.get("width") != width or metadata.get("height") != height:
        raise ExportError("animation dimensions or frame count do not match metadata")
    fps = metadata.get("fps")
    if not isinstance(fps, (int, float)) or fps <= 0:
        raise ExportError("metadata FPS must be greater than zero")
    return frames, metadata

"""Validated application settings and shared defaults."""

from dataclasses import dataclass

# A conventional luminance ramp gives a more stable dark-to-light progression.
DEFAULT_RAMP = " .'`^\",:;Il!i~+_-?][}{1)(|/tfjrxnuvczXYUJCLQ0OZmwqpdbkhao*#MW&8%B@$"
DEFAULT_WIDTH = 100
DEFAULT_FPS = 24.0
DEFAULT_CELL_ASPECT = 0.5


@dataclass(frozen=True)
class Settings:
    width: int = DEFAULT_WIDTH
    fps: float | None = None
    ramp: str = DEFAULT_RAMP
    cell_aspect: float = DEFAULT_CELL_ASPECT
    contrast: float = 1.15
    detail: float = 0.35

    def __post_init__(self) -> None:
        if self.width <= 0:
            raise ValueError("width must be greater than zero")
        if self.fps is not None and self.fps <= 0:
            raise ValueError("FPS must be greater than zero")
        if len(self.ramp) < 2:
            raise ValueError("ramp must contain at least two characters")
        if "\n" in self.ramp or "\r" in self.ramp:
            raise ValueError("ramp must not contain newline characters")
        if self.cell_aspect <= 0:
            raise ValueError("cell aspect correction must be greater than zero")
        if self.contrast <= 0:
            raise ValueError("contrast must be greater than zero")
        if not 0 <= self.detail <= 3:
            raise ValueError("detail must be between 0 and 3")

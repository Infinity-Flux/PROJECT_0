"""Validated application settings and shared defaults."""

from dataclasses import dataclass

DEFAULT_RAMP = " .'`^\",:;Il!i><~+_-?][}{1)(|\\/*tfjrxnuvczXYUJCLQ0OZmwqpdbkhao*#MW&8%B@$"
DEFAULT_WIDTH = 100
DEFAULT_FPS = 24.0
DEFAULT_CELL_ASPECT = 0.5


@dataclass(frozen=True)
class Settings:
    width: int = DEFAULT_WIDTH
    fps: float | None = None
    ramp: str = DEFAULT_RAMP
    cell_aspect: float = DEFAULT_CELL_ASPECT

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

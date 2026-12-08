"""Application-specific exceptions shown as concise CLI errors."""


class AsciiVideoError(Exception):
    """Base class for expected user-facing errors."""


class VideoError(AsciiVideoError):
    """A video could not be opened or decoded."""


class ConversionError(AsciiVideoError):
    """A frame could not be converted."""


class ExportError(AsciiVideoError):
    """An ASCII animation could not be read or written."""

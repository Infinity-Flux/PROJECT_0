import numpy as np

from ascii_video.config import Settings
from ascii_video.mp4 import write_ascii_mp4


class FakeWriter:
    def __init__(self):
        self.frames = []
        self.released = False

    def write(self, frame):
        self.frames.append(frame)

    def isOpened(self):
        return True

    def release(self):
        self.released = True


def test_mp4_resampler_uses_custom_fps_and_releases_writer(monkeypatch, tmp_path):
    writer = FakeWriter()
    monkeypatch.setattr("ascii_video.mp4.cv2.VideoWriter", lambda *args: writer)
    monkeypatch.setattr("ascii_video.mp4.cv2.VideoWriter_fourcc", lambda *args: 0)
    frames = [np.zeros((2, 2, 3), dtype=np.uint8) for _ in range(4)]
    count = write_ascii_mp4(tmp_path / "out.mp4", frames, source_fps=20, output_fps=10, settings=Settings(width=2))
    assert count == 2
    assert len(writer.frames) == 2
    assert writer.released

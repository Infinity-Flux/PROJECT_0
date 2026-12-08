from ascii_video.playback import play_frames
from ascii_video.terminal import clear_screen, cursor_visibility


class RecordingTTY:
    def __init__(self):
        self.writes = []
        self.flushes = 0

    def isatty(self):
        return True

    def write(self, text):
        self.writes.append(text)

    def flush(self):
        self.flushes += 1


def test_playback_writes_each_complete_frame_once_and_repaints_in_place(monkeypatch):
    monkeypatch.setenv("TERM", "xterm")
    stream = RecordingTTY()

    play_frames([["ab", "cd"], ["ef", "gh"]], 30, stream=stream, sleep=lambda _: None)

    assert stream.writes == [
        cursor_visibility(False),
        clear_screen() + "ab\ncd\n",
        "\033[Hef\ngh\n",
        cursor_visibility(True),
    ]
    assert stream.flushes == 3


def test_non_tty_playback_writes_frame_as_single_plain_text(monkeypatch):
    monkeypatch.setenv("TERM", "dumb")

    class NonTTY(RecordingTTY):
        def isatty(self):
            return False

    stream = NonTTY()
    play_frames([["\033[31mred\033[0m", "plain"]], 30, stream=stream, sleep=lambda _: None)

    assert stream.writes == ["red\nplain\n"]
    assert stream.flushes == 1

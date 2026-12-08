# Examples

Run commands from the repository root after installing the dependencies:

```bash
# Play a source video at a 100-character width
python -m ascii_video play path/to/input.mp4 --width 100

# Export frames and companion metadata to output/demo.ascii and output/demo.ascii.json
python -m ascii_video convert path/to/input.mp4 --output output/demo.ascii --width 100

# Replay the export without the original video
python -m ascii_video play output/demo.ascii
```

A short custom brightness ramp is useful when experimenting: `--ramp ' .#'`. Characters are ordered from dark to bright. Playback is silent and works best in a terminal large enough for the selected output width and resulting frame height.

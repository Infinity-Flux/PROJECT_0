# Examples

```bash
# Play with color in an interactive terminal
av p path/to/input.mp4 -w 80

# Export a colored ASCII-rendered MP4 at 15 FPS
av c path/to/input.mp4 -o output/demo.mp4 -w 80 -f 15

# Export portable text frames and metadata
av c path/to/input.mp4 -o output/demo.ascii -w 80 -f 15
av p output/demo.ascii -f 24
```

Use `--no-color` for monochrome terminal playback, `--contrast 1.3` to increase luminance contrast, and `--detail 0.6` to emphasize edges. Color display requires a terminal supporting ANSI truecolor. MP4 output requires an OpenCV build with an MP4 encoder; generated MP4s are silent.

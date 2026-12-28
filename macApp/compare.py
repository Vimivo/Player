"""Compare the local AVKit preview with VLC. AVKit readiness and clock are sampled, not frame drops."""
import argparse
import os
from pathlib import Path
import re
import statistics
import subprocess
import sys
import tempfile
import time

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
from compare_macos_vlc import measure_vlc, process_sample


def preview(binary, clip, root):
    trace = root / "clock"
    env = dict(os.environ, VIMIVO_BENCHMARK="1", VIMIVO_NATIVE_TRACE="1")
    with trace.open("w") as log, subprocess.Popen(
        [binary, "--volume=0", clip.resolve()], stdout=log, stderr=log, env=env
    ) as player:
        try:
            deadline = time.monotonic() + 30
            while "NATIVE_CLOCK" not in trace.read_text():
                if time.monotonic() > deadline or player.poll() is not None:
                    raise RuntimeError("Playback did not start")
                time.sleep(.1)
            time.sleep(6)
            before = process_sample(player.pid)
            cpu, rss = [], []
            for _ in range(10):
                time.sleep(1)
                after = process_sample(player.pid)
                cpu.append(100 * (after[1] - before[1]) / (after[0] - before[0]))
                rss.append(after[2])
                before = after
            positions = [int(x) for x in re.findall(r"^NATIVE_CLOCK \w+ (\d+)", trace.read_text(), re.M)]
            if not positions or positions[-1] - positions[0] < 15000:
                raise RuntimeError("Playback stalled or ended early")
            return statistics.median(cpu), max(cpu), statistics.median(rss), max(rss)
        finally:
            player.terminate()
            try:
                player.wait(timeout=5)
            except subprocess.TimeoutExpired:
                player.kill()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("clips", nargs="+", type=Path)
    args = parser.parse_args()
    app = Path(__file__).resolve().parent / "build/VimivoNative.app/Contents/MacOS/VimivoNative"
    vlc = Path("/Applications/VLC.app/Contents/MacOS/VLC")
    print("clip,player,cpu_median_pct,cpu_peak_pct,rss_median_mib,rss_peak_mib", flush=True)
    for clip in args.clips:
        if not clip.is_file():
            parser.error("Local media required")
        with tempfile.TemporaryDirectory(dir="/tmp") as folder:
            root = Path(folder)
            for name in ("AVKit", "VLC"):
                metrics = preview(app, clip, root) if name == "AVKit" else measure_vlc(vlc, clip.resolve(), root / name, 10, 6)
                print(clip.suffix, name, *(round(n, 2) for n in metrics), sep=",", flush=True)

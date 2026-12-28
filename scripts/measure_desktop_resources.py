#!/usr/bin/env python3
"""Measure a packaged Vimivo process with an isolated library on macOS or Linux."""

import argparse
import os
from pathlib import Path
import re
import shlex
import statistics
import subprocess
import sys
import tempfile
import time


def process_sample(pid):
    result = subprocess.check_output(
        ["ps", "-p", str(pid), "-o", "time=,rss="],
        text=True,
    ).split()
    seconds = 0.0
    if sys.platform.startswith("linux"):
        fields = Path(f"/proc/{pid}/stat").read_text().rsplit(")", 1)[1].split()
        seconds = (int(fields[11]) + int(fields[12])) / os.sysconf("SC_CLK_TCK")
    else:
        for field in result[0].split(":"):
            seconds = seconds * 60 + float(field)
    return time.monotonic(), seconds, int(result[1]) / 1024


def progress(log):
    rows = re.findall(r"^VIMIVO_PROGRESS (\w+) (\d+) (-?\d+)$", log, re.MULTILINE)
    if not rows or rows[-1][0] != "Playing":
        raise RuntimeError("Missing progress or playback stopped")
    return tuple(map(int, rows[-1][1:]))


def check_progress(before, after):
    if after[0] <= before[0] or (before[1] >= 0 and after[1] <= before[1]):
        raise RuntimeError(f"Playback clock or video presentation stalled (position_ms, frames) {before} -> {after}")


def measure(binary, args, home, sample_count, warmup_seconds=6):
    home.mkdir()
    log_path = home / "vimivo.log"
    env = dict(os.environ)
    env.update(
        JAVA_TOOL_OPTIONS=f"{env.get('JAVA_TOOL_OPTIONS', '')} {shlex.quote('-Duser.home=' + str(home))}",
        XDG_DATA_HOME=str(home / "data"),
        XDG_CACHE_HOME=str(home / "cache"),
        VIMIVO_STARTUP_TRACE="1",
        VIMIVO_BENCHMARK="1",
    )
    with log_path.open("w") as log:
        with subprocess.Popen([str(binary), *args], stdout=log, stderr=subprocess.STDOUT, env=env) as player:
            try:
                marker = {"idle": "interactive=", "audio": "audioStarted=", "video": "videoPresented="}[home.name]
                deadline = time.monotonic() + 45
                while marker not in log_path.read_text():
                    if player.poll() is not None or time.monotonic() >= deadline:
                        raise RuntimeError(f"Vimivo did not reach {marker.rstrip('=')}")
                    time.sleep(0.1)
                time.sleep(warmup_seconds)
                if args:
                    last = progress(log_path.read_text())

                previous = process_sample(player.pid)
                cpu, rss = [], []
                for _ in range(sample_count):
                    time.sleep(1)
                    current = process_sample(player.pid)
                    if args:
                        updated = progress(log_path.read_text())
                        check_progress(last, updated)
                        last = updated
                    elapsed, core_seconds = (current[i] - previous[i] for i in (0, 1))
                    cpu.append(100 * core_seconds / elapsed)
                    rss.append(current[2])
                    previous = current
            finally:
                if player.poll() is None:
                    player.terminate()
                    try:
                        player.wait(timeout=6)
                    except subprocess.TimeoutExpired:
                        player.kill()
                        player.wait()
    return statistics.median(cpu), max(cpu), statistics.median(rss), max(rss)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--binary", type=Path, required=True)
    parser.add_argument("--audio", type=Path, required=True, help="local audio fixture at least 20 seconds long")
    parser.add_argument("--video", type=Path, required=True, help="local video fixture at least 20 seconds long")
    parser.add_argument("--samples", type=int, default=10, help="one-second samples per scenario")
    parser.add_argument("--warmup", type=int, default=6, help="seconds to wait before sampling")
    args = parser.parse_args()
    for path in (args.binary, args.audio, args.video):
        if not path.is_file():
            parser.error(f"{path} is missing")
    if args.samples < 1:
        parser.error("--samples must be positive")
    if args.warmup < 0:
        parser.error("--warmup must be nonnegative")

    print("CPU percent uses 100% per core. RSS is resident memory in MiB.", flush=True)
    with tempfile.TemporaryDirectory(prefix="vimivo-profile-") as directory:
        for name, launch in (
            ("idle", []),
            ("audio", ["--volume=0", str(args.audio.resolve())]),
            ("video", ["--volume=0", str(args.video.resolve())]),
        ):
            cpu, cpu_peak, rss, rss_peak = measure(
                args.binary.resolve(), launch, Path(directory) / name, args.samples, args.warmup,
            )
            print(f"{name}: CPU median {cpu:.1f}%, peak {cpu_peak:.1f}%, RSS median {rss:.0f} MiB, peak {rss_peak:.0f} MiB",
                  flush=True)


if __name__ == "__main__":
    main()

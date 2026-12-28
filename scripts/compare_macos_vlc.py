#!/usr/bin/env python3
"""Paired process samples for a local Vimivo build and the installed VLC 3 macOS GUI.

Use long, local reference clips. Keep both windows unobstructed. oldrc listens only
on a private Unix socket. The VLC clock check does not verify visible video pixels.
"""
import argparse
from contextlib import closing
import os
from pathlib import Path
import re
import socket
import statistics
import subprocess
import tempfile
import time

from measure_desktop_resources import measure, process_sample


def playback_second(client):
    client.sendall(b"get_time\n")
    reply = bytearray()
    deadline = time.monotonic() + 3
    while len(reply) < 16384 and time.monotonic() < deadline:
        data = client.recv(4096)
        if not data:
            break
        reply.extend(data)
        match = re.search(rb"(?m)^(?:> )?(\d+)\r?\n", reply)
        if match:
            return int(match[1])
    raise RuntimeError("VLC did not report playback time")


def measure_vlc(binary, clip, home, samples, warmup):
    home.mkdir(mode=0o700)
    address = str(home / "rc")
    args = [str(binary), "--ignore-config", "--no-media-library", "--no-metadata-network-access",
            "--extraintf=oldrc", "--rc-fake-tty", "--rc-unix=" + address, "--gain=0", "--no-video-title-show"]
    if clip:
        args.append(str(clip))
    with (home / "vlc.log").open("w") as log, subprocess.Popen(
        args, env=dict(os.environ, HOME=str(home)), stdout=log, stderr=log,
    ) as player, closing(socket.socket(socket.AF_UNIX)) as client:
        try:
            client.settimeout(3)
            deadline = time.monotonic() + 30
            while True:
                try:
                    client.connect(address)
                    break
                except (FileNotFoundError, ConnectionRefusedError):
                    if player.poll() is not None or time.monotonic() > deadline:
                        raise RuntimeError("VLC 3 did not open the private oldrc socket")
                    time.sleep(0.1)
            if clip:
                while playback_second(client) < 1:
                    if time.monotonic() > deadline:
                        raise RuntimeError("VLC did not start playback")
                    time.sleep(0.2)
            time.sleep(warmup)
            start = playback_second(client) if clip else 0
            previous = process_sample(player.pid)
            cpu, rss = [], []
            for _ in range(samples):
                time.sleep(1)
                current = process_sample(player.pid)
                cpu.append(100 * (current[1] - previous[1]) / (current[0] - previous[0]))
                rss.append(current[2])
                previous = current
            if clip and playback_second(client) - start < max(1, samples - 1):
                raise RuntimeError("VLC stopped or stalled during sampling")
            return statistics.median(cpu), max(cpu), statistics.median(rss), max(rss)
        finally:
            if player.poll() is None:
                player.terminate()
                try:
                    player.wait(timeout=6)
                except subprocess.TimeoutExpired:
                    player.kill()
                    player.wait()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--binary", required=True, type=Path)
    parser.add_argument("--vlc", type=Path, default=Path("/Applications/VLC.app/Contents/MacOS/VLC"))
    parser.add_argument("--audio", required=True, type=Path)
    parser.add_argument("--video", required=True, type=Path)
    parser.add_argument("--scenario", choices=("idle", "audio", "video", "all"), default="all")
    parser.add_argument("--runs", type=int, default=2)
    parser.add_argument("--samples", type=int, default=10)
    parser.add_argument("--warmup", type=int, default=6)
    args = parser.parse_args()
    if min(args.runs, args.samples, args.warmup) < 1:
        parser.error("runs, samples and warmup must be positive")
    if not all(path.is_file() for path in (args.vlc, args.binary, args.audio, args.video)):
        parser.error("Every input must be a local file")
    print("run,scenario,player,cpu_median_pct,cpu_peak_pct,rss_median_mib,rss_peak_mib", flush=True)
    for run in range(args.runs):
        for name, clip in (("idle", None), ("audio", args.audio.resolve()), ("video", args.video.resolve())):
            if args.scenario not in ("all", name):
                continue
            order = ("VLC", "Vimivo") if run % 2 else ("Vimivo", "VLC")
            for player in order:
                with tempfile.TemporaryDirectory(dir="/tmp", prefix="player-") as root:
                    home = Path(root) / name
                    if player == "VLC":
                        metrics = measure_vlc(args.vlc.resolve(), clip, home, args.samples, args.warmup)
                    else:
                        launch = ["--volume=0", str(clip)] if clip else []
                        metrics = measure(args.binary.resolve(), launch, home, args.samples, args.warmup)
                    print(run + 1, name, player, *(f"{x:.2f}" for x in metrics), sep=",", flush=True)


if __name__ == "__main__":
    main()

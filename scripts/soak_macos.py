"""Measure a local packaged Vimivo build using a single long video on macOS."""
import argparse
import csv
import os
from pathlib import Path
import shlex
import subprocess
import tempfile
import time

from measure_desktop_resources import check_progress, process_sample, progress


def resources(pid):
    threads = subprocess.check_output(["ps", "-M", "-p", str(pid), "-o", "pid="])
    files = subprocess.check_output(["lsof", "-nP", "-p", str(pid), "-Ff"])
    return len(threads.splitlines()) - 1, sum(line[1:].isdigit() for line in files.splitlines() if line.startswith(b"f"))


def run(binary, video, seconds, output):
    with tempfile.TemporaryDirectory(prefix="vimivo-soak-") as root, output.open("x") as result:
        home = Path(root)
        log = home / "events"
        env = dict(os.environ, JAVA_TOOL_OPTIONS=shlex.quote("-Duser.home=" + root),
                   VIMIVO_STARTUP_TRACE="1", VIMIVO_BENCHMARK="1",
                   XDG_DATA_HOME=str(home / "data"), XDG_CACHE_HOME=str(home / "cache"))
        env.pop("VIMIVO_SMOKE_CAPTURE_DIR", None)
        writer = csv.writer(result)
        writer.writerow(["elapsed_s", "position_ms", "presented", "cpu_pct", "rss_mib", "threads", "open_fds"])
        with log.open("w") as events, subprocess.Popen(
            [str(binary), "--volume=0", str(video)], env=env, stdout=events, stderr=subprocess.STDOUT,
        ) as player:
            try:
                print("player", player.pid, flush=True)
                deadline = time.monotonic() + 90
                while "VIMIVO_STARTUP videoPresented=" not in log.read_text():
                    if time.monotonic() > deadline or player.poll() is not None:
                        raise RuntimeError("No visible frame within 90 seconds")
                    time.sleep(0.5)
                last = progress(log.read_text())
                if last[1] < 1:
                    raise RuntimeError("Native frame counter required")
                start, cpu, _ = process_sample(player.pid)
                previous = start
                stalls = 0
                while previous - start < seconds:
                    time.sleep(max(5, min(15, seconds - (previous - start))))
                    current = progress(log.read_text())
                    try:
                        check_progress(last, current)
                    except RuntimeError as error:
                        if current[0] <= last[0]:
                            raise
                        stalls += 1
                        print(error, flush=True)
                    now, total, rss = process_sample(player.pid)
                    writer.writerow([round(now-start, 2), *current, round((total-cpu)*100/(now-previous), 2),
                                     round(rss, 2), *resources(player.pid)])
                    result.flush()
                    last, previous, cpu = current, now, total
                if current[0] < seconds * 980:
                    raise RuntimeError("Insufficient playback time")
                if stalls:
                    raise RuntimeError(f"Video presentation stalled in {stalls} sampling intervals")
            finally:
                if player.poll() is None:
                    player.terminate()
                    try:
                        player.wait(timeout=8)
                    except subprocess.TimeoutExpired:
                        player.kill()
                        player.wait()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("binary", "video", "output"):
        parser.add_argument("--" + key, required=True, type=Path)
    parser.add_argument("--seconds", type=int, default=7200)
    args = parser.parse_args()
    if args.seconds < 15 or not args.video.is_file() or not args.binary.is_file():
        parser.error("Provide a local executable, video and duration of at least 15 seconds")
    run(args.binary.resolve(), args.video.resolve(), args.seconds, args.output)

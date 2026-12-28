"""Run after installDist against a disposable local PostgreSQL database."""
import concurrent.futures
import json
import os
import socket
import subprocess
import time
import urllib.request
from contextlib import contextmanager
from pathlib import Path
from urllib.parse import urlparse

server = Path(__file__).resolve().parents[2] / "build/install/server/bin/server"


@contextmanager
def instance():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    env = dict(os.environ, KIBORD_LOCAL_ARENA="true", KIBORD_STANDBY="true",
               PORT=str(port), APP_ENV="dev", KIBORD_ROLE="main")
    proc = subprocess.Popen([server], env=env)
    try:
        yield proc, f"http://127.0.0.1:{port}/health"
    finally:
        if proc.poll() is None:
            proc.terminate()
            proc.wait(timeout=25)


def healthy(url):
    try:
        with urllib.request.urlopen(url, timeout=3) as response:
            data = json.load(response)
            return data["db"] == "true" and data["arena"] == "2"
    except OSError:
        return False


def ready(proc, url):
    for _ in range(100):
        if healthy(url):
            return
        assert proc.poll() is None, "arena exited"
        time.sleep(.2)
    raise RuntimeError("arena did not become ready")


if __name__ == "__main__":
    if os.environ.get("APP_ENV") != "dev" or urlparse(os.environ["DB_URL"].removeprefix("jdbc:")).hostname != "127.0.0.1":
        raise SystemExit("use a disposable local test database")
    with instance() as (primary, first):
        ready(primary, first)
        with instance() as (standby, second):
            for _ in range(20):
                time.sleep(.2)
                assert standby.poll() is None and not healthy(second)
            assert healthy(first)
            primary.terminate()
            primary.wait(timeout=25)
            ready(standby, second)
            with concurrent.futures.ThreadPoolExecutor(12) as pool:
                assert all(pool.map(healthy, [second] * 96))
            print("Single owner, promotion and 96 health requests passed")

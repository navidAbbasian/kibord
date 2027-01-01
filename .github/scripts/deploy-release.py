"""Publish only the tested main revision. Never log the private webhook URL."""
import http.client
import json
import os
from pathlib import Path
import re
import subprocess
import time

def health():
    conn = http.client.HTTPSConnection("play.filamid.ir", timeout=12)
    try:
        conn.request("GET", "/health", headers={"Cache-Control": "no-cache"})
        response = conn.getresponse()
        if response.status == 200:
            info = json.load(response)
            if isinstance(info, dict) and info.get("status") == "ok":
                return info
    except (OSError, ValueError, http.client.HTTPException):
        pass
    finally:
        conn.close()
    return {}

def idle(info):
    return info.get("status") == "ok" and all(
        str(info.get(k)) == "0" for k in ("activeTables", "playingUsers")
    )

def git(*args):
    return subprocess.check_output(["git", *args], text=True, timeout=30).strip()

def trigger(revision, name):
    url = os.environ.get("DOKPLOY_WEBHOOK", "")
    if not re.fullmatch(r"https://deploy\.filamid\.ir/api/deploy/[A-Za-z0-9_-]+", url):
        raise SystemExit("Missing or invalid app webhook")
    commit = {"id": revision, "message": "Release " + name, "modified": ["gradle/release.txt"]}
    body = json.dumps({"ref": "refs/heads/main", "after": revision,
                       "head_commit": commit, "commits": [commit]})
    conn = http.client.HTTPSConnection("deploy.filamid.ir", timeout=25)
    try:
        conn.request("POST", url.removeprefix("https://deploy.filamid.ir"), body,
                     {"Content-Type": "application/json", "X-GitHub-Event": "push"})
        status = conn.getresponse().status
        if not 200 <= status < 300:
            raise SystemExit(f"Deployment rejected (HTTP {status})")
    finally:
        conn.close()

def main():
    props = Path("server/build/resources/main/kibord-release.properties")
    meta = dict(line.split("=", 1) for line in props.read_text().splitlines())
    expected = {"release": meta["name"], "androidCode": meta["code"], "webBuild": meta["web"]}
    if expected["release"] != os.environ["KIBORD_RELEASE_TAG"].removeprefix("v"):
        raise SystemExit("Unexpected web version")
    def live(info):
        return all(str(info.get(k)) == v for k, v in expected.items())
    revision = git("rev-parse", "HEAD")
    for _ in range(40):
        info = health()
        if live(info):
            print("Already live", expected)
            return
        if idle(info):
            if git("ls-remote", "origin", "refs/heads/main").split()[0] != revision:
                raise SystemExit("main changed before deployment")
            info = health()
            if idle(info) and not live(info):
                trigger(revision, meta["name"])
                print("Deployment requested", expected, flush=True)
                break
        time.sleep(15)
    else:
        raise SystemExit("No confirmed idle window. Rerun the release when games finish.")
    for _ in range(60):
        if live(health()):
            print("Verified live release", expected)
            return
        time.sleep(15)
    raise SystemExit("Live build did not match the tested release within 15 minutes")

if __name__ == "__main__":
    main()

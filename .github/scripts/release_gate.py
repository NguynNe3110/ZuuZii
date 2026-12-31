"""Check the tag and the latest main push CI before entering a signing environment."""
import json
import os
import re
import subprocess
import time


def version(tag):
    match = re.fullmatch(r"(free|premium)-v([1-9][0-9]{0,3})\.(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2})", tag)
    if not match:
        raise ValueError("Expected free-vX.Y.Z or premium-vX.Y.Z")
    edition, major, minor, patch = match.groups()
    code = int(major) * 1_000_000 + int(minor) * 1000 + int(patch)
    if code > 2_100_000_000:
        raise ValueError("versionCode exceeds Play limit")
    return edition, f"{major}.{minor}.{patch}", code


def api(path):
    url = f"repos/{os.environ['GITHUB_REPOSITORY']}/{path}"
    return json.loads(subprocess.check_output(["gh", "api", url]))


def check_ci(sha, fetch=api, wait=time.sleep):
    for attempt in range(31):
        if fetch("git/ref/heads/main")["object"]["sha"] != sha:
            raise ValueError("Tag must point to the current main commit")
        runs = fetch("actions/workflows/android-ci.yml/runs?"
                     f"event=push&branch=main&head_sha={sha}&per_page=1")["workflow_runs"]
        if not runs:
            raise ValueError("No main push CI found for the tagged commit")
        run = runs[0]
        if (run["head_sha"], run["head_branch"], run["event"]) != (sha, "main", "push"):
            raise ValueError("Unexpected CI source")
        print(f"CI {run['id']} for {sha}: {run['status']} / {run['conclusion']}", flush=True)
        if run["status"] == "completed":
            if run["conclusion"] != "success":
                raise ValueError("CI must succeed before release")
            return
        if attempt < 30:
            wait(20)
    raise TimeoutError("CI still pending after 10 minutes")


if __name__ == "__main__":
    edition, name, code = version(os.environ["GITHUB_REF_NAME"])
    sha = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    check_ci(sha)
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
        print(f"edition={edition}\nname={name}\ncode={code}\nsha={sha}", file=out)

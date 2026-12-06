#!/usr/bin/env python3
"""Fail when an extension package changed on HEAD without a versionCode bump over BASE.

Run before opening a dev -> main pull request:
    python3 scripts/check_release_bump.py --base origin/main --head dev
"""
from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path

from release_catalog import DEFAULT_CATALOG_PATH, load_catalog

VERSION_CODE = re.compile(r'set\("(?:ext|bundle)VersionCode",\s*([0-9]+)\)')
# Changes here reach every package, so every package must be bumped.
SHARED_PREFIXES = ("shared/", "src/main/")
SHARED_FILES = ("common.gradle", "bundle.gradle", "jvm-library.gradle", "launcher-icon.gradle")
IGNORED_PARTS = ("/src/test/", "/src/androidTest/", "/build/")


def _git(root: Path, *args: str) -> str:
    return subprocess.run(["git", "-C", str(root), *args], check=True, capture_output=True, text=True).stdout


def _version_code(root: Path, ref: str, module: str) -> int | None:
    try:
        text = _git(root, "show", f"{ref}:src/{module}/build.gradle.kts")
    except subprocess.CalledProcessError:
        return None
    codes = VERSION_CODE.findall(text)
    return int(codes[0]) if len(codes) == 1 else None


def _affects_package(path: str, release: dict) -> bool:
    if any(part in f"/{path}" for part in IGNORED_PARTS):
        return False
    owned = {release["module"], *(source["module"] for source in release["sources"])}
    return any(path.startswith(f"src/{module}/") for module in owned)


def _is_shared(path: str) -> bool:
    if any(part in f"/{path}" for part in IGNORED_PARTS):
        return False
    return path.startswith(SHARED_PREFIXES) or path in SHARED_FILES


def unbumped(catalog: dict, base: str, head: str) -> list[str]:
    root = Path(catalog["_root"])
    changed = _git(root, "diff", "--name-only", base, head).splitlines()
    shared = any(_is_shared(path) for path in changed)
    result = []
    for release in catalog["releases"]:
        module = release["module"]
        if not shared and not any(_affects_package(path, release) for path in changed):
            continue
        before, after = _version_code(root, base, module), _version_code(root, head, module)
        if before is not None and (after is None or after <= before):
            result.append(f"{module} (versionCode {before} -> {after})")
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="origin/main")
    parser.add_argument("--head", default="HEAD")
    parser.add_argument("--catalog", default=DEFAULT_CATALOG_PATH)
    args = parser.parse_args()
    missing = unbumped(load_catalog(args.catalog), args.base, args.head)
    if missing:
        print(f"Packages changed since {args.base} without a versionCode bump:", file=sys.stderr)
        for item in missing:
            print(f"  - {item}", file=sys.stderr)
        return 1
    print("All changed packages have a versionCode bump.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

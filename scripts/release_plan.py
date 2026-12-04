#!/usr/bin/env python3
"""Decide which extension packages a publish build has to build and sign."""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import shutil
from pathlib import Path

from release_catalog import DEFAULT_CATALOG_PATH, load_catalog


VERSION_CODE = re.compile(r'set\("(?:ext|bundle)VersionCode",\s*([0-9]+)\)')
VERSION_NAME = re.compile(r'set\("(?:ext|bundle)VersionName",\s*"([^"]+)"\)')


def source_version(catalog: dict, release: dict) -> tuple[int, str]:
    path = Path(catalog["_root"]) / "src" / release["module"] / "build.gradle.kts"
    text = path.read_text(encoding="utf-8")
    codes, names = VERSION_CODE.findall(text), VERSION_NAME.findall(text)
    if len(codes) != 1 or len(names) != 1:
        raise ValueError(f"expected exactly one version declaration for {release['module']}")
    return int(codes[0]), names[0]


def _published(distribution: Path) -> dict[str, dict]:
    index = json.loads((distribution / "index.json").read_text(encoding="utf-8"))
    return {entry["pkg"]: entry for entry in index}


def plan(catalog: dict, distribution: Path, *, renew_only: bool = False) -> tuple[str, list[str]]:
    """Return ("release"|"renew"|"skip", modules to build)."""
    if renew_only:
        return "renew", []
    published = _published(distribution)
    modules = []
    for release in catalog["releases"]:
        module = release["module"]
        code, name = source_version(catalog, release)
        entry = published.get(release["package"])
        if entry is None or code > entry["versionCode"]:
            modules.append(module)
        elif code < entry["versionCode"]:
            raise ValueError(f"{module} versionCode {code} is below the published {entry['versionCode']}")
        elif name != entry["versionName"]:
            raise ValueError(f"{module} versionName changed without a versionCode bump")
    return ("release" if modules else "skip"), modules


def fill(catalog: dict, distribution: Path, apks: Path, built: list[str]) -> None:
    """Complete the APK set with the published APK of every package not built."""
    published = _published(distribution)
    apks.mkdir(parents=True, exist_ok=True)
    for release in catalog["releases"]:
        if release["module"] in built:
            continue
        entry = published.get(release["package"])
        if entry is None:
            raise ValueError(f"{release['module']} was not built and is not published")
        apk = distribution / "apk" / Path(entry["apkName"]).name
        if hashlib.sha256(apk.read_bytes()).hexdigest() != entry["sha256"]:
            raise ValueError(f"published APK digest mismatch: {apk.name}")
        shutil.copy2(apk, apks / apk.name)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--catalog", default=str(DEFAULT_CATALOG_PATH))
    parser.add_argument("--distribution", type=Path, required=True)
    commands = parser.add_subparsers(dest="command", required=True)
    plan_parser = commands.add_parser("plan")
    plan_parser.add_argument("--output", type=Path, required=True)
    plan_parser.add_argument("--renew-only", choices=("true", "false"), default="false")
    fill_parser = commands.add_parser("fill")
    fill_parser.add_argument("--apks", type=Path, required=True)
    fill_parser.add_argument("--modules-file", type=Path, required=True)
    args = parser.parse_args()

    catalog = load_catalog(args.catalog)
    if args.command == "plan":
        action, modules = plan(catalog, args.distribution, renew_only=args.renew_only == "true")
        args.output.mkdir(parents=True, exist_ok=True)
        (args.output / "action").write_text(f"{action}\n", encoding="utf-8")
        (args.output / "modules").write_text("".join(f"{m}\n" for m in modules), encoding="utf-8")
        print(f"action={action} modules={','.join(modules) or '-'}")
    else:
        fill(catalog, args.distribution, args.apks, args.modules_file.read_text(encoding="utf-8").split())


if __name__ == "__main__":
    main()

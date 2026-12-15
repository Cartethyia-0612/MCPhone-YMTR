from __future__ import annotations

import hashlib
import io
import json
import re
import zipfile
from datetime import datetime, timezone
from pathlib import Path

from PIL import Image


TEST_DIR = Path(__file__).resolve().parent
ROOT = TEST_DIR.parents[1]
DIST = ROOT / "dist"
ICON_PATH = "assets/ymtrphone/textures/app/transit.png"
SOURCE = ROOT / "common/src/main/resources/assets/ymtrphone/textures/app/transit.png"
COVER = ROOT / "docs/assets/logo_nanobanana.png"


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def inspect_png(data: bytes) -> dict:
    with Image.open(io.BytesIO(data)) as image:
        image.load()
        rgba = image.convert("RGBA")
        alpha = rgba.getchannel("A")
        return {
            "bytes": len(data),
            "sha256": sha256(data),
            "width": image.width,
            "height": image.height,
            "mode": image.mode,
            "frames": getattr(image, "n_frames", 1),
            "alpha_extrema": list(alpha.getextrema()),
            "alpha_nonzero_bbox": list(alpha.getbbox()) if alpha.getbbox() else None,
            "corners_rgba": [
                list(rgba.getpixel((0, 0))),
                list(rgba.getpixel((image.width - 1, 0))),
                list(rgba.getpixel((0, image.height - 1))),
                list(rgba.getpixel((image.width - 1, image.height - 1))),
            ],
        }


def main() -> None:
    assert SOURCE.is_file(), SOURCE
    assert COVER.is_file(), COVER
    source_bytes = SOURCE.read_bytes()
    source = inspect_png(source_bytes)

    expected = {}
    for line in (DIST / "SHA256SUMS.txt").read_text(encoding="utf-8").splitlines():
        digest, name = line.split("  ", 1)
        expected[name] = digest

    report = {
        "checked_at_utc": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "icon_entry": ICON_PATH,
        "shared_source": {"path": str(SOURCE.relative_to(ROOT)).replace("\\", "/"), **source},
        "readme_cover": {
            "path": str(COVER.relative_to(ROOT)).replace("\\", "/"),
            "bytes": COVER.stat().st_size,
            "sha256": sha256(COVER.read_bytes()),
            "in_either_102_jar": False,
        },
        "loaders": {},
    }

    for loader in ("fabric", "forge"):
        jar = DIST / f"ymtrphone-1.20.1-{loader}-1.0.2.jar"
        old_jar = DIST / f"ymtrphone-1.20.1-{loader}-1.0.1.jar"
        jar_bytes = jar.read_bytes()
        actual_jar_sha = sha256(jar_bytes)
        with zipfile.ZipFile(jar) as archive, zipfile.ZipFile(old_jar) as old:
            names = set(archive.namelist())
            old_names = set(old.namelist())
            icon_bytes = archive.read(ICON_PATH)
            old_icon_bytes = old.read(ICON_PATH)
            crc_failure = archive.testzip()

            changed = sorted(
                name
                for name in names & old_names
                if sha256(archive.read(name)) != sha256(old.read(name))
            )
            added = sorted(names - old_names)
            removed = sorted(old_names - names)

            if loader == "fabric":
                metadata = json.loads(archive.read("fabric.mod.json").decode("utf-8"))
                metadata_reference = {
                    "path": "fabric.mod.json",
                    "id": metadata["id"],
                    "version": metadata["version"],
                    "icon": metadata["icon"],
                    "points_to_shared_source": metadata["icon"] == ICON_PATH,
                }
            else:
                metadata_text = archive.read("META-INF/mods.toml").decode("utf-8")
                version = re.search(r'^version = "([^"]+)"', metadata_text, re.M).group(1)
                logo = re.search(r'^logoFile = "([^"]+)"', metadata_text, re.M).group(1)
                metadata_reference = {
                    "path": "META-INF/mods.toml",
                    "id": "ymtrphone",
                    "version": version,
                    "logoFile": logo,
                    "points_to_shared_source": logo == ICON_PATH,
                }

            report["loaders"][loader] = {
                "jar": str(jar.relative_to(ROOT)).replace("\\", "/"),
                "jar_bytes": len(jar_bytes),
                "jar_sha256": actual_jar_sha,
                "matches_SHA256SUMS_txt": expected.get(jar.name) == actual_jar_sha,
                "zip_crc_failure": crc_failure,
                "metadata": metadata_reference,
                "packaged_icon": {**inspect_png(icon_bytes), "matches_shared_source": icon_bytes == source_bytes},
                "old_101_packaged_icon": inspect_png(old_icon_bytes),
                "changes_from_101": {
                    "changed_entries": changed,
                    "added_entries": added,
                    "removed_entries": removed,
                    "unchanged_entries": len((names & old_names) - set(changed)),
                },
                "cover_in_jar": any(
                    "logo_nanobanana" in name.lower() or sha256(archive.read(name)) == sha256(COVER.read_bytes())
                    for name in names
                    if not name.endswith("/")
                ),
            }

    out = TEST_DIR / "logs/logo-assets-audit.json"
    out.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, ensure_ascii=True, indent=2))


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Exercise README coordinate synchronization against the project move notice and examples."""

import os
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
README = ROOT / "README.md"
FIXTURE = ROOT / "scripts" / "fixtures" / "readme-coordinate-sync.md"
OLD_GROUP = "io.github.agustafson.princeofspace"
NEW_GROUP = "io.github.space-format.prince-of-space"


def property_value(name):
    prefix = f"{name}="
    for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines():
        if line.startswith(prefix):
            return line[len(prefix) :]
    raise AssertionError(f"gradle.properties is missing {name}")


def main():
    original = README.read_bytes()
    fixture = FIXTURE.read_text(encoding="utf-8")
    version = property_value("readmeMavenCoordinatesVersion")
    notice = next(line for line in fixture.splitlines() if line.startswith("> **Project move:**"))
    env = os.environ.copy()
    env["RUN_README_SYNC"] = "true"

    try:
        README.write_text(fixture, encoding="utf-8")
        subprocess.run(
            [
                "./gradlew",
                "syncReadmeVersions",
                "--no-daemon",
                f"-PreadmeMavenCoordinatesGroup={NEW_GROUP}",
                f"-PreadmeMavenCoordinatesVersion={version}",
            ],
            cwd=ROOT,
            env=env,
            check=True,
        )
        actual = README.read_text(encoding="utf-8")
        required = (
            notice,
            f"https://img.shields.io/maven-central/v/{NEW_GROUP}/prince-of-space-core.svg",
            f"https://central.sonatype.com/artifact/{NEW_GROUP}/prince-of-space-core",
            f"[`{NEW_GROUP}`](https://central.sonatype.com/namespace/{NEW_GROUP})",
            f'implementation("{NEW_GROUP}:prince-of-space-core:{version}")',
            f"<groupId>{NEW_GROUP}</groupId>",
            f"Group ID: **`{NEW_GROUP}`**.",
        )
        missing = [item for item in required if item not in actual]
        if missing:
            raise AssertionError(f"README sync omitted expected text: {missing}")

        prose = next(line for line in actual.splitlines() if line.startswith("> **Project move:**"))
        if prose != notice:
            raise AssertionError(f"README sync changed the move notice:\n{prose}")

        non_notice = "\n".join(line for line in actual.splitlines() if line != notice)
        if re.search(re.escape(OLD_GROUP), non_notice):
            raise AssertionError("README sync left the old group in a coordinate, label, badge, or URL")
    finally:
        README.write_bytes(original)

    print("README sync updates coordinates and preserves the move notice.")


if __name__ == "__main__":
    main()

import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

TARGET_GROUP = "io.github.space-format.prince-of-space"
ARTIFACT_IDS = {
    "prince-of-space-core",
    "prince-of-space-bundled",
    "prince-of-space-spotless",
    "prince-of-space-cli",
}


def direct_text(root, name):
    namespace = root.tag.partition("}")[0][1:] if root.tag.startswith("{") else ""
    qualified_name = f"{{{namespace}}}{name}" if namespace else name
    child = root.find(qualified_name)
    if child is None or child.text is None:
        raise ValueError(f"POM is missing its top-level {name}")
    return child.text.strip()


def verify(staging_dir):
    if not staging_dir.is_dir():
        raise ValueError(f"Staging directory does not exist: {staging_dir}")

    poms = sorted(staging_dir.rglob("*.pom"))
    if len(poms) != len(ARTIFACT_IDS):
        raise ValueError(f"Expected {len(ARTIFACT_IDS)} POMs, found {len(poms)}")

    coordinates = []
    for pom in poms:
        root = ET.parse(pom).getroot()
        group = direct_text(root, "groupId")
        artifact = direct_text(root, "artifactId")
        version = direct_text(root, "version")
        coordinates.append((pom, group, artifact, version))

    groups = {group for _, group, _, _ in coordinates}
    artifacts = {artifact for _, _, artifact, _ in coordinates}
    versions = {version for _, _, _, version in coordinates}
    if groups != {TARGET_GROUP}:
        raise ValueError(f"Expected only {TARGET_GROUP}, found {sorted(groups)}")
    if artifacts != ARTIFACT_IDS:
        raise ValueError(f"Expected artifacts {sorted(ARTIFACT_IDS)}, found {sorted(artifacts)}")
    if len(versions) != 1:
        raise ValueError(f"Expected one shared version, found {sorted(versions)}")

    for pom, group, artifact, version in coordinates:
        expected_directory = Path(*group.split("."), artifact, version)
        relative_pom = pom.relative_to(staging_dir)
        if relative_pom.parent != expected_directory:
            raise ValueError(f"POM directory does not match its coordinates: {relative_pom}")
        if version.endswith("-SNAPSHOT"):
            # Maven's unique snapshot form adds a timestamp and build number to the POM filename.
            snapshot_base = f"{artifact}-{version[:-len('SNAPSHOT')]}"
            valid_name = re.fullmatch(re.escape(snapshot_base) + r"\d{8}\.\d{6}-\d+\.pom", pom.name)
        else:
            valid_name = pom.name == f"{artifact}-{version}.pom"
        if not valid_name:
            raise ValueError(f"POM filename does not match its coordinates: {relative_pom}")

    return sorted(f"{group}:{artifact}:{version}" for _, group, artifact, version in coordinates)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("staging_dir", type=Path)
    args = parser.parse_args()
    try:
        coordinates = verify(args.staging_dir)
    except (OSError, ET.ParseError, ValueError) as error:
        print(f"Staged publication verification failed: {error}", file=sys.stderr)
        return 1

    print("Verified one staged publication for each artifact:")
    for coordinate in coordinates:
        print(coordinate)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

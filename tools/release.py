"""Single source of truth for release identity, so the docs cannot drift.

Canonical values:
  - versionName, versionCode, package  <-  app/src/main/AndroidManifest.xml
  - published SHA-256                   <-  the built release APK
  - repo and APK file name              <-  the constants below

README.md, GUIDE.md and docs/index.html carry version-coupled tokens: the
version badge/label, the GitHub download and release URLs, and the APK hash.
This script keeps them equal to the canonical values.

  python3 tools/release.py check   # fail if any doc disagrees (runs in the Release build)
  python3 tools/release.py sync    # rewrite the docs from the canonical values

Only the current-release version appears as `vX.Y.Z` (URLs, HTML badge) or as a
backtick label `X.Y.Z`. Historical mentions such as "7.2.0부터" are bare text and
are never touched.
"""
import hashlib
import re
import sys
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parent.parent
NS = "{http://schemas.android.com/apk/res/android}"

# The only values set by hand. Everything else is derived.
REPO = "gitjoyoung/ururu"
APK_NAME = "Ururu-v2-Linear-arm64.apk"

RELEASE_APK = ROOT / "app" / "build" / "outputs" / "apk" / APK_NAME
DOCS = ("README.md", "GUIDE.md", "docs/index.html")
SHA_DOC = "GUIDE.md"  # the only doc that pins the published hash

_XYZ = r"[0-9]+(?:\.[0-9]+)+"              # one definition of a version, matching tools/verify.py
VERSION = re.compile(rf"^{_XYZ}$")
V_TOKEN = re.compile(rf"v{_XYZ}")          # v7.2.2  -> download/release URLs, HTML badge
LABEL = re.compile(rf"`{_XYZ}`")           # `7.2.2` -> README and GUIDE version labels
SHA256 = re.compile(r"\b[0-9a-f]{64}\b")


def identity():
    manifest = ElementTree.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
    name = manifest.attrib[NS + "versionName"]
    if not VERSION.match(name):
        raise SystemExit(f"manifest versionName is not a dotted number: {name!r}")
    return {
        "name": name,
        "code": manifest.attrib[NS + "versionCode"],
        "package": manifest.attrib["package"],
        "tag": "v" + name,
        "apk": APK_NAME,
        "download": f"https://github.com/{REPO}/releases/download/v{name}/{APK_NAME}",
        "release": f"https://github.com/{REPO}/releases/tag/v{name}",
    }


def apk_sha():
    return hashlib.sha256(RELEASE_APK.read_bytes()).hexdigest() if RELEASE_APK.exists() else None


def sync():
    info = identity()
    sha = apk_sha()
    changed = []
    for rel in DOCS:
        path = ROOT / rel
        before = path.read_text()
        after = V_TOKEN.sub(info["tag"], before)
        after = LABEL.sub(f"`{info['name']}`", after)
        if rel == SHA_DOC and sha:
            after = SHA256.sub(sha, after)
        if after != before:
            path.write_text(after)
            changed.append(rel)
    print(f"version {info['name']} (code {info['code']}), package {info['package']}")
    print(f"hash    {sha or 'release APK not built; SHA left unchanged'}")
    print("updated " + (", ".join(changed) if changed else "nothing (already in sync)"))


def check():
    info = identity()
    sha = apk_sha()
    problems = []
    for rel in DOCS:
        text = (ROOT / rel).read_text()
        for token in sorted(set(V_TOKEN.findall(text))):
            if token != info["tag"]:
                problems.append(f"{rel}: stale version tag {token} (expected {info['tag']})")
        for token in sorted(set(LABEL.findall(text))):
            if token != f"`{info['name']}`":
                problems.append(f"{rel}: stale version label {token} (expected `{info['name']}`)")
    guide = (ROOT / "GUIDE.md").read_text()
    if info["package"] not in guide:
        problems.append(f"GUIDE.md: package {info['package']} not found")
    if APK_NAME not in guide:
        problems.append(f"GUIDE.md: APK name {APK_NAME} not found")
    if info["code"] not in guide:
        problems.append(f"GUIDE.md: version code {info['code']} not found")
    if sha is None:
        print("warning: release APK not built; SHA-256 not verified")
    else:
        found = set(SHA256.findall((ROOT / SHA_DOC).read_text()))
        if found != {sha}:
            problems.append(f"{SHA_DOC}: SHA-256 {found or '{missing}'} != built APK {sha}")
    if problems:
        print("release identity drift:")
        for item in problems:
            print("  - " + item)
        print("run: python3 tools/release.py sync")
        raise SystemExit(1)
    print(f"docs consistent with manifest v{info['name']} (code {info['code']})"
          + (f" and APK {sha[:12]}..." if sha else ""))


if __name__ == "__main__":
    command = sys.argv[1] if len(sys.argv) > 1 else "check"
    if command == "check":
        check()
    elif command == "sync":
        sync()
    else:
        raise SystemExit(f"usage: {sys.argv[0]} check|sync")

"""Read-only source guards used by .testbench/static.yaml. Usage: static_guard.py strings|play|theme"""

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "composeApp/src/commonMain/composeResources"
ANDROID = "{http://schemas.android.com/apk/res/android}"
TOOLS = "{http://schemas.android.com/tools}"


def strings(folder: str) -> dict[str, str]:
    found: dict[str, str] = {}
    for path in sorted((RES / folder).glob("*.xml")):
        for node in ET.parse(path).getroot().findall("string"):
            found[node.get("name")] = node.text or ""
    return found


def format_args(text: str) -> list[str]:
    return sorted(re.findall(r"%\d+\$[sd]", text))


def check_strings() -> list[str]:
    base = strings("values")
    errors = [] if base else ["no base strings found"]
    for folder in sorted(p.name for p in RES.glob("values-*")):
        for name, text in strings(folder).items():
            if name not in base:
                errors.append(f"{folder}: '{name}' has no base string")
            elif format_args(text) != format_args(base[name]):
                errors.append(f"{folder}: '{name}' format args differ from base")
    return errors


def permissions(flavor: str) -> dict[str, str | None]:
    root = ET.parse(ROOT / f"androidCMP/src/{flavor}/AndroidManifest.xml").getroot()
    return {n.get(f"{ANDROID}name"): n.get(f"{TOOLS}node") for n in root.findall("uses-permission")}


def check_play() -> list[str]:
    errors = []
    main, prod = permissions("main"), permissions("Prod")
    for short in ("REQUEST_INSTALL_PACKAGES", "REQUEST_DELETE_PACKAGES"):
        name = f"android.permission.{short}"
        if name in main:
            errors.append(f"main manifest declares {short}")
        if prod.get(name) != "remove":
            errors.append(f"Prod manifest does not remove {short}")
    gradle = (ROOT / "androidCMP/build.gradle.kts").read_text(encoding="utf-8")
    for line in gradle.splitlines():
        code = line.strip()
        if "updater.android.installer" in code and not code.startswith(('"DevImplementation"', '"GitImplementation"')):
            errors.append(f"self-update installer wired outside Dev/Git: {code}")
    return errors


def check_theme() -> list[str]:
    banned = re.compile(r"isSystemInDarkTheme|FOLLOW_SYSTEM|MODE_NIGHT_FOLLOW|Follow system", re.IGNORECASE)
    sources = [*ROOT.glob("composeApp/src/*Main/**/*.kt"), *ROOT.glob("androidCMP/src/main/**/*.kt")]
    sources += RES.glob("values*/*.xml")
    errors = [] if sources else ["no sources found"]
    for path in sources:
        for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            if banned.search(line):
                errors.append(f"{path.relative_to(ROOT)}:{number}: {line.strip()}")
    return errors


if __name__ == "__main__":
    check = {"strings": check_strings, "play": check_play, "theme": check_theme}[sys.argv[1]]
    problems = check()
    print("\n".join(problems) if problems else "OK")
    sys.exit(1 if problems else 0)

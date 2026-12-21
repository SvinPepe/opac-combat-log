"""Check the actual release artifacts before upload (Python 3.11+)."""
import json
import tomllib
from pathlib import Path
from zipfile import ZipFile

props = dict(line.split("=", 1) for line in Path("gradle.properties").read_text().splitlines()
             if "=" in line and not line.startswith("#"))
version = props["mod_version"]
if not version[0].isdigit():
    raise ValueError(f"Forge requires a numeric version prefix, got {version!r}")

for loader, target, descriptor in [
    ("forge", "1.20.1", "META-INF/mods.toml"),
    ("fabric", "1.20.1", "fabric.mod.json"),
    ("fabric", "1.21.1", "fabric.mod.json"),
    ("neoforge", "1.21.1", "META-INF/neoforge.mods.toml"),
    ("neoforge", "26.1", "META-INF/neoforge.mods.toml"),
]:
    jar = Path(loader, "versions", target, "build", "libs", f"opac-combatlog-{target}-{loader}.jar")
    with ZipFile(jar) as archive:
        raw = archive.read(descriptor).decode()
    if "${" in raw:
        raise ValueError(f"{jar}: unexpanded placeholder in {descriptor}")
    mc = props["minecraft_version_26_1"] if target == "26.1" else target
    if loader == "fabric":
        mod = json.loads(raw)
        expected = mc
        actual = mod["depends"]["minecraft"]
    else:
        data = tomllib.loads(raw)
        mod = data["mods"][0]
        expected = f"[{mc}]"
        actual = next(dep["versionRange"] for dep in data["dependencies"]["opac_combatlog"]
                      if dep["modId"] == "minecraft")
    if mod["version"] != version or actual != expected:
        raise ValueError(f"{jar}: expected mod {version} and Minecraft {expected}, "
                         f"got {mod['version']} and {actual}")
    print(f"OK {jar.name} ({version}, Minecraft {mc})")

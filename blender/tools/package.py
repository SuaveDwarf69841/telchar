"""Zip the add-on as a Blender extension and the app template, ready to install.

    python blender/tools/package.py  ->  blender/dist/telchar_forge-<version>.zip
                                         blender/dist/telchar_forge_app_template.zip
"""
import os
import re
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "telchar_forge")
TPL = os.path.join(ROOT, "app_template")
DIST = os.path.join(ROOT, "dist")


def main():
    os.makedirs(DIST, exist_ok=True)
    manifest = open(os.path.join(SRC, "blender_manifest.toml"), encoding="utf-8").read()
    version = re.search(r'^version = "([^"]+)"', manifest, re.M).group(1)
    ext = os.path.join(DIST, f"telchar_forge-{version}.zip")
    with zipfile.ZipFile(ext, "w", zipfile.ZIP_DEFLATED) as z:
        for name in sorted(os.listdir(SRC)):
            if name.endswith((".py", ".toml")):
                z.write(os.path.join(SRC, name), name)
    tpl = os.path.join(DIST, "telchar_forge_app_template.zip")
    with zipfile.ZipFile(tpl, "w", zipfile.ZIP_DEFLATED) as z:
        for base, _, files in os.walk(TPL):
            for f in files:
                if f.endswith(".blend1") or "__pycache__" in base:
                    continue
                full = os.path.join(base, f)
                z.write(full, os.path.relpath(full, TPL))
    print(ext)
    print(tpl)


if __name__ == "__main__":
    main()

"""Build a test-only Android Runtime archive after D8. Never included in the Luma APK."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from collections import defaultdict

build = Path(__file__).parent / "build"
exclude = {"javax.activation-api-1.2.0.jar","jaxb-core-2.3.0.1.jar","txw2-4.0.5.jar","istack-commons-runtime-4.1.2.jar"}
merged = defaultdict(list)
with ZipFile(build / "art-probe.jar", "w", ZIP_DEFLATED) as out:
    for dex in sorted((build / "dex").glob("*.dex")):
        out.write(dex, dex.name)
    for path in sorted((build / "lib").glob("*.jar")):
        if path.name in exclude:
            continue
        with ZipFile(path) as jar:
            for name in jar.namelist():
                if name.endswith(("/",".class",".SF",".RSA",".DSA")) or name.startswith("META-INF/versions/"):
                    continue
                if name.startswith(("META-INF/services/", "META-INF/org/languagetool/")):
                    merged[name].append(jar.read(name))
                elif name not in out.NameToInfo:
                    out.writestr(name, jar.read(name))
    for name, entries in merged.items():
        out.writestr(name, b"\n".join(entries))

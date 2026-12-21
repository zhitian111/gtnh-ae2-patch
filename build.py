"""Build the AE2 695 patch from local inputs. No downloads or installation."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parent
AE = "appliedenergistics2-rv3-beta-695-GTNH.jar"
FC = "ae2fc-1.4.120-gtnh.jar"
LIBS = {
    "guava": "com/google/guava/guava/17.0/guava-17.0.jar",
    "forge": "net/minecraftforge/forge/1.7.10-10.13.4.1614-1.7.10/"
             "forge-1.7.10-10.13.4.1614-1.7.10-universal.jar",
    "fastutil": "it/unimi/dsi/fastutil/8.5.12/fastutil-8.5.12.jar",
}
HASH = {
    "ae": "1601d33565f40478a073327ab50f76a127063b8917e3a192e302d54e0ac70a44",
    "fc": "eb28d4cd24934a1d69d4fc34d1e8022d968184d57f27a6706e54c1ba53a53b9a",
    "guava": "8c36a80ea613d0b6b8040a17cf837c5bbe3677bc1b06a058a6c174fdb787ebbc",
    "forge": "00d1ca02192c7efb87da95552ebf247021f1e1d642f86d0a03076314def11529",
    "fastutil": "b5543ee08d062d551cf0a5c9bc0fb70588b0382079029ba48941fa9c9be8a5d4",
}


def verified(key, path):
    path = path.expanduser().resolve()
    if not path.is_file():
        raise SystemExit(f"Missing {key}: {path}")
    actual = hashlib.sha256(path.read_bytes()).hexdigest()
    if actual != HASH[key]:
        raise SystemExit(f"Unexpected {key} SHA-256 for {path.name}: {actual}")
    return path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jdk", type=Path, required=True, help="JDK 25 home (contains bin)")
    parser.add_argument("--mods", type=Path, required=True, help="original GTNH 2.8.4 mods directory")
    parser.add_argument("--libraries", type=Path, required=True, help="launcher libraries directory")
    parser.add_argument("--out", type=Path, default=ROOT / "build", help="new directory outside mods")
    parser.add_argument("--test", action="store_true", help="also run offline verification before exporting")
    parser.add_argument("--java17", type=Path, help="optional second JVM executable for --test")
    args = parser.parse_args()
    if args.java17 and not args.test:
        parser.error("--java17 requires --test")
    if args.test and sys.flags.optimize:
        parser.error("Use Python without -O. Verification requires assertions.")
    out = args.out.expanduser().resolve()
    if out.exists() or any(p.lower() == "mods" for p in out.parts):
        parser.error("Choose a new --out directory outside mods. Existing paths are never replaced.")
    jdk = args.jdk.expanduser().resolve() / "bin"
    ext = ".exe" if os.name == "nt" else ""
    tools = {name: jdk / (name + ext) for name in ("java", "javac", "javap", "jar")}
    if not all(p.is_file() for p in tools.values()):
        parser.error("Expected a full JDK with java, javac, javap and jar under bin.")
    version = subprocess.check_output([tools["javac"], "-version"], text=True)
    if not version.startswith(("javac 25.", "javac 25\n")):
        parser.error(f"Use JDK 25, detected {version.strip()}")
    ae = verified("ae", args.mods / AE)
    guava = verified("guava", args.libraries / LIBS["guava"])
    forge = verified("forge", args.libraries / LIBS["forge"])
    if args.test:
        fc = verified("fc", args.mods / FC)
        fastutil = verified("fastutil", args.libraries / LIBS["fastutil"])

    def run(*cmd):
        subprocess.run(cmd, cwd=tmp, check=True)

    with TemporaryDirectory() as folder:
        tmp = Path(folder)
        gen = tmp / "generator"
        # Compile-time placeholder for an unused method argument. Not packaged.
        world = tmp / "World.java"
        world.write_text("package net.minecraft.world; public class World {}\n", encoding="utf-8")
        helpers = ["GTNH284AutoSnapshot", "GTNH284Interface"]
        run(tools["javac"], "--release", "8", "-proc:none", "-cp",
            os.pathsep.join(map(str, [ae, guava, forge])), "-d", tmp, world,
            *(ROOT / "src" / (h + ".java") for h in helpers))
        run(tools["javac"], "--release", "25", "-proc:none", "-d", gen, ROOT / "src/BuildAE2Patch.java")
        for h in helpers:
            shutil.copyfile(tmp / "appeng/crafting" / (h + ".class"), gen / (h + ".bin"))
        generator = tmp / "BuildAE2Patch.jar"
        run(tools["jar"], "--create", "--file", generator, "--main-class", "BuildAE2Patch",
            "--date=2020-01-01T00:00:00Z", "-C", gen, ".")
        run(tools["java"], "-jar", generator, ae)
        candidate = tmp / "candidate-695" / AE
        if args.test:
            extra = [args.java17.expanduser().resolve()] if args.java17 else []
            run(sys.executable, "-E", "-B", ROOT / "tests/run.py",
                jdk, generator, ae, fastutil, guava, forge, *extra)
            run(sys.executable, "-E", ROOT / "tests/compare.py", tools["javap"], ae, candidate)
            run(sys.executable, "-E", ROOT / "tests/check_hosts.py", tools["javap"], ae, fc, forge, candidate)
        out.mkdir(parents=True)
        for src in (generator, candidate):
            with src.open("rb") as r, (out / src.name).open("xb") as w:
                shutil.copyfileobj(r, w)
        print("Output:", out)
        print("Only the generated AE2 jar is a mod. See README before replacing anything.")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Télécharge les mods de transport d'ATM10 (versions exactes du pack) pour les GameTests de compatibilité.

    python3 tools/fetch_atm10_mods.py          # → run/compat/mods/
    ./gradlew runCompatGameTestServer

Source : docs/compat/atm10_modlist.json (config/crash_assistant/modlist.json du repo AllTheMods/ATM-10).
Les jars sont pris sur Modrinth par empreinte SHA-1 : même fichier qu'ATM10, vérifié après téléchargement.
Config Almost Unified d'ATM10 copiée dans run/compat/config/almostunified (priorités alltheores).
Les mods publiés seulement sur CurseForge sont à copier à la main dans run/compat/mods (versions ATM10) :
XNet + RFToolsBase + McJtyLib, LaserIO, Flux Networks, Refined Storage, Integrated Dynamics + Tunnels
+ Cyclops Core + Common Capabilities, All The Ores. Leurs tests sont ignorés s'ils sont absents.
"""
import hashlib
import json
import os
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODLIST = os.path.join(ROOT, "docs", "compat", "atm10_modlist.json")
OUT = os.path.join(ROOT, "run", "compat", "mods")
AU_OUT = os.path.join(ROOT, "run", "compat", "config", "almostunified")
AU_URL = "https://raw.githubusercontent.com/AllTheMods/ATM-10/main/config/almostunified/"
AU_FILES = ["duplicates.json", "placeholders.json", "tags.json", "unification/materials.json"]
UA = {"User-Agent": "newreactors-compat-tests"}

# câbles/tuyaux testés + dépendances obligatoires + unification
MODS = ["mekanism", "pipez", "enderio", "moderndynamics", "powah", "cloth_config", "guideme", "ae2",
        "industrialforegoing", "titanium", "immersiveengineering", "create", "sfm", "almostunified", "jade"]


def sha1(path):
    h = hashlib.sha1()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def main():
    entries = json.load(open(MODLIST, encoding="utf-8-sig"))
    wanted = {}
    for v in entries.values():
        if v.get("modId") in MODS and v.get("modrinthHash"):
            wanted[v["modrinthHash"]] = v["modId"]
    missing = set(MODS) - set(wanted.values())
    if missing:
        sys.exit(f"absents de la liste ATM10 : {sorted(missing)}")
    req = urllib.request.Request("https://api.modrinth.com/v2/version_files",
                                 data=json.dumps({"hashes": list(wanted), "algorithm": "sha1"}).encode(),
                                 headers={**UA, "Content-Type": "application/json"})
    versions = json.load(urllib.request.urlopen(req))
    os.makedirs(OUT, exist_ok=True)
    for h, mod in sorted(wanted.items(), key=lambda kv: kv[1]):
        ver = versions.get(h)
        if ver is None:
            print(f"  ?? {mod} : introuvable sur Modrinth")
            continue
        f = next(x for x in ver["files"] if x["hashes"]["sha1"] == h)
        dest = os.path.join(OUT, f["filename"])
        if not (os.path.exists(dest) and sha1(dest) == h):
            with urllib.request.urlopen(urllib.request.Request(f["url"], headers=UA)) as r, open(dest, "wb") as o:
                o.write(r.read())
        ok = sha1(dest) == h
        print(f"  {'ok' if ok else 'SHA1 FAUX'}  {mod:22} {f['filename']}")
        if not ok:
            sys.exit(1)
    for name in AU_FILES:
        dest = os.path.join(AU_OUT, name)
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        with urllib.request.urlopen(urllib.request.Request(AU_URL + name, headers=UA)) as r, open(dest, "wb") as o:
            o.write(r.read())
        print(f"  ok  almostunified/{name}")


if __name__ == "__main__":
    main()

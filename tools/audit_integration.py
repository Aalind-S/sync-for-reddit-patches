"""Offline source checks for the integration branch. No Gradle, APK or network."""
from collections import defaultdict
from graphlib import TopologicalSorter
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
src = root / "patches/src/main/kotlin"
files = {f: f.read_text(encoding="utf-8") for f in src.rglob("*.kt")}
symbols = defaultdict(set)
edges = defaultdict(set)
uses = defaultdict(set)
names = {}
definitions = {}
for f, text in files.items():
    package = re.search(r"(?m)^package (\S+)", text)
    if not package:
        continue
    package = package[1]
    for match in re.finditer(r"(?m)^(?:(?:private|internal|public) )?(?:val|object|fun) (\w+)", text):
        symbols[match[1]].add(package + "." + match[1])
    # Only literal declarations and direct dependencies. Factory arguments are not expanded.
    for m in re.finditer(r"(?m)^(?:(?:private|internal|public) )?val (\w+)\s*=\s*(?:bytecodePatch|resourcePatch|patch|\w+Patch)\s*[(\{]", text):
        body = re.split(r"(?m)^}", text[m.start():], maxsplit=1)[0]
        definitions[package + "." + m[1]] = (package, f, body)
        title = re.match(r'[^({]*\(\s*name\s*=\s*"([^"]+)"', body)
        if title and "$" not in title[1]:
            assert title[1] not in names, title[1]
            names[title[1]] = "false" if re.search(r"default\s*=\s*false", body.split(") {")[0]) else "true"

for symbol, (package, f, body) in definitions.items():
    imports = {alias or path.split(".")[-1]: path for path, alias in
               re.findall(r"(?m)^import ([\w.]+)(?: as (\w+))?", files[f])}
    def resolve(name):
        return imports.get(name, name if "." in name else package + "." + name)
    body = re.sub(r"(?m)^\s*//.*$", "", body)
    for group in re.findall(r"(?m)^\s*dependsOn\(([^)]*)\)", body):
        for arg in group.split("(")[0].split(","):
            ref = arg.strip().split("(")[0]
            if not ref or ref == "resourcePatch":
                continue
            target = resolve(ref)
            if target == "app.morphe.patches.all.misc.string.replaceStringPatch":
                print("External Morphe factory", target)
            elif target not in symbols[ref.split(".")[-1]]:
                print("Inspect dependency", symbol, target)
            edges[symbol].add(target)
    for fp in re.findall(r"\b(\w+Fingerprint)\.method\b", body):
        uses[resolve(fp)].add(symbol)

list(TopologicalSorter(edges).static_order())
catalog = dict(re.findall(r"(?m)^\| ([^|\n]+) \| [^|\n]+ \| (true|false) \|", (root / "PATCHES.md").read_text(encoding="utf-8")))
print(len(definitions), "declarations,", sum(map(len, edges.values())), "direct edges, no cycles")
print(len(catalog), "inventory rows,", len(names), "literal titles")
for name in sorted(catalog.keys() | names.keys()):
    if name not in names and any(f'name = "{name}"' in t for t in files.values()):
        print("Factory title", name)
        continue
    if name == "Hacker News Feed" and any("fun customFeedPatch(" in t and "default = false" in t for t in files.values()):
        names[name] = "false"
    if catalog.get(name) != names.get(name):
        print("Inspect title/default", name, catalog.get(name), names.get(name))
for key, owners in sorted(uses.items()):
    if len(owners) > 1:
        print("Shared", key.split(".")[-1], *sorted(o.split(".")[-1] for o in owners))

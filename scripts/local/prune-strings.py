#!/usr/bin/env python3
"""Remove string, plural and array resources nothing references.

Koda Local deletes upstream's online features but keeps merging upstream, so
its string files are "upstream minus what is dead". This makes that
deterministic: the upstream sync takes upstream's strings.xml on a conflict
and runs this again. Fork-only strings live in values/strings_local.xml.

Usage: python3 scripts/local/prune-strings.py [--check]
--check exits 1 when anything would be removed, without writing.
"""
from collections import defaultdict
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

SOURCE = Path("app/src")
TYPES = {"string": "string", "plurals": "plurals", "array": "array",
         "string-array": "array", "integer-array": "array"}
REF = re.compile(
    r"(?:\bR\s*\.\s*(string|plurals|array)\s*\.\s*|"
    r"(?<!\\)@(?:(?:com\.ivor\.ivormusic(?:\.local(?:\.debug)?)?):)?"
    r"(string|plurals|array)/)([A-Za-z0-9_]+)"
)


def references(text):
    return {(code or xml, name) for code, xml, name in REF.findall(text)}


def scan():
    definitions = defaultdict(set)
    aliases = defaultdict(set)
    live = set()
    for path in sorted(SOURCE.rglob("*")):
        if path.suffix in {".kt", ".java", ".aidl"}:
            live.update(references(path.read_text(encoding="utf-8")))
        elif path.suffix == ".xml":
            root = ET.parse(path).getroot()
            if root.tag != "resources" or not path.parent.name.startswith("values"):
                live.update(references(ET.tostring(root, encoding="unicode")))
                continue
            for node in root:
                kind = TYPES.get(node.get("type") if node.tag == "item" else node.tag)
                refs = references(ET.tostring(node, encoding="unicode"))
                name = node.get("name")
                if kind and name:
                    definitions[kind, name].add(path)
                    aliases[kind, name].update(refs)
                else:
                    live.update(refs)
    pending = list(live)
    while pending:
        new = aliases.get(pending.pop(), set()) - live
        live.update(new)
        pending.extend(new)
    return {key: paths for key, paths in definitions.items() if key not in live}


def element(kind, name):
    tags = {"string": "string", "plurals": "plurals", "array": "string-array|integer-array|array"}[kind]
    types = {"string": "string", "plurals": "plurals", "array": "string-array|integer-array|array"}[kind]
    named = rf'(?=[^>]*\bname="{re.escape(name)}")'
    # The plain tag, or the <item type="..."> form the scanner also counts.
    return re.compile(
        rf'^[ \t]*<(?:(?P<tag>{tags})\b{named}|item\b{named}(?=[^>]*\btype="(?:{types})"))'
        rf'[^>]*?(?:/>|>.*?</(?(tag)(?P=tag)|item)\s*>)[ \t]*\r?\n',
        re.M | re.S,
    )


def main():
    dead = scan()
    changed_file = sys.argv[sys.argv.index("--changed-file") + 1] if "--changed-file" in sys.argv else None
    if "--check" in sys.argv:
        for kind, name in sorted(dead):
            print(f"{kind}/{name}")
        sys.exit(1 if dead else 0)
    by_file = defaultdict(list)
    for (kind, name), paths in dead.items():
        for path in paths:
            by_file[path].append((kind, name))
    for path, keys in sorted(by_file.items()):
        data = path.read_bytes().decode("utf-8")
        for kind, name in keys:
            data, count = element(kind, name).subn("", data, count=2)
            assert count == 1, f"{path}: {kind}/{name} matched {count} times"
        ET.fromstring(data)
        path.write_bytes(data.encode("utf-8"))
    if dead:
        assert not scan(), "dead resources remain after pruning"
    if changed_file:
        Path(changed_file).write_text("".join(f"{p}\n" for p in sorted(by_file)), encoding="utf-8")
    print(f"Removed {len(dead)} resources from {len(by_file)} files.")


if __name__ == "__main__":
    main()

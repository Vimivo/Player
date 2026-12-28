"""Trim only the packaged, unsigned Material extended icon JAR before app signing."""
import os
from pathlib import Path
import re
from tempfile import TemporaryDirectory
from zipfile import ZipFile

PREFIX = "androidx/compose/material/icons/"
REFERENCE = re.compile(rb"androidx/compose/material/icons/[a-zA-Z0-9_$/]+")


def references(data):
    return {name.decode("ascii") + ".class" for name in REFERENCE.findall(data)}


def trim_icons(directory):
    directory = Path(directory)
    icons = list(directory.glob("material-icons-extended-desktop-*.jar"))
    if len(icons) != 1:
        return
    target = icons[0]
    # References live in JVM constant pools. Include all dependency classes, and
    # follow icon-to-icon references too. Vimivo never loads icons by reflection.
    roots = set()
    for jar in directory.glob("*.jar"):
        if jar != target:
            with ZipFile(jar) as archive:
                for name in archive.namelist():
                    if name.endswith(".class"):
                        roots.update(references(archive.read(name)))
    with TemporaryDirectory(dir=directory) as work:
        output = Path(work) / target.name
        with ZipFile(target) as archive:
            names = archive.namelist()
            if any(name.upper().endswith((".SF", ".RSA", ".DSA", ".EC")) for name in names):
                return
            classes = {name for name in names if name.startswith(PREFIX) and name.endswith(".class")}
            pending = roots & classes
            kept = set()
            while pending:
                name = pending.pop()
                kept.add(name)
                pending.update((references(archive.read(name)) & classes) - kept)
            if not kept or kept == classes:
                return
            with ZipFile(output, "w") as result:
                for entry in archive.infolist():
                    if entry.filename not in classes or entry.filename in kept:
                        result.writestr(entry, archive.read(entry))
        os.replace(output, target)
        print(f"Packaged {len(kept)} of {len(classes)} Material extended icon classes")

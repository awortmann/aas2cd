"""Erzeugt die beiden AASX-Pakete von T45 aus contact-1-0-4.aasx (Testfall T12).

Aufruf aus dem Projektverzeichnis: python3 src/test/resources/t45-aasx-kompression/erzeugen.py
"""
import random
import zipfile
from pathlib import Path

HERE = Path(__file__).parent
BASE = HERE.parent / "t12-aasx-templates" / "contact-1-0-4.aasx"


def package(target, name, data):
    """Kopiert das Basis-Paket und fügt einen zusätzlichen Teil hinzu."""
    with zipfile.ZipFile(BASE) as src, zipfile.ZipFile(
            target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as dst:
        for info in src.infolist():
            dst.writestr(info.filename, src.read(info.filename))
        dst.writestr(name, data)


# 3 MB, alle 400 Bytes ein zufälliges Byte, sonst Nullen: Verhältnis etwa 0,0085
random.seed(1)
pattern = bytearray(3_000_000)
for k in range(0, len(pattern), 400):
    pattern[k] = random.randrange(256)
package(HERE / "kompression-hoch.aasx", "aasx/files/pattern.xml", bytes(pattern))

# 20 MB Nullen: Verhältnis etwa 0,00097, eine Zip-Bombe im Kleinen
package(HERE / "zip-bombe.aasx", "aasx/files/zeros.xml", bytes(20_000_000))

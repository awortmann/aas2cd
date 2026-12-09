#!/usr/bin/env python3
"""Erzeugt die AASX-Testpakete mit JSON-Teil für T26 aus den Testdaten anderer Testfälle.

Aufruf aus diesem Ordner:  python3 erzeuge_pakete.py

Ein AASX-Paket ist ein OPC-Container (ZIP). Die Beziehungskette lautet
_rels/.rels -> aasx/aasx-origin -> aasx/_rels/aasx-origin.rels -> AAS-Teil (aas-spec).
Eclipse AAS4J wählt den Deserializer nach dem Content-Type des AAS-Teils:
text/json oder application/json für JSON, text/xml oder application/xml für XML.
"""

import json
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
RESOURCES = HERE.parent

ORIGIN_REL = "http://admin-shell.io/aasx/relationships/aasx-origin"
SPEC_REL = "http://admin-shell.io/aasx/relationships/aas-spec"
SUPPL_REL = "http://admin-shell.io/aasx/relationships/aas-suppl"
RELS_NS = "http://schemas.openxmlformats.org/package/2006/relationships"
TYPES_NS = "http://schemas.openxmlformats.org/package/2006/content-types"
RELS_TYPE = "application/vnd.openxmlformats-package.relationships+xml"


def relationships(*rels):
    """Inhalt einer .rels-Datei; rels sind Tupel (Typ, Ziel)."""
    items = "".join(
        f'<Relationship Type="{t}" Target="{target}" Id="R{i}" />'
        for i, (t, target) in enumerate(rels, start=1))
    return f'<?xml version="1.0" encoding="utf-8"?><Relationships xmlns="{RELS_NS}">{items}</Relationships>'


def content_types(json_type, extra_defaults=()):
    """[Content_Types].xml mit dem Content-Type für .json und weiteren Endungen."""
    defaults = [("json", json_type), ("rels", RELS_TYPE), *extra_defaults]
    items = "".join(f'<Default Extension="{ext}" ContentType="{ct}" />' for ext, ct in defaults)
    return (f'<?xml version="1.0" encoding="utf-8"?><Types xmlns="{TYPES_NS}">{items}'
            '<Override PartName="/aasx/aasx-origin" ContentType="text/plain" /></Types>')


def write_package(target, spec_name, spec_content, json_type, supplementary=()):
    """Schreibt ein AASX-Paket.

    spec_name     Pfad des AAS-Teils im Paket, z. B. aasx/x/x.aas.json
    spec_content  Inhalt des AAS-Teils (Bytes)
    json_type     Content-Type für .json-Dateien
    supplementary Tupel (Pfad im Paket, Bytes) für Zusatzdateien, die am AAS-Teil hängen
    """
    extra = {(Path(p).suffix[1:], "image/png") for p, _ in supplementary}
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("[Content_Types].xml", content_types(json_type, sorted(extra)))
        z.writestr("_rels/.rels", relationships((ORIGIN_REL, "/aasx/aasx-origin")))
        z.writestr("aasx/aasx-origin", "Intentionally empty.")
        z.writestr("aasx/_rels/aasx-origin.rels", relationships((SPEC_REL, "/" + spec_name)))
        z.writestr(spec_name, spec_content)
        if supplementary:
            folder, name = spec_name.rsplit("/", 1)
            z.writestr(f"{folder}/_rels/{name}.rels",
                       relationships(*((SUPPL_REL, "/" + p) for p, _ in supplementary)))
            for path, content in supplementary:
                z.writestr(path, content)
    print("geschrieben:", target.name)


def json_bytes(path):
    """Kompakt neu serialisiertes JSON einer Testdatei (prüft dabei, dass es gültig ist)."""
    return json.dumps(json.loads(path.read_text(encoding="utf-8")), ensure_ascii=False,
                      indent=1).encode("utf-8")


def main():
    hsebom = RESOURCES / "t12-aasx-templates" / "hsebom-1-1-2.json"
    nameplate = RESOURCES / "t12-aasx-templates" / "nameplate-3-0-3.json"
    nameplate_aasx = RESOURCES / "t12-aasx-templates" / "nameplate-3-0-3.aasx"
    milling = RESOURCES / "t06-instanzmodell-fraesmaschine" / "milling-machine.json"

    # 1. HSEBoM-Template, Content-Type application/json
    write_package(HERE / "hsebom-json.aasx", "aasx/BillofMaterialAAS/BillofMaterialAAS.aas.json",
                  json_bytes(hsebom), "application/json")

    # 2. Digital Nameplate mit den Zusatzdateien des IDTA-Pakets, Content-Type text/json
    with zipfile.ZipFile(nameplate_aasx) as z:
        pictures = [(n, z.read(n)) for n in z.namelist() if n.startswith("aasx/files/")]
    write_package(HERE / "nameplate-json.aasx",
                  "aasx/DigitalNameplateAAS/DigitalNameplateAAS.aas.json",
                  json_bytes(nameplate), "text/json", pictures)

    # 3. Instanzmodell mit Operationen, Referenzen und Relation
    write_package(HERE / "milling-machine-json.aasx", "aasx/MillingMachine/MillingMachine.aas.json",
                  json_bytes(milling), "application/json")

    # 4. Defekter JSON-Teil: nach der Hälfte abgeschnitten
    content = json_bytes(milling)
    write_package(HERE / "abgeschnittener-json-teil.aasx", "aasx/Broken/Broken.aas.json",
                  content[: len(content) // 2], "application/json")

    # Vergleichsdateien für die Normalform-Vergleiche
    for source in (hsebom, nameplate, milling):
        (HERE / source.name).write_bytes(source.read_bytes())
        print("kopiert:", source.name)
    (HERE / "hsebom-1-1-2.aasx").write_bytes(
        (RESOURCES / "t12-aasx-templates" / "hsebom-1-1-2.aasx").read_bytes())
    print("kopiert: hsebom-1-1-2.aasx")


if __name__ == "__main__":
    main()

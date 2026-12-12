#!/usr/bin/env python3
"""Erzeugt die Testdateien für T44 (Metamodell V3.1).

Aufruf aus diesem Ordner:  python3 erzeuge_dateien.py

Aus einer gemeinsamen Beschreibung entstehen dieselben Inhalte als JSON, als XML mit dem
Namespace https://admin-shell.io/aas/3/1 und als AASX-Paket mit diesem XML-Teil. Dazu kommt das
Digital Nameplate aus T11 mit 3/1- statt 3/0-Namespace.

Verwendete V3.1-Konstrukte:
- assetKind "Role",
- idShorts mit Bindestrich,
- Entities ohne entityType (eine davon mit globalAssetId),
- File ohne contentType,
- Listenelemente mit idShort,
- RelationshipElement ohne first und second.
Dazu kommen zwei Listen ohne bzw. mit orderRelevant = false, für den Standardwert true.
"""

import json
import sys
import zipfile
from pathlib import Path
from xml.sax.saxutils import escape

HERE = Path(__file__).resolve().parent
RESOURCES = HERE.parent
NS31 = "https://admin-shell.io/aas/3/1"

sys.path.insert(0, str(RESOURCES / "t26-aasx-json-teil"))
from erzeuge_pakete import ORIGIN_REL, SPEC_REL, relationships  # noqa: E402


def prop(id_short, value_type, value):
    return {"idShort": id_short, "modelType": "Property", "valueType": value_type,
            "value": value}


def collection(id_short, *elements):
    c = {"modelType": "SubmodelElementCollection", "value": list(elements)}
    if id_short:
        c["idShort"] = id_short
    return c


ENVIRONMENT = {
    "assetAdministrationShells": [{
        "idShort": "Robot-Arm",
        "id": "urn:t44:aas:robot",
        "modelType": "AssetAdministrationShell",
        "assetInformation": {"assetKind": "Role", "globalAssetId": "urn:t44:asset:robot"},
        "submodels": [{"type": "ModelReference",
                       "keys": [{"type": "Submodel", "value": "urn:t44:sm:robot"}]}],
    }],
    "submodels": [{
        "idShort": "Robot-Data",
        "id": "urn:t44:sm:robot",
        "kind": "Instance",
        "modelType": "Submodel",
        "submodelElements": [
            prop("Serial-No", "xs:string", "R-42"),
            {"idShort": "Gripper", "modelType": "Entity",
             "statements": [prop("Force", "xs:double", "12.5")]},
            {"idShort": "Base", "modelType": "Entity", "globalAssetId": "urn:t44:asset:base",
             "statements": [prop("Height", "xs:double", "0.8")]},
            {"idShort": "Manual", "modelType": "File", "value": "https://example.org/manual.pdf"},
            {"idShort": "Axes", "modelType": "SubmodelElementList",
             "typeValueListElement": "SubmodelElementCollection",
             "value": [collection("Axis1", prop("Angle", "xs:double", "90")),
                       collection("Axis2", prop("Angle", "xs:double", "45")),
                       collection(None, prop("Angle", "xs:double", "0"))]},
            {"idShort": "Tools", "modelType": "SubmodelElementList", "orderRelevant": False,
             "typeValueListElement": "SubmodelElementCollection",
             "value": [collection(None, prop("Name", "xs:string", "drill"))]},
            {"idShort": "Mounted", "modelType": "RelationshipElement"},
        ],
    }],
}

# XML element names and child order of the schema, for the parts used here
XML_ORDER = {
    "assetAdministrationShell": ["idShort", "id", "assetInformation", "submodels"],
    "assetInformation": ["assetKind", "globalAssetId"],
    "submodel": ["idShort", "id", "kind", "submodelElements"],
    "property": ["idShort", "valueType", "value"],
    "entity": ["idShort", "statements", "globalAssetId"],
    "file": ["idShort", "value"],
    "submodelElementList": ["idShort", "orderRelevant", "typeValueListElement", "value"],
    "submodelElementCollection": ["idShort", "value"],
    "relationshipElement": ["idShort"],
    "reference": ["type", "keys"],
    "key": ["type", "value"],
}


def xml_element(tag, node, indent):
    """XML for one object of the JSON serialization."""
    pad = "  " * indent
    parts = [f"{pad}<{tag}>"]
    for name in XML_ORDER[tag]:
        if name not in node:
            continue
        value = node[name]
        if name in ("submodelElements", "statements") or (name == "value" and isinstance(value, list)):
            parts.append(f"{pad}  <{name}>")
            for child in value:
                child_tag = child["modelType"][0].lower() + child["modelType"][1:]
                parts.append(xml_element(child_tag, child, indent + 2))
            parts.append(f"{pad}  </{name}>")
        elif name == "submodels":
            parts.append(f"{pad}  <submodels>")
            parts.extend(xml_element("reference", r, indent + 2) for r in value)
            parts.append(f"{pad}  </submodels>")
        elif name == "keys":
            parts.append(f"{pad}  <keys>")
            parts.extend(xml_element("key", k, indent + 2) for k in value)
            parts.append(f"{pad}  </keys>")
        elif name == "assetInformation":
            parts.append(xml_element("assetInformation", value, indent + 1))
        else:
            text = str(value).lower() if isinstance(value, bool) else escape(str(value))
            parts.append(f"{pad}  <{name}>{text}</{name}>")
    parts.append(f"{pad}</{tag}>")
    return "\n".join(parts)


def environment_xml():
    shells = "\n".join(xml_element("assetAdministrationShell", s, 2)
                       for s in ENVIRONMENT["assetAdministrationShells"])
    submodels = "\n".join(xml_element("submodel", s, 2) for s in ENVIRONMENT["submodels"])
    return (f'<?xml version="1.0" encoding="UTF-8"?>\n<environment xmlns="{NS31}">\n'
            f"  <assetAdministrationShells>\n{shells}\n  </assetAdministrationShells>\n"
            f"  <submodels>\n{submodels}\n  </submodels>\n</environment>\n")


def write_aasx(target, spec_name, spec_content):
    """AASX package with one XML part, as written by the AASX Package Explorer."""
    types = ('<?xml version="1.0" encoding="utf-8"?><Types xmlns="http://schemas.openxmlformats.org/'
             'package/2006/content-types"><Default Extension="xml" ContentType="text/xml" />'
             '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.'
             'relationships+xml" /><Override PartName="/aasx/aasx-origin" ContentType="text/plain" />'
             "</Types>")
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("[Content_Types].xml", types)
        z.writestr("_rels/.rels", relationships((ORIGIN_REL, "/aasx/aasx-origin")))
        z.writestr("aasx/aasx-origin", "Intentionally empty.")
        z.writestr("aasx/_rels/aasx-origin.rels", relationships((SPEC_REL, "/" + spec_name)))
        z.writestr(spec_name, spec_content)


def main():
    (HERE / "robot-v31.json").write_text(
        json.dumps(ENVIRONMENT, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    xml = environment_xml()
    (HERE / "robot-v31.xml").write_text(xml, encoding="utf-8")
    write_aasx(HERE / "robot-v31.aasx", "aasx/RobotArm/RobotArm.aas.xml", xml.encode("utf-8"))
    nameplate = (RESOURCES / "t11-xml-nameplate" / "nameplate-3-0-3.xml").read_text(encoding="utf-8")
    assert "https://admin-shell.io/aas/3/0" in nameplate
    (HERE / "nameplate-3-0-3-ns31.xml").write_text(
        nameplate.replace("https://admin-shell.io/aas/3/0", NS31), encoding="utf-8")
    print("geschrieben: robot-v31.json, robot-v31.xml, robot-v31.aasx, nameplate-3-0-3-ns31.xml")


if __name__ == "__main__":
    main()

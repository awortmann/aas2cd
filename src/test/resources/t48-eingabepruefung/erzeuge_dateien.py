#!/usr/bin/env python3
"""Erzeugt die Testdateien für T48 (Prüfung der AAS-Eingabe).

Aufruf aus diesem Ordner:  python3 erzeuge_dateien.py

fehler.json, fehler.xml und fehler.aasx enthalten dieselben absichtlichen Fehler (darunter eine
Referenz, deren Schlüssel nach einer Liste kein Index ist, AASd-128); die JSON-Datei
zusätzlich zwei, die AAS4J beim Lesen von XML nicht durchlassen würde (unbekannter valueType,
unbekannter modelType), eine leere Liste und einen leeren Text. syntax.json und syntax.xml sind nicht lesbar.
"""

import json
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "t26-aasx-json-teil"))
from erzeuge_pakete import ORIGIN_REL, SPEC_REL, relationships  # noqa: E402


def prop(id_short, value_type, value, qualifiers=None):
    p = {"modelType": "Property", "idShort": id_short, "valueType": value_type, "value": value}
    if qualifiers:
        p["qualifiers"] = qualifiers
    return p


ELEMENTS = [
    prop("Speed", "xs:int", "abc"),
    prop("Speed", "xs:int", "12"),
    prop("Ratio", "xs:double", "1.5"),
    prop("Count", "xs:byte", "300"),
    prop("Produced", "xs:date", "2023-02-30"),
    prop("Mode", "xs:string", "Auto",
         [{"type": "SMT/Cardinality", "valueType": "xs:string", "value": "Many"}]),
    {"modelType": "Range", "idShort": "Travel", "valueType": "xs:double", "min": "500", "max": "10"},
    {"modelType": "SubmodelElementList", "idShort": "Limits",
     "typeValueListElement": "Property", "valueTypeListElement": "xs:int",
     "value": [{"modelType": "Property", "valueType": "xs:int", "value": "1"},
               {"modelType": "Range", "valueType": "xs:int", "min": "1", "max": "2"}]},
    # AASd-128: after a SubmodelElementList the key must be the index of the item
    {"modelType": "ReferenceElement", "idShort": "Drive",
     "value": {"type": "ModelReference", "keys": [
         {"type": "Submodel", "value": "urn:t48:sm"},
         {"type": "SubmodelElementList", "value": "Limits"},
         {"type": "Property", "value": "Speed"}]}},
]

JSON_ONLY = [
    {"modelType": "Property", "idShort": "Torque", "valueType": "xs:dbl", "value": "1"},
    {"modelType": "Proprety", "idShort": "Typo"},
    {"modelType": "SubmodelElementCollection", "idShort": "Spare", "value": []},
    {"modelType": "MultiLanguageProperty", "idShort": "Fax",
     "value": [{"language": "en", "text": "+49 711 0"}, {"language": "de", "text": ""}]},
]


def environment(json_only):
    return {"submodels": [
        {"modelType": "Submodel", "id": "urn:t48:sm", "idShort": "Machine data", "kind": "Instance",
         "submodelElements": ELEMENTS + (JSON_ONLY if json_only else [])},
        {"modelType": "Submodel", "id": "urn:t48:sm", "idShort": "Copy", "kind": "Instance"},
    ]}


def xml_property(p, tag="property"):
    quals = ""
    for q in p.get("qualifiers", []):
        quals += (f"<qualifiers><qualifier><type>{q['type']}</type><valueType>{q['valueType']}"
                  f"</valueType><value>{q['value']}</value></qualifier></qualifiers>")
    id_short = f"<idShort>{p['idShort']}</idShort>" if "idShort" in p else ""
    return (f"<{tag}>{id_short}{quals}<valueType>{p['valueType']}</valueType>"
            f"<value>{p['value']}</value></{tag}>")


def xml():
    e = ELEMENTS
    lines = [xml_property(p) for p in e[:6]]
    r = e[6]
    lines.append(f"<range><idShort>{r['idShort']}</idShort><valueType>{r['valueType']}</valueType>"
                 f"<min>{r['min']}</min><max>{r['max']}</max></range>")
    lines.append("<submodelElementList><idShort>Limits</idShort>"
                 "<typeValueListElement>Property</typeValueListElement>"
                 "<valueTypeListElement>xs:int</valueTypeListElement><value>"
                 "<property><valueType>xs:int</valueType><value>1</value></property>"
                 "<range><valueType>xs:int</valueType><min>1</min><max>2</max></range>"
                 "</value></submodelElementList>")
    keys = "".join(f"<key><type>{k['type']}</type><value>{k['value']}</value></key>"
                   for k in e[8]["value"]["keys"])
    lines.append(f"<referenceElement><idShort>{e[8]['idShort']}</idShort><value>"
                 f"<type>ModelReference</type><keys>{keys}</keys></value></referenceElement>")
    body = "\n          ".join(lines)
    return f"""<?xml version="1.0" encoding="UTF-8"?>
<environment xmlns="https://admin-shell.io/aas/3/0">
  <submodels>
    <submodel>
      <idShort>Machine data</idShort>
      <id>urn:t48:sm</id>
      <kind>Instance</kind>
      <submodelElements>
          {body}
      </submodelElements>
    </submodel>
    <submodel>
      <idShort>Copy</idShort>
      <id>urn:t48:sm</id>
      <kind>Instance</kind>
    </submodel>
  </submodels>
</environment>
"""


def main():
    (HERE / "fehler.json").write_text(json.dumps(environment(True), indent=2) + "\n",
                                      encoding="utf-8")
    (HERE / "fehler.xml").write_text(xml(), encoding="utf-8")
    (HERE / "syntax.json").write_text('{\n  "submodels": [\n    { "idShort": "A" "id": "x" }\n  ]\n}\n',
                                      encoding="utf-8")
    (HERE / "syntax.xml").write_text('<?xml version="1.0" encoding="UTF-8"?>\n'
                                     '<environment xmlns="https://admin-shell.io/aas/3/0">\n'
                                     '  <submodels>\n    <submodel>\n  </submodels>\n</environment>\n',
                                     encoding="utf-8")
    types = ('<?xml version="1.0" encoding="utf-8"?><Types xmlns="http://schemas.openxmlformats.org/'
             'package/2006/content-types"><Default Extension="xml" ContentType="text/xml" />'
             '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.'
             'relationships+xml" /><Override PartName="/aasx/aasx-origin" ContentType="text/plain" />'
             "</Types>")
    spec = "aasx/Machine/Machine.aas.xml"
    with zipfile.ZipFile(HERE / "fehler.aasx", "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("[Content_Types].xml", types)
        z.writestr("_rels/.rels", relationships((ORIGIN_REL, "/aasx/aasx-origin")))
        z.writestr("aasx/aasx-origin", "Intentionally empty.")
        z.writestr("aasx/_rels/aasx-origin.rels", relationships((SPEC_REL, "/" + spec)))
        z.writestr(spec, xml())
    print("geschrieben: fehler.json, fehler.xml, fehler.aasx, syntax.json, syntax.xml")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Erzeugt die Testdateien für T46 (Eingaben für das Metamodell V1.0 und V2.0).

Aufruf aus diesem Ordner:  python3 erzeuge_dateien.py

Die Dateien sind kleine, aber typische Beispiele der alten Serialisierungen:
- JSON V2.0: modelType als Objekt, identification statt id, eigener Abschnitt assets,
- XML V2.0 und V1.0: Namespace http://www.admin-shell.io/aas/2/0 bzw. …/1/0,
- AASX mit XML-Teil für V2.0.
"""

import json
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "t26-aasx-json-teil"))
from erzeuge_pakete import ORIGIN_REL, SPEC_REL, relationships  # noqa: E402

V2_JSON = {
    "assetAdministrationShells": [{
        "idShort": "Machine", "identification": {"idType": "IRI", "id": "urn:t46:aas"},
        "modelType": {"name": "AssetAdministrationShell"},
        "asset": {"keys": [{"type": "Asset", "local": True, "value": "urn:t46:asset",
                            "idType": "IRI"}]},
        "submodels": [{"keys": [{"type": "Submodel", "local": True, "value": "urn:t46:sm",
                                 "idType": "IRI"}]}],
    }],
    "assets": [{"idShort": "Asset", "identification": {"idType": "IRI", "id": "urn:t46:asset"},
                "kind": "Instance", "modelType": {"name": "Asset"}}],
    "submodels": [{
        "idShort": "Data", "identification": {"idType": "IRI", "id": "urn:t46:sm"},
        "kind": "Instance", "modelType": {"name": "Submodel"},
        "submodelElements": [{"idShort": "Speed", "modelType": {"name": "Property"},
                              "valueType": "double", "value": "12.5"}],
    }],
    "conceptDescriptions": [],
}


def xml(version):
    return f"""<?xml version="1.0" encoding="UTF-8"?>
<aas:aasenv xmlns:aas="http://www.admin-shell.io/aas/{version}/0">
  <aas:assetAdministrationShells>
    <aas:assetAdministrationShell>
      <aas:idShort>Machine</aas:idShort>
      <aas:identification idType="IRI">urn:t46:aas</aas:identification>
    </aas:assetAdministrationShell>
  </aas:assetAdministrationShells>
  <aas:submodels>
    <aas:submodel>
      <aas:idShort>Data</aas:idShort>
      <aas:identification idType="IRI">urn:t46:sm</aas:identification>
      <aas:submodelElements>
        <aas:submodelElement>
          <aas:property>
            <aas:idShort>Speed</aas:idShort>
            <aas:valueType>double</aas:valueType>
            <aas:value>12.5</aas:value>
          </aas:property>
        </aas:submodelElement>
      </aas:submodelElements>
    </aas:submodel>
  </aas:submodels>
</aas:aasenv>
"""


def main():
    (HERE / "machine-v2.json").write_text(json.dumps(V2_JSON, indent=2) + "\n", encoding="utf-8")
    (HERE / "machine-v2.xml").write_text(xml(2), encoding="utf-8")
    (HERE / "machine-v1.xml").write_text(xml(1), encoding="utf-8")
    types = ('<?xml version="1.0" encoding="utf-8"?><Types xmlns="http://schemas.openxmlformats.org/'
             'package/2006/content-types"><Default Extension="xml" ContentType="text/xml" />'
             '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.'
             'relationships+xml" /><Override PartName="/aasx/aasx-origin" ContentType="text/plain" />'
             "</Types>")
    spec = "aasx/Machine/Machine.aas.xml"
    with zipfile.ZipFile(HERE / "machine-v2.aasx", "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("[Content_Types].xml", types)
        z.writestr("_rels/.rels", relationships((ORIGIN_REL, "/aasx/aasx-origin")))
        z.writestr("aasx/aasx-origin", "Intentionally empty.")
        z.writestr("aasx/_rels/aasx-origin.rels", relationships((SPEC_REL, "/" + spec)))
        z.writestr(spec, xml(2))
    print("geschrieben: machine-v2.json, machine-v2.xml, machine-v1.xml, machine-v2.aasx")


if __name__ == "__main__":
    main()

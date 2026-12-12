"""Erzeugt die kleinen Beispielmodelle für Kapitel 3 des Handbuchs (beispiele/k3-*.json).

Jedes Beispiel ist ein AAS-Environment mit einem Instanz-Submodel, damit aas2cd daraus ein
Klassen- und ein Objektdiagramm erzeugt. Aufruf: python3 docs/handbuch/make_examples.py
"""
import json
import os

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "beispiele")


def gref(value):
    return {"type": "ExternalReference",
            "keys": [{"type": "GlobalReference", "value": value}]}


def mref(*keys):
    return {"type": "ModelReference",
            "keys": [{"type": t, "value": v} for t, v in keys]}


def prop(id_short, value_type, value=None, **extra):
    p = {"modelType": "Property"}
    if id_short is not None:
        p["idShort"] = id_short
    p["valueType"] = value_type
    if value is not None:
        p["value"] = value
    p.update(extra)
    return p


def card(value):
    return [{"type": "SMT/Cardinality", "valueType": "xs:string", "value": value}]


def submodel(id_short, elements, sem=None):
    sm = {"modelType": "Submodel", "id": "urn:example:sm:" + id_short.lower(),
          "idShort": id_short, "kind": "Instance", "submodelElements": elements}
    if sem:
        sm["semanticId"] = gref(sem)
    return sm


def env(*submodels, shells=(), concepts=()):
    e = {"submodels": list(submodels)}
    if shells:
        e["assetAdministrationShells"] = list(shells)
    if concepts:
        e["conceptDescriptions"] = list(concepts)
    return e


SM = "urn:example:sm:"
EXAMPLES = {
    "submodel": env(submodel("Machine", [
        prop("SerialNumber", "xs:string", "M-4711"),
        prop("YearOfConstruction", "xs:int", "2024")],
        sem="urn:example:Machine")),
    "property": env(submodel("Drill", [
        prop("MaxSpeed", "xs:int", "1200", qualifiers=card("One")),
        prop("Coolant", "xs:boolean", "true", qualifiers=card("ZeroToOne")),
        prop("CycleTime", "xs:duration", "PT2M"),
        prop("Torque", "xs:double", "35.5", semanticId=gref("urn:example:cd:Torque"))])),
    "multilanguageproperty": env(submodel("Product", [
        {"modelType": "MultiLanguageProperty", "idShort": "ProductName", "value": [
            {"language": "en", "text": "Milling machine"},
            {"language": "de", "text": "Fräsmaschine"}]}])),
    "range": env(submodel("Axis", [
        {"modelType": "Range", "idShort": "Travel", "valueType": "xs:double",
         "min": "0", "max": "500"}])),
    "file-blob": env(submodel("Documentation", [
        {"modelType": "File", "idShort": "Manual", "contentType": "application/pdf",
         "value": "/aasx/manual.pdf"},
        {"modelType": "Blob", "idShort": "Configuration", "contentType": "application/xml",
         "value": "PGNvbmZpZy8+"}])),
    "collection": env(submodel("Machine", [
        {"modelType": "SubmodelElementCollection", "idShort": "Spindle", "value": [
            prop("Speed", "xs:int", "8000"),
            prop("Power", "xs:double", "11.0")]}])),
    "list": env(submodel("Machine", [
        {"modelType": "SubmodelElementList", "idShort": "Axes",
         "typeValueListElement": "SubmodelElementCollection", "value": [
             {"modelType": "SubmodelElementCollection", "value": [
                 prop("Name", "xs:string", "X"), prop("Position", "xs:double", "12.5")]},
             {"modelType": "SubmodelElementCollection", "value": [
                 prop("Name", "xs:string", "Y"), prop("Position", "xs:double", "40.0")]}]},
        {"modelType": "SubmodelElementList", "idShort": "AlarmCodes",
         "typeValueListElement": "Property", "valueTypeListElement": "xs:int", "value": [
             prop(None, "xs:int", "17"), prop(None, "xs:int", "42")]}])),
    "entity": env(submodel("Plant", [
        {"modelType": "Entity", "idShort": "Motor", "entityType": "SelfManagedEntity",
         "globalAssetId": "urn:example:asset:motor-1",
         "specificAssetIds": [{"name": "serialNumber", "value": "SN-1"}],
         "statements": [prop("Power", "xs:double", "7.5")]},
        {"modelType": "Entity", "idShort": "Gearbox", "entityType": "CoManagedEntity",
         "statements": [prop("Ratio", "xs:double", "3.5")]}])),
    "reference": env(submodel("Machine", [
        {"modelType": "SubmodelElementCollection", "idShort": "Spindle",
         "value": [prop("Speed", "xs:int", "8000")]},
        {"modelType": "ReferenceElement", "idShort": "ActiveUnit",
         "value": mref(("Submodel", SM + "machine"), ("SubmodelElementCollection", "Spindle"))},
        {"modelType": "ReferenceElement", "idShort": "Datasheet",
         "value": gref("https://example.com/datasheet.pdf")}])),
    "relationship": env(submodel("Machine", [
        {"modelType": "Entity", "idShort": "Controller", "entityType": "CoManagedEntity",
         "statements": [prop("Firmware", "xs:string", "2.1")]},
        {"modelType": "Entity", "idShort": "Spindle", "entityType": "CoManagedEntity",
         "statements": [prop("Speed", "xs:int", "8000")]},
        {"modelType": "RelationshipElement", "idShort": "Controls",
         "first": mref(("Submodel", SM + "machine"), ("Entity", "Controller")),
         "second": mref(("Submodel", SM + "machine"), ("Entity", "Spindle"))}])),
    "operation": env(submodel("Control", [
        {"modelType": "Operation", "idShort": "StartProgram",
         "inputVariables": [{"value": prop("Program", "xs:string", "P1")}],
         "outputVariables": [{"value": prop("Accepted", "xs:boolean", "true")}]},
        {"modelType": "Operation", "idShort": "Calibrate",
         "inputVariables": [{"value": prop("Axis", "xs:string", "X")}],
         "outputVariables": [{"value": prop("Deviation", "xs:double", "0.02")},
                             {"value": prop("Passed", "xs:boolean", "true")}],
         "inoutputVariables": [{"value": prop("Offset", "xs:double", "0.15")}]}])),
    "event": env(submodel("Monitoring", [
        prop("Temperature", "xs:double", "71.5"),
        {"modelType": "BasicEventElement", "idShort": "Overheated",
         "observed": mref(("Submodel", SM + "monitoring"), ("Property", "Temperature")),
         "direction": "output", "state": "on", "messageTopic": "machine/overheated",
         "lastUpdate": "2026-12-11T08:00:00Z"}])),
    "capability": env(submodel("Capabilities", [
        {"modelType": "SubmodelElementCollection", "idShort": "Drilling", "value": [
            {"modelType": "Capability", "idShort": "DrillingCapability",
             "semanticId": gref("urn:example:cap:Drilling")},
            prop("MaxDepth", "xs:double", "120")]}])),
    "shell": env(submodel("Nameplate", [prop("ManufacturerName", "xs:string", "ACME")]),
                 shells=[{"modelType": "AssetAdministrationShell", "id": "urn:example:aas:pump",
                          "idShort": "PumpAAS",
                          "assetInformation": {"assetKind": "Instance",
                                               "globalAssetId": "urn:example:asset:pump-1",
                                               "assetType": "urn:example:type:pump"},
                          "submodels": [mref(("Submodel", SM + "nameplate"))]}]),
    "qualifier": env(submodel("Settings", [
        prop("Mode", "xs:string", "Auto",
             qualifiers=[{"type": "SMT/FormChoices", "valueType": "xs:string",
                          "value": "Auto;Manual;Off"}]),
        prop("Condition", "xs:string", "good",
             qualifiers=[{"type": "SMT/AllowedValue", "valueType": "xs:string",
                          "value": "^(good|bad)$"}]),
        prop("Limit", "xs:double", "80",
             qualifiers=[{"type": "SMT/Cardinality", "valueType": "xs:string",
                          "value": "ZeroToOne"},
                         {"type": "SMT/AllowedRange", "valueType": "xs:string",
                          "value": "[0, 100]"}])])),
    "conceptdescription": env(
        submodel("Tool", [prop("ShankDiameter", "xs:double", "12",
                               semanticId=gref("urn:example:cd:ShankDiameter"))]),
        concepts=[{"modelType": "ConceptDescription", "id": "urn:example:cd:ShankDiameter",
                   "idShort": "ShankDiameter", "embeddedDataSpecifications": [{
                       "dataSpecification": gref("https://admin-shell.io/DataSpecificationTemplates/DataSpecificationIEC61360/3/0"),
                       "dataSpecificationContent": {
                           "modelType": "DataSpecificationIec61360",
                           "preferredName": [{"language": "en", "text": "Shank diameter"}],
                           "symbol": "d", "unit": "mm", "dataType": "REAL_MEASURE",
                           "definition": [{"language": "en",
                                           "text": "Diameter of the tool shank."}]}}]}]),
}


def main():
    os.makedirs(HERE, exist_ok=True)
    for name, environment in EXAMPLES.items():
        path = os.path.join(HERE, "k3-" + name + ".json")
        with open(path, "w", encoding="utf-8") as f:
            json.dump(environment, f, indent=2, ensure_ascii=False)
            f.write("\n")
    print("wrote", len(EXAMPLES), "examples to", HERE)


if __name__ == "__main__":
    main()

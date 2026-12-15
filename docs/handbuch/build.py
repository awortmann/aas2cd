"""Erzeugt das Handbuch docs/handbuch/index.html aus vorlage.html und echten aas2cd-Ausgaben.

Jedes Beispiel wird mit dem CLI-Jar übersetzt (Klassendiagramm, Objektdiagramm, beide als SVG).
In der Vorlage stehen Platzhalter, die durch die Ergebnisse ersetzt werden:

  {{json:ID}}            erste Eingabedatei des Beispiels als JSON
  {{elements:ID:N:A,B}}  Submodel-Elemente A, B des ersten Submodels der Eingabedatei mit Index N (ab 0)
  {{cd:ID}}  {{od:ID}}   Klassen- bzw. Objektdiagramm als Text (ohne Kopfkommentar)
  {{cdsvg:ID}}  {{odsvg:ID}}  Klassen- bzw. Objektdiagramm als eingebettete SVG-Grafik
  {{stats:ID}}           Anzahl der Klassen, Enums, Assoziationen, Objekte und Links
  {{notes:ID}}           Übersetzungshinweise als Liste

Aufruf nach "mvn package" im Projektverzeichnis:  python3 docs/handbuch/build.py
"""
import base64
import html
import json
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
JAR = os.path.join(ROOT, "target", "aas2cd-cli.jar")
OUT = os.path.join(ROOT, "target", "handbuch")
TESTS = os.path.join(ROOT, "src", "test", "resources")

EXAMPLES = {
    "fraesmaschine": ("MillingMachine",
                      [os.path.join(TESTS, "t06-instanzmodell-fraesmaschine", "milling-machine.json")]),
    "nameplate": ("Nameplate",
                  [os.path.join(TESTS, "t30-template-instanz", "nameplate-4-0-template.json"),
                   os.path.join(TESTS, "t30-template-instanz", "nameplate-4-0-example.json")]),
    "nameplate-variante": ("Nameplate",
                           [os.path.join(TESTS, "t30-template-instanz", "nameplate-4-0-template.json"),
                            os.path.join(TESTS, "t30-template-instanz",
                                         "nameplate-4-0-instance-variant.json")]),
}
for f in sorted(os.listdir(os.path.join(HERE, "beispiele"))):
    if f.startswith("k3-") and f.endswith(".json"):
        EXAMPLES[f[:-5]] = ("Beispiel", [os.path.join(HERE, "beispiele", f)])


def run(example_id):
    """Translates one example; returns texts, SVGs, statistics and notes."""
    name, files = EXAMPLES[example_id]
    out = os.path.join(OUT, example_id)
    os.makedirs(out, exist_ok=True)
    cd_file = os.path.join(out, name + ".cd")
    for stale in (name + ".od", "cd.svg", "od.svg"):
        if os.path.exists(os.path.join(out, stale)):
            os.remove(os.path.join(out, stale))
    cmd = ["java", "-jar", JAR, "-n", name, "-o", cd_file,
           "--svg", os.path.join(out, "cd.svg"), "--od-svg", os.path.join(out, "od.svg")] + files
    proc = subprocess.run(cmd, capture_output=True, text=True)
    if proc.returncode != 0:
        sys.exit("aas2cd failed for %s:\n%s" % (example_id, proc.stderr))
    result = {"cd": read(cd_file), "od": read(os.path.join(out, name + ".od")),
              "cdsvg": read(os.path.join(out, "cd.svg")),
              "odsvg": read(os.path.join(out, "od.svg")), "files": files}
    cd_stats = re.search(r"\((\d+) classes, (\d+) enums, (\d+) associations\)", proc.stderr)
    od_stats = re.search(r"\((\d+) objects, (\d+) links\)", proc.stderr)
    result["stats"] = (cd_stats.groups() if cd_stats else None,
                       od_stats.groups() if od_stats else None)
    result["notes"] = [line[len("note: "):] for line in proc.stderr.splitlines()
                       if line.startswith("note: ")]
    return result


def read(path):
    if not os.path.exists(path):
        return None
    with open(path, encoding="utf-8") as f:
        return f.read()


def strip_header(text):
    """Drops the generated header comment and the standard imports of class diagrams."""
    text = re.sub(r"\A/\*.*?\*/\s*", "", text, flags=re.S)
    text = re.sub(r"^import java\.(util|lang)\.\*;\n", "", text, flags=re.M)
    return text.strip() + "\n"


# stereotypes, or keywords outside of them; one pass, so that inserted markup is not matched again
TOKENS = re.compile(r"(&lt;&lt;.*?&gt;&gt;)|\b(?:classdiagram|objectdiagram|class|enum|composition"
                    r"|association|link|import|package)\b")


def highlight(text):
    """HTML with light syntax highlighting for CD4Code and OD4Development."""
    out = []
    for line in html.escape(text).splitlines():
        if line.lstrip().startswith("//"):
            out.append('<span class="tok-comment">%s</span>' % line)
            continue
        out.append(TOKENS.sub(lambda m: '<span class="tok-%s">%s</span>'
                              % ("stereo" if m.group(1) else "kw", m.group(0)), line))
    return "\n".join(out)


def code(text, language):
    return '<pre class="code %s"><code>%s</code></pre>' % (language, highlight(text))


def svg(text, alt):
    data = base64.b64encode(text.encode("utf-8")).decode("ascii")
    return ('<figure class="diagram"><img alt="%s" src="data:image/svg+xml;base64,%s">'
            '<figcaption>%s – zum Vergrößern anklicken</figcaption></figure>'
            % (html.escape(alt), data, html.escape(alt)))


def json_block(value):
    return ('<pre class="code json"><code>%s</code></pre>'
            % html.escape(json.dumps(value, indent=2, ensure_ascii=False)))


def elements(result, index, id_shorts):
    with open(result["files"][int(index)], encoding="utf-8") as f:
        environment = json.load(f)
    wanted = id_shorts.split(",")
    found = [e for e in environment["submodels"][0]["submodelElements"]
             if e.get("idShort") in wanted]
    return json_block(found)


def stats(result):
    cd, od = result["stats"]
    parts = []
    if cd:
        parts.append("%s Klassen, %s Enums, %s Assoziationen" % cd)
    if od:
        parts.append("%s Objekte, %s Links" % od)
    return "; ".join(parts)


def notes(result):
    if not result["notes"]:
        return "<p>Keine Hinweise.</p>"
    return "<ul class=\"notes\">%s</ul>" % "".join(
        "<li><code>%s</code></li>" % html.escape(n) for n in result["notes"])


def main():
    if not os.path.exists(JAR):
        sys.exit("missing %s – run 'mvn package' first" % JAR)
    with open(os.path.join(HERE, "vorlage.html"), encoding="utf-8") as f:
        page = f.read()
    results = {}

    def get(example_id):
        if example_id not in results:
            if example_id not in EXAMPLES:
                sys.exit("unknown example " + example_id)
            results[example_id] = run(example_id)
        return results[example_id]

    def replace(match):
        kind, args = match.group(1), match.group(2).split(":")
        r = get(args[0])
        if kind == "json":
            with open(r["files"][0], encoding="utf-8") as f:
                return json_block(json.load(f))
        if kind == "elements":
            return elements(r, args[1], args[2])
        if kind in ("cd", "od"):
            if r[kind] is None:
                sys.exit("%s has no %s" % (args[0], kind))
            return code(strip_header(r[kind]), kind)
        if kind in ("cdsvg", "odsvg"):
            if r[kind] is None:
                sys.exit("%s has no %s" % (args[0], kind))
            label = "Klassendiagramm" if kind == "cdsvg" else "Objektdiagramm"
            return svg(r[kind], label)
        if kind == "stats":
            return stats(r)
        if kind == "notes":
            return notes(r)
        sys.exit("unknown placeholder " + kind)

    page = re.sub(r"\{\{(json|elements|cd|od|cdsvg|odsvg|stats|notes):([^}]+)\}\}", replace, page)
    target = os.path.join(HERE, "index.html")
    with open(target, "w", encoding="utf-8") as f:
        f.write(page)
    print("wrote %s (%d examples)" % (target, len(results)))


if __name__ == "__main__":
    main()

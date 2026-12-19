"""Export the local French course to a reviewable UTF-8 TSV without Android or a database."""
from collections import Counter
import csv
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/resources"


def read(resource):
    return json.loads((RES / resource).read_text(encoding="utf-8"))


def join(values):
    return " · ".join(values)


def export(path):
    pack = next(p for p in read("courses/index-v1.json") if p["id"] == "de-fr")
    course = read(f"courses/de-fr-v{pack['revision']}.json")
    supplement = course["supplement"]
    scenes = {x["id"]: x for x in supplement["conversations"]}
    fields = {x["path"]["topic"]: x for x in course["fields"]}
    rows = [["Lernfeld", "Art", "Fachprüfung", "Feldstufe", "Lektion oder Dialog", "Französisch",
             "Deutsch oder Auftrag", "Beispiel 1 oder Antwort", "Deutsch 1 oder Rückmeldung",
             "Beispiel 2 oder Reaktion", "Deutsch 2", "Weitere Antworten", "Optionen",
             "Wortart oder Kompetenz", "Formen oder Regel", "Kennung"]]

    for topic in read("fr-a1/index-v1.json"):
        field = fields.get(topic["id"])
        plan = field["path"] if field else {}
        title = field["title"] if field else topic["title"]
        code = field["id"] if field else topic["id"]
        level = "A1." + str(plan["band"]) if field else "Zusatz"

        def add(kind, label, fr, de, first="", translation="", second="", other="",
                alternatives="", choices="", skill="", rule=""):
            rows.append([title, kind, "offen", level, label, fr, de, first, translation, second,
                         other, alternatives, choices, skill, rule, code])

        data = read("fr-a1/" + topic["id"][3:] + "-v1.json")
        for item in data:
            w = item["entry"]
            a, b = item["examples"]
            band = item["band"]
            step = f"{band} · " + (plan["steps"][band-1] if plan else topic["title"])
            variants = [*w.get("synonyms", [])]
            for group in w.get("sentenceAlternatives", []):
                variants.extend(group)
            add("Wortschatz", step, w["term"], w["german"], a["target"], a["source"],
                b["target"], b["source"], join(variants), skill=item["part"], rule=w.get("forms", ""))
        add("Kurztext", topic["title"], topic["passage"], topic["question"], topic["answer"],
            choices=join(topic["choices"]), rule=topic["rule"])
        add("Freie Antwort", topic["title"], "", topic["prompt"], topic["answers"][0],
            alternatives=join(topic["answers"][1:]), choices=join(topic["distractors"]))
        if not field:
            continue
        for question in field["tasks"] + [field["assessment"]]:
            add("Prüfungsfrage" if question is field["assessment"] else "Einführung",
                question["kind"], question.get("context", ""), question["prompt"], question["key"],
                question.get("reason", join(question.get("criteria", []))),
                choices=join(question.get("choices", [])), skill=question["skill"], rule=field["rule"])
        practice = field["practice"]
        for de, fr in practice["pairs"]:
            add("Trainer", field["chapter"], fr, de, practice["target"].replace("{w}", fr),
                practice["de"].replace("{w}", de))
        for name in plan["scenes"]:
            scene = scenes[name]
            for i, turn in enumerate(scene["steps"], 1):
                for example, reaction, translation, intent in turn["replies"]:
                    add("Dialog", f"{scene['title']} · {i}", turn["prompt"], turn["translation"],
                        example, turn["goal"], reaction, translation,
                        join(supplement["phrases"][intent]), skill=intent)

    assert all(len(row) == len(rows[0]) for row in rows)
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="") as stream:
        csv.writer(stream, delimiter="\t", lineterminator="\n").writerows(rows)
    print(path, len(rows)-1, Counter(row[1] for row in rows[1:]))


if __name__ == "__main__":
    export(Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "dist/French-Review.tsv")

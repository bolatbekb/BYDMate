#!/usr/bin/env python3
"""Checks the scenario library (scenarios/) before a pull request is merged.

Errors fail the check; warnings are for the reviewer (safety, personal data). What BYDMate knows (trigger and action
kinds, car parameters, car commands) is read from the app's own Kotlin sources, so the lint never drifts from the app.
Kept up to date: the unit test ScenarioLintScriptTest runs this script in every full test run, so a change in the
app that breaks the lint (a renamed set, a new index field) fails the build until the lint is fixed too.

    tools/scenario-lint.py [--base <git ref>] [--markdown <file>]

--base: the target branch; a scenario whose file changed must raise its "version" in index.json.
--markdown: also write the report as Markdown (posted on the pull request by CI).
"""
import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LIB = ROOT / "scenarios"
SRC = ROOT / "app/src/main/kotlin"
LANGS = ["ru", "en", "zh", "pt", "pl", "be", "es"]
ID = re.compile(r"^[a-z0-9][a-z0-9-]{0,63}$")
FILE = re.compile(r"^[a-z0-9-]+/[a-z0-9-]+\.json$")
NEEDS = re.compile(r"^(Я\.Музыка Car|StreamTube) \d+(\.\d+)*$")
VERSION = re.compile(r"^\d+(\.\d+)*$")
# Fields of an index entry the app reads (fork/library/ScenarioLibrary.kt); a new one is added here and there together.
ITEM_KEYS = {"id", "file", "version", "title", "description", "min_app", "vehicle", "needs", "author", "builtin"}

# Car commands that move something people can be caught in, or open the car: the reviewer looks twice.
RISKY = {
    "车窗全开": "все окна открываются", "前排车窗全开": "передние окна открываются", "后排车窗全开": "задние окна открываются",
    "主驾打开100": "окно водителя открывается", "副驾打开100": "окно пассажира открывается",
    "后左打开100": "заднее левое окно открывается", "后右打开100": "заднее правое окно открывается",
    "车门解锁": "двери отпираются", "开后备箱": "багажник открывается", "前备箱打开": "передний багажник открывается",
    "天窗打开100": "люк открывается", "天窗打开50": "люк открывается",
}
PERSONAL = [
    (re.compile(r"\b[0-9A-Fa-f]{2}(:[0-9A-Fa-f]{2}){5}\b"), "адрес Bluetooth"),
    (re.compile(r"-?\d{1,3}\.\d{4,},\s*-?\d{1,3}\.\d{4,}"), "координаты"),
    (re.compile(r"\+?\d[\d\s()-]{9,}\d"), "номер телефона"),
    (re.compile(r"\b\d{8,10}:[A-Za-z0-9_-]{30,}\b"), "токен Telegram"),
]


# ---------- what the app knows, read from its sources ----------

class KnownCommands:
    """The car commands BYDMate takes: the literal ones and the families its CommandTranslator parses."""

    def __init__(self, literal, patterns):
        self.literal, self.patterns = literal, patterns

    def __contains__(self, cmd):
        return cmd in self.literal or any(p.match(cmd) for p in self.patterns)


def kotlin_files():
    return list(SRC.rglob("*.kt"))


def string_consts(files):
    """NAME → value for every `const val NAME = "value"` and `val NAME = "value"`; per file for object lookups."""
    flat, per_file = {}, {}
    pat = re.compile(r'\b(?:const\s+)?val\s+([A-Za-z_][A-Za-z0-9_]*)\s*(?::\s*String)?\s*=\s*"([^"]*)"')
    for f in files:
        text = f.read_text(encoding="utf-8")
        found = dict(pat.findall(text))
        per_file[f] = (text, found)
        for k, v in found.items():
            flat.setdefault(k, v)
    return flat, per_file


def resolve(token, flat, per_file):
    token = token.strip()
    if token.startswith('"'):
        return token.strip('"')
    parts = token.split(".")
    name = parts[-1]
    if len(parts) >= 2:
        owner = parts[-2]
        for _, (text, found) in per_file.items():
            if re.search(rf"\b(object|class)\s+{owner}\b", text) and name in found:
                return found[name]
    return flat.get(name)


def set_literal(text, name):
    m = re.search(rf"{name}\s*=\s*setOf\((.*?)\n\s*\)", text, re.S)
    if not m:
        sys.exit(f"scenario-lint: {name} not found in RuleShare.kt — update the lint")
    body = re.sub(r"//[^\n]*", "", m.group(1))
    return [t for t in (x.strip() for x in body.split(",")) if t]


def app_knowledge():
    files = kotlin_files()
    flat, per_file = string_consts(files)
    share = (SRC / "com/bydmate/app/data/automation/RuleShare.kt").read_text(encoding="utf-8")
    triggers = {resolve(t, flat, per_file) for t in set_literal(share, "KNOWN_TRIGGER_KINDS")}
    actions = {resolve(t, flat, per_file) for t in set_literal(share, "KNOWN_ACTION_KINDS")}
    if None in triggers or None in actions:
        sys.exit("scenario-lint: could not resolve a kind constant — update the lint")
    params, commands = set(), set()
    for _, (text, found) in per_file.items():
        params.update(re.findall(r'TriggerParamOption\(\s*"([^"]+)"', text))
        commands.update(re.findall(r'ActionOption\(\s*"([^"]+)"', text))
        if re.search(r"\bconst val PARAM(?:_[A-Z]+)? =", text):
            params.update(v for k, v in found.items() if k.startswith("PARAM"))
    params.add("RangeKm")
    translator = (SRC / "com/bydmate/app/data/vehicle/CommandTranslator.kt").read_text(encoding="utf-8")
    commands.update(re.findall(r'^\s*"([^"]+)"\s+to\s+Resolved\(', translator, re.M))
    # Command families the translator parses (temperature, fan, seat levels, window positions…).
    patterns = [re.compile("^" + r + "$") for r in re.findall(r'Regex\("""(.+?)"""\)', translator)]
    for prefix in re.findall(r'"([^"]+)"\s+to\s+(?:SeatGroup|RearSeat)\.', translator):
        patterns.append(re.compile("^" + re.escape(prefix) + r"\d档$"))
    commands = KnownCommands(commands, patterns)
    version = re.search(r'versionName = "([0-9.]+)"', (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")).group(1)
    return triggers, actions, params, commands, version


# ---------- the checks ----------

class Report:
    def __init__(self):
        self.errors, self.warnings = [], []

    def err(self, where, msg):
        self.errors.append(f"{where}: {msg}")

    def warn(self, where, msg):
        self.warnings.append(f"{where}: {msg}")


def vtuple(v):
    return tuple(int(x) for x in v.split("."))


def texts(rep, where, obj, field):
    t = obj.get(field)
    if not isinstance(t, dict):
        rep.err(where, f"нет «{field}»")
        return
    for lang in LANGS:
        if not str(t.get(lang, "")).strip():
            rep.err(where, f"«{field}» без языка {lang}")


def check_rule(rep, where, data, know):
    triggers, actions, params, commands, _ = know
    if data.get("format") != "bydmate_rule":
        rep.err(where, "format должен быть bydmate_rule")
        return
    if data.get("version") not in (1, 2, 3):
        rep.err(where, "version файла правила — 1, 2 или 3")
    rule = data.get("rule")
    if not isinstance(rule, dict):
        rep.err(where, "нет «rule»")
        return
    if not str(rule.get("name", "")).strip():
        rep.err(where, "пустое имя правила")
    conds = list(rule.get("triggers") or []) + list(rule.get("constraints") or [])
    acts = list(rule.get("actions") or [])
    if not rule.get("triggers"):
        rep.err(where, "нет условий")
    if not acts:
        rep.err(where, "нет действий")
    for i, t in enumerate(conds, 1):
        kind = t.get("kind", "param")
        if kind not in triggers:
            rep.err(where, f"условие {i}: вид «{kind}» BYDMate не знает")
        if kind == "param" and t.get("param") not in params:
            rep.err(where, f"условие {i}: параметр «{t.get('param')}» BYDMate не знает")
        if kind in ("place_enter", "place_exit") and not str(t.get("placeName", "")).strip():
            rep.err(where, f"условие {i}: у места нет названия (placeName)")
        if t.get("placeId") is not None:
            rep.err(where, f"условие {i}: placeId — номер места на чужой машине, уберите")
    for i, a in enumerate(acts, 1):
        kind = a.get("kind", "param")
        if kind not in actions:
            rep.err(where, f"действие {i}: вид «{kind}» BYDMate не знает")
        if kind == "param":
            cmd = a.get("command", "")
            if cmd not in commands:
                rep.err(where, f"действие {i}: команда «{cmd}» BYDMate не знает")
            if cmd in RISKY:
                rep.warn(where, f"действие {i}: {RISKY[cmd]} — проверьте, что это безопасно в этом сценарии")
        payload = a.get("payload")
        if payload is not None:
            try:
                json.loads(payload) if str(payload).lstrip().startswith("{") else None
            except ValueError:
                rep.err(where, f"действие {i}: payload — не JSON")
    blob = json.dumps(data, ensure_ascii=False)
    for pat, what in PERSONAL:
        if pat.search(blob):
            rep.err(where, f"похоже на личные данные: {what}")


def changed_files(base):
    out = subprocess.run(["git", "-C", str(ROOT), "diff", "--name-only", f"{base}...HEAD", "--", "scenarios"],
                         capture_output=True, text=True, check=True).stdout
    return {Path(p).relative_to("scenarios").as_posix() for p in out.split() if p.endswith(".json")}


def base_versions(base):
    r = subprocess.run(["git", "-C", str(ROOT), "show", f"{base}:scenarios/index.json"], capture_output=True, text=True)
    if r.returncode != 0:
        return {}
    idx = json.loads(r.stdout)
    return {i["id"]: (i.get("version", 1), i.get("file")) for g in idx.get("groups", []) for i in g.get("items", [])}


def lint(base=None):
    rep = Report()
    know = app_knowledge()
    app_version = know[4]
    try:
        index = json.loads((LIB / "index.json").read_text(encoding="utf-8"))
    except (OSError, ValueError) as e:
        rep.err("index.json", f"не читается: {e}")
        return rep
    if index.get("format") != "bydmate_library" or index.get("version") != 1:
        rep.err("index.json", "format bydmate_library, version 1")
    ids, files = set(), set()
    old = base_versions(base) if base else {}
    changed = changed_files(base) if base else set()
    for g in index.get("groups", []):
        gw = f"группа {g.get('id')}"
        if not ID.match(str(g.get("id", ""))):
            rep.err(gw, "id: латиница, цифры, дефис")
        texts(rep, gw, g, "title")
        if not g.get("items"):
            rep.warn(gw, "пустая группа")
        for it in g.get("items", []):
            iid = str(it.get("id", ""))
            w = f"{iid or '?'}"
            if not ID.match(iid):
                rep.err(w, "id: латиница, цифры, дефис")
            if iid in ids:
                rep.err(w, "id повторяется")
            ids.add(iid)
            f = str(it.get("file", ""))
            if not FILE.match(f) or not f.startswith(f"{g.get('id')}/"):
                rep.err(w, f"file «{f}» должен быть «{g.get('id')}/<id>.json»")
            files.add(f)
            v = it.get("version")
            if not isinstance(v, int) or v < 1:
                rep.err(w, "version — целое ≥ 1")
            texts(rep, w, it, "title")
            texts(rep, w, it, "description")
            m = str(it.get("min_app", ""))
            if not VERSION.match(m):
                rep.err(w, "min_app — версия BYDMate, например 5.2.1.2")
            elif vtuple(m) > vtuple(app_version):
                rep.err(w, f"min_app {m} выше текущей версии {app_version}")
            if it.get("vehicle", "any") not in ("any", "ev", "phev"):
                rep.err(w, "vehicle: any, ev или phev")
            for n in it.get("needs", []) or []:
                if not NEEDS.match(str(n)):
                    rep.err(w, f"needs «{n}»: «Я.Музыка Car 1.1.50» или «StreamTube 0.3.8»")
            if "builtin" in it:
                texts(rep, w, it, "builtin")
            for key in it:
                if key not in ITEM_KEYS:
                    rep.err(w, f"поле «{key}» приложение не знает (опечатка?)")
            if not str(it.get("author", "")).strip():
                rep.err(w, "нет author (логин на GitHub)")
            path = LIB / f
            if not path.is_file():
                rep.err(w, f"файла {f} нет")
                continue
            try:
                check_rule(rep, f, json.loads(path.read_text(encoding="utf-8")), know)
            except ValueError as e:
                rep.err(f, f"не JSON: {e}")
            if iid in old and f in changed and isinstance(v, int) and v <= old[iid][0]:
                rep.err(w, f"файл изменился — поднимите version (было {old[iid][0]})")
    on_disk = {p.relative_to(LIB).as_posix() for p in LIB.rglob("*.json") if p.name != "index.json"}
    for extra in sorted(on_disk - files):
        rep.err(extra, "файла нет в index.json")
    return rep


def markdown(rep):
    lines = ["### Проверка библиотеки сценариев", ""]
    if not rep.errors and not rep.warnings:
        return "\n".join(lines + ["✅ Ошибок нет."])
    if rep.errors:
        lines += [f"❌ Ошибок: {len(rep.errors)} — исправьте до слияния", ""] + [f"- {e}" for e in rep.errors] + [""]
    if rep.warnings:
        lines += [f"⚠️ На заметку проверяющему: {len(rep.warnings)}", ""] + [f"- {w}" for w in rep.warnings]
    return "\n".join(lines)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base")
    ap.add_argument("--markdown")
    args = ap.parse_args()
    rep = lint(args.base)
    for e in rep.errors:
        print(f"ERROR {e}")
    for w in rep.warnings:
        print(f"WARN  {w}")
    print(f"scenario-lint: {len(rep.errors)} error(s), {len(rep.warnings)} warning(s)")
    if args.markdown:
        Path(args.markdown).write_text(markdown(rep) + "\n", encoding="utf-8")
    sys.exit(1 if rep.errors else 0)


if __name__ == "__main__":
    main()

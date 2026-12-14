#!/usr/bin/env python3
"""
Translation workbooks for MamaSignal.

  python3 tools/translations.py export OUT_DIR
      Makes one Excel workbook per language (Luganda, Runyankole, Acholi, Kiswahili) for native speakers to fill in.
      Existing translations are filled in already, so a workbook can be sent again to finish or review.

  python3 tools/translations.py import FILLED.xlsx [FILLED2.xlsx ...]
      Copies the translations from returned workbooks into app/src/main/assets/translations.csv (what is read aloud
      to mothers) and ui_translations.csv (the health worker's screens). Lines whose {0} {1} placeholders do not match
      the English are skipped and listed, so the app never shows a broken sentence.

Needs openpyxl:  pip3 install openpyxl
"""
import csv, io, math, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app/src/main/assets"
PHRASES_CSV = ASSETS / "translations.csv"
UI_CSV = ASSETS / "ui_translations.csv"
UI_KT = ROOT / "core/src/main/kotlin/org/mamasignal/core/UiText.kt"
LANGS = {"lg": "Luganda", "nyn": "Runyankole", "ach": "Acholi", "sw": "Kiswahili"}
PLACEHOLDER = re.compile(r"\{\d\}")

PHRASE_USE = {
    "Q_": "Question asked to the mother during a check-up (read aloud)",
    "RESULT_GREEN": "Told to the mother when her check is good (read aloud)",
    "RESULT_YELLOW": "Told to the mother when her check needs attention (read aloud)",
    "RESULT_RED": "Told to the mother when she must go to the health centre today (read aloud)",
    "PREVENTION_REFERRAL": "Told to a high-risk mother at registration (read aloud)",
    "POSTPARTUM_REMINDER": "Told to the mother after birth (read aloud)",
    "DANGER_SIGNS_ADVICE": "Advice given to every mother (read aloud)",
}


# ---------- reading and writing the app's CSV files ----------

def read_csv(path):
    rows = list(csv.reader(io.StringIO(path.read_text(encoding="utf-8"))))
    return rows[0], rows[1:]


def write_csv(path, header, rows):
    def cell(v, quote):
        if v == "":
            return ""
        return '"' + v.replace('"', '""') + '"' if quote else v
    lines = [",".join(header)]
    for r in rows:
        r = r + [""] * (len(header) - len(r))
        lines.append(",".join([r[0]] + [cell(v, True) for v in r[1:]]))
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def ui_sections():
    """Key -> section name, from the // comments in UiText.kt."""
    text = UI_KT.read_text(encoding="utf-8")
    body = text[text.index("enum class Ui"):text.index("class UiBook")]
    section, out = "General", {}
    for line in body.splitlines():
        m = re.match(r"\s*//\s*(.+)", line)
        if m:
            section = re.sub(r"^Build 0\.\d+:\s*", "", m.group(1)).strip()
            section = section[0].upper() + section[1:]
            continue
        for key in re.findall(r"\b([A-Z][A-Z0-9_]+)\(\"", line):
            out[key] = section
    return out


# ---------- export ----------

def export(out_dir):
    from openpyxl import Workbook
    from openpyxl.formatting.rule import FormulaRule
    from openpyxl.styles import Alignment, Font, PatternFill, Protection, Border, Side
    from openpyxl.worksheet.datavalidation import DataValidation

    out_dir = Path(out_dir); out_dir.mkdir(parents=True, exist_ok=True)
    p_head, p_rows = read_csv(PHRASES_CSV)
    u_head, u_rows = read_csv(UI_CSV)
    sections = ui_sections()

    BERRY, BLUSH, INK = "8A1C4A", "FBE7EF", "2A0E1C"
    fill_head = PatternFill("solid", fgColor=BERRY)
    fill_todo = PatternFill("solid", fgColor="FFF7D6")
    fill_key = PatternFill("solid", fgColor="F3EEF0")
    thin = Side(style="thin", color="E3D3DA")
    border = Border(left=thin, right=thin, top=thin, bottom=thin)
    wrap = Alignment(wrap_text=True, vertical="top")
    written = []

    for code, lang in LANGS.items():
        wb = Workbook()
        start = wb.active; start.title = "Start here"
        start.sheet_view.showGridLines = False
        start.column_dimensions["A"].width = 3
        start.column_dimensions["B"].width = 110
        lines = [
            (f"MamaSignal: {lang} translation", Font(name="Arial", size=20, bold=True, color=BERRY)),
            ("Thank you for helping. MamaSignal is a phone app that helps village health workers in Uganda find pre-eclampsia "
             "(dangerous high blood pressure in pregnancy) early and get women to treatment in time.", Font(name="Arial", size=12)),
            ("", None),
            ("What to do", Font(name="Arial", size=14, bold=True, color=INK)),
            ("1. Open the sheet \"Mother phrases\" first. These are read aloud to pregnant women, so they matter most.", None),
            (f"2. Then open \"Screen text\": the words on the health worker's screens.", None),
            (f"3. Type your {lang} in the yellow column only. Leave a line empty if you are not sure, and say why in the Notes column.", None),
            ("4. Save the file and send it back. Please do not change the order of lines, the grey Key column, or the sheet names.", None),
            ("", None),
            ("Rules that keep the app working", Font(name="Arial", size=14, bold=True, color=INK)),
            ("• Keep {0}, {1} and {2} exactly as they are. The app puts a number, name or date there. "
             "You may move them within the sentence. The Check column turns red if one is missing.", None),
            ("• Do not translate: MamaSignal, eCHIS, NIN, SMS, PIN, mmHg, Bluetooth. Keep numbers like 140/90 as they are.", None),
            ("• Use the plain words a village health worker and a mother would use, not textbook words. Short is better: "
             "buttons are small. The Check column says \"Long\" if a line may not fit.", None),
            ("• Be respectful and calm in the mother phrases. They must be clear without frightening her.", None),
            ("• Medical words such as pre-eclampsia, aspirin and magnesium sulfate can stay in English if there is no common word.", None),
            ("", None),
            ("Progress", Font(name="Arial", size=14, bold=True, color=INK)),
        ]
        for i, (text, font) in enumerate(lines, start=2):
            c = start.cell(row=i, column=2, value=text)
            c.font = font or Font(name="Arial", size=12)
            c.alignment = Alignment(wrap_text=True, vertical="top")
        r0 = len(lines) + 2

        def sheet(title, rows, use_of, english_col):
            ws = wb.create_sheet(title)
            heads = ["#", "Key (do not change)", "Where it is used", "English", f"{lang} ({code})", "Check", "Notes for us (optional)"]
            widths = [5, 30, 30, 48, 48, 22, 30]
            for j, (h, w) in enumerate(zip(heads, widths), start=1):
                c = ws.cell(row=1, column=j, value=h)
                c.font = Font(name="Arial", bold=True, color="FFFFFF"); c.fill = fill_head; c.alignment = wrap; c.border = border
                ws.column_dimensions[c.column_letter].width = w
            ci = english_col
            lang_i = p_head.index(code) if title == "Mother phrases" else u_head.index(code)
            for i, r in enumerate(rows, start=2):
                key, en = r[0], r[ci]
                existing = r[lang_i] if lang_i < len(r) else ""
                vals = [i - 1, key, use_of(key), en, existing, None, None]
                for j, v in enumerate(vals, start=1):
                    c = ws.cell(row=i, column=j, value=v)
                    c.font = Font(name="Arial", size=11, color="85707A" if j in (1, 2) else INK, bold=(j == 4))
                    c.alignment = wrap; c.border = border
                    if j == 2: c.fill = fill_key
                    if j in (5, 7):
                        c.protection = Protection(locked=False)
                    if j == 5: c.fill = fill_todo
                ph = [p for p in ("{0}", "{1}", "{2}")]
                same = ",".join(f'ISNUMBER(SEARCH("{p}",D{i}))=ISNUMBER(SEARCH("{p}",E{i}))' for p in ph)
                ws.cell(row=i, column=6, value=(
                    f'=IF(E{i}="","To do",IF(AND({same}),IF(LEN(E{i})>LEN(D{i})*1.8+12,"Long: check it fits","OK"),"Keep {{0}} {{1}} as in English"))'
                )).font = Font(name="Arial", size=11, bold=True)
                ws.cell(row=i, column=6).alignment = wrap; ws.cell(row=i, column=6).border = border
                ws.row_dimensions[i].height = 15 * max(1, math.ceil(max(len(en), len(existing)) / 42), math.ceil(len(use_of(key)) / 28))
            last = len(rows) + 1
            rng = f"F2:F{last}"
            ws.conditional_formatting.add(rng, FormulaRule(formula=['F2="OK"'], font=Font(color="1F7F47", bold=True)))
            ws.conditional_formatting.add(rng, FormulaRule(formula=['LEFT(F2,4)="Long"'], font=Font(color="9A6410", bold=True)))
            ws.conditional_formatting.add(rng, FormulaRule(formula=['LEFT(F2,4)="Keep"'], font=Font(color="FFFFFF", bold=True),
                                                           fill=PatternFill("solid", fgColor="C81E2A")))
            ws.conditional_formatting.add(rng, FormulaRule(formula=['F2="To do"'], font=Font(color="85707A")))
            ws.freeze_panes = "E2"
            ws.auto_filter.ref = f"A1:G{last}"
            ws.protection.sheet = True
            ws.protection.formatColumns = False
            ws.protection.formatRows = False
            ws.protection.autoFilter = False
            ws.protection.sort = True
            return ws, last

        _, p_last = sheet("Mother phrases", p_rows,
                          lambda k: next((v for p, v in PHRASE_USE.items() if k.startswith(p)), "Read aloud to the mother"), 1)

        def ui_use(k):
            if k.startswith("RF_"): return "Risk factor name (ticked at registration)"
            if k.startswith("OUT_"): return "How the pregnancy ended (recorded after birth)"
            return "Health worker screen: " + sections.get(k, "General")
        _, u_last = sheet("Screen text", u_rows, ui_use, 1)

        prog = [
            (f"Mother phrases translated", f"=COUNTIF('Mother phrases'!E2:E{p_last},\"?*\")&\" of {p_last - 1}\""),
            (f"Screen text translated", f"=COUNTIF('Screen text'!E2:E{u_last},\"?*\")&\" of {u_last - 1}\""),
            (f"Lines that need fixing ({{0}} missing)", f"=COUNTIF('Mother phrases'!F2:F{p_last},\"Keep*\")+COUNTIF('Screen text'!F2:F{u_last},\"Keep*\")"),
        ]
        for i, (label, f) in enumerate(prog):
            start.cell(row=r0 + i, column=2, value=label).font = Font(name="Arial", size=12)
            c = start.cell(row=r0 + i, column=3, value=f); c.font = Font(name="Arial", size=12, bold=True, color=BERRY); c.alignment = Alignment(horizontal="left")
        start.column_dimensions["C"].width = 18
        start.cell(row=r0 + 4, column=2, value="Prepared by Utatu Opus (U) Ltd: Stephanie Nanjuki and Eugene Kiyengo Wasswa.").font = Font(name="Arial", size=11, italic=True, color="85707A")
        wb.active = 0
        path = out_dir / f"MamaSignal-translation-{lang}.xlsx"
        wb.save(path)
        written.append(path)
    return written


# ---------- import ----------

def import_files(files):
    from openpyxl import load_workbook
    p_head, p_rows = read_csv(PHRASES_CSV)
    u_head, u_rows = read_csv(UI_CSV)
    report = []
    for f in files:
        wb = load_workbook(f, data_only=False)
        for title, head, rows in (("Mother phrases", p_head, p_rows), ("Screen text", u_head, u_rows)):
            if title not in wb.sheetnames:
                report.append(f"{f}: no sheet '{title}'"); continue
            ws = wb[title]
            m = re.search(r"\((\w+)\)\s*$", str(ws.cell(row=1, column=5).value or ""))
            if not m or m.group(1) not in head:
                report.append(f"{f} / {title}: cannot tell the language from the header"); continue
            code = m.group(1); col = head.index(code)
            by_key = {r[0]: r for r in rows}
            n = 0
            for row in ws.iter_rows(min_row=2, values_only=True):
                key, en, tr = row[1], row[3], row[4]
                if not key or key not in by_key or tr is None or str(tr).strip() == "":
                    continue
                tr = " ".join(str(tr).split())
                target = by_key[key]
                if set(PLACEHOLDER.findall(target[1])) != set(PLACEHOLDER.findall(tr)):
                    report.append(f"skipped {LANGS[code]} {key}: placeholders differ from the English")
                    continue
                while len(target) <= col: target.append("")
                target[col] = tr; n += 1
            report.append(f"{f} / {title}: {n} {LANGS[code]} lines copied")
    write_csv(PHRASES_CSV, p_head, p_rows)
    write_csv(UI_CSV, u_head, u_rows)
    return report


if __name__ == "__main__":
    if len(sys.argv) >= 3 and sys.argv[1] == "export":
        for p in export(sys.argv[2]): print("wrote", p)
    elif len(sys.argv) >= 3 and sys.argv[1] == "import":
        for line in import_files(sys.argv[2:]): print(line)
    else:
        print(__doc__)

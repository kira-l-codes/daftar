"""Writes docs/vectors.json. Independent of both clients: plain Python, brute force.
Run: python3 docs/gen_vectors.py   (the output is committed; both test suites read it)"""
import json, random, re

CARRY = "رصيد مُغلق"

def fmt(minor, cur):
    if cur == "usd":
        whole, cents = divmod(minor, 100)
        s = f"{whole:,}"
        return s if cents == 0 else f"{s}.{cents:02d}"
    return f"{minor:,}"

def parse(text, cur):
    t = text
    for i, ch in enumerate("٠١٢٣٤٥٦٧٨٩"):
        t = t.replace(ch, str(i))
    for i, ch in enumerate("۰۱۲۳۴۵۶۷۸۹"):
        t = t.replace(ch, str(i))
    t = t.replace("،", ",").replace("٬", ",").replace("٫", ".")
    t = t.replace(" ", "").replace("\u00a0", "").replace(",", "")
    if cur == "usd":
        m = re.fullmatch(r"(\d+)(?:\.(\d{1,2}))?", t)
        if not m:
            return None
        whole = int(m.group(1))
        cents = int((m.group(2) or "0").ljust(2, "0"))
        minor = whole * 100 + cents
        if whole > 999_999_999_999:
            return None
    else:
        if not re.fullmatch(r"\d+", t):
            return None
        minor = int(t)
        if minor > 999_999_999_999:
            return None
    return minor if minor > 0 else None

def bal(entries, pid, cur):
    return sum(e["s"] * e["a"] for e in entries if e["p"] == pid and e["c"] == cur)

def totals(entries, cur):
    pids = {e["p"] for e in entries}
    owed = owe = 0
    for p in pids:
        b = bal(entries, p, cur)
        if b > 0: owed += b
        if b < 0: owe += -b
    return {"owed": owed, "owe": owe, "net": owed - owe}

def plain(e):
    return fmt(e["a"], e["c"]).replace(",", "")

def order(people, entries, q, cur, sort):
    q = q.strip().lower()
    out = []
    for p in people:
        mine = [e for e in entries if e["p"] == p["id"]]
        if q:
            ok = q in p["name"].lower() or any(
                q in e["n"].lower() or q in e["d"] or q.replace(",", "") in plain(e) for e in mine)
            if not ok:
                continue
        if cur != "all" and not any(e["c"] == cur for e in mine):
            continue
        out.append(p)
    def usd(p): return abs(bal(entries, p["id"], "usd"))
    def lbp(p): return abs(bal(entries, p["id"], "lbp"))
    def last(p):
        ds = [e["d"] for e in entries if e["p"] == p["id"] and (cur == "all" or e["c"] == cur)]
        return max(ds) if ds else ""
    if sort == "name":
        out.sort(key=lambda p: (p["name"].lower(), p["id"]))
    elif sort == "balance":
        if cur == "all":
            out.sort(key=lambda p: (-usd(p), -lbp(p), p["name"].lower(), p["id"]))
        else:
            f = usd if cur == "usd" else lbp
            out.sort(key=lambda p: (-f(p), p["name"].lower(), p["id"]))
    else:
        out.sort(key=lambda p: (0 if last(p) else 1, "".join(chr(0x10FFFF - ord(c)) for c in last(p)), p["name"].lower(), p["id"]))
    return [p["id"] for p in out]

def close(entries, pid, cur, date, new_id):
    b = bal(entries, pid, cur)
    rest = [e for e in entries if not (e["p"] == pid and e["c"] == cur)]
    if b != 0:
        rest.append({"id": new_id, "p": pid, "c": cur, "a": abs(b), "s": 1 if b > 0 else -1, "d": date, "n": CARRY})
    return rest


def money(minor, cur):
    return ("$" + fmt(minor, cur)) if cur == "usd" else (fmt(minor, cur) + " ل.ل")

def statement_rows(entries, pid, cur):
    mine = sorted((e for e in entries if e["p"] == pid and e["c"] == cur), key=lambda e: (e["d"], e["id"]))
    rows, run = [], 0
    for e in mine:
        run += e["s"] * e["a"]
        rows.append({"d": e["d"], "n": e["n"], "a": e["a"], "s": e["s"], "run": run, "due": e.get("due", ""), "dueTm": e.get("dueTm", "")})
    return rows

def reminder(person, entries):
    lines = []
    for cur in ("usd", "lbp"):
        b = bal(entries, person["id"], cur)
        if b > 0: lines.append("لي عندك: " + money(b, cur))
        elif b < 0: lines.append("لك عندي: " + money(-b, cur))
    body = "\n".join(lines) if lines else "الحساب بيننا مسدّد بالكامل."
    return "مرحباً " + person["name"] + "،\nتذكير ودّي بالحساب بيننا:\n" + body + "\nشكراً لك."

def recent(people, entries, limit):
    def last(p):
        ds = [e["d"] for e in entries if e["p"] == p["id"]]
        return max(ds) if ds else ""
    lst = [p for p in people if any(e["p"] == p["id"] for e in entries)]
    lst.sort(key=lambda p: ("".join(chr(0x10FFFF - ord(c)) for c in last(p)), p["name"].lower(), p["id"]))
    return [p["id"] for p in lst[:limit]]

def age_text(days):
    if days <= 0: return "اليوم"
    if days == 1: return "أمس"
    if days == 2: return "منذ يومين"
    if days <= 10: return "منذ " + str(days) + " أيام"
    return "منذ " + str(days) + " يوم"

NAMES = ["أحمد", "خالد", "سارة", "محمد علي", "Layla", "مكتبة الفلاح", "طارق", "نور", "Omar", "ريم", "Ziad"]
NOTES = ["", "قرض", "دفعة", "فاتورة", "Loan", "سلفة شهر ٣", "2024-05"]

def scenario(rng, n_people, n_entries):
    people = [{"id": f"p{i}", "name": rng.choice(NAMES) + ("" if i < len(NAMES) else str(i))} for i in range(n_people)]
    entries = []
    for i in range(n_entries if people else 0):
        c = rng.choice(["usd", "lbp"])
        a = rng.choice([5, 150, 2500, 99999, 12345]) if c == "usd" else rng.choice([50000, 1500000, 250000, 7, 89500000])
        e = {"id": f"e{i}", "p": rng.choice(people)["id"], "c": c, "a": a, "s": rng.choice([1, -1]),
             "d": f"2026-{rng.randint(1, 12):02d}-{rng.randint(1, 28):02d}", "n": rng.choice(NOTES)}
        # 1.20: some rows carry a due date, and half of those a due time, so both clients are checked on the new field.
        if rng.random() < 0.4:
            e["due"] = f"2026-{rng.randint(1, 12):02d}-{rng.randint(1, 28):02d}"
            if rng.random() < 0.5:
                e["dueTm"] = f"{rng.randint(0, 23):02d}:{rng.randint(0, 59):02d}"
        entries.append(e)
    return people, entries

def build():
    rng = random.Random(20261201)
    fmt_cases = [{"minor": m, "cur": c, "out": fmt(m, c)} for c, ms in (
        ("usd", [1, 5, 50, 100, 101, 12345, 123450, 100000000, 99999999999]),
        ("lbp", [1, 999, 1000, 1500000, 89500000, 123456789012])) for m in ms]
    parse_texts = ["120", "120.5", "120.50", "120.555", "1,500,000", "1 500 000", "١٢٠", "١٬٥٠٠٬٠٠٠", "١٢٫٥", "۱۲۳", "0", "0.00", "", "abc", "12a", "-5", ".5", "5.", "1.2.3", "1500000.5",
                   "999999999999", "1000000000000", "12،5", "٣٫٥٠"]
    parse_cases = [{"text": t, "cur": c, "out": parse(t, c)} for t in parse_texts for c in ("usd", "lbp")]
    scenarios = []
    for k in range(40):
        people, entries = scenario(rng, rng.randint(0, 7), rng.randint(0, 22))
        balances = {p["id"]: {c: bal(entries, p["id"], c) for c in ("usd", "lbp")} for p in people}
        queries = ["", "قرض", "loan", "2026-05", "1500000", "25", "أحمد", "zzz", "  Layla "]
        orders = {}
        for q in rng.sample(queries, 4):
            for cur in ("all", "usd", "lbp"):
                for srt in ("name", "balance", "date"):
                    orders[f"{q}|{cur}|{srt}"] = order(people, entries, q, cur, srt)
        closes = []
        for p in people[:3]:
            for cur in ("usd", "lbp"):
                closes.append({"pid": p["id"], "cur": cur, "date": "2026-12-01", "newId": "ec", "result": close(entries, p["id"], cur, "2026-12-01", "ec")})
        extra = {}
        if people:
            first = people[0]
            extra = {"statement": {c: statement_rows(entries, first["id"], c) for c in ("usd", "lbp")},
                     "reminder": reminder(first, entries), "recent": recent(people, entries, 4)}
        else:
            extra = {"statement": {"usd": [], "lbp": []}, "reminder": reminder({"id": "zz", "name": "فاضي"}, entries), "recent": []}
        scenarios.append({"people": people, "entries": entries, "balances": balances,
                          "totals": {c: totals(entries, c) for c in ("usd", "lbp")}, "orders": orders, "closes": closes, **extra})
    return {"carry": CARRY, "format": fmt_cases, "parse": parse_cases, "scenarios": scenarios,
            "age": [{"days": d, "out": age_text(d)} for d in (0, 1, 2, 3, 7, 10, 11, 40)]}

if __name__ == "__main__":
    with open("docs/vectors.json", "w", encoding="utf-8") as f:
        json.dump(build(), f, ensure_ascii=False, separators=(",", ":"))
    print("ok")

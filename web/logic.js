/* Ledger rules shared with the Android app (docs/CONTRACT.md). Pure functions, no DOM. */
(function (root) {
  "use strict";
  const CARRY = "رصيد مُغلق";
  const MAX_UNITS = 999999999999;
  const CURRENCIES = ["usd", "lbp"];
  const SYMBOL = { usd: "$", lbp: "ل.ل" };

  function group(n) {
    return String(n).replace(/\B(?=(\d{3})+(?!\d))/g, ",");
  }

  function formatAmount(minor, cur) {
    if (cur === "usd") {
      const whole = Math.floor(minor / 100), cents = minor % 100;
      return cents === 0 ? group(whole) : group(whole) + "." + String(cents).padStart(2, "0");
    }
    return group(minor);
  }

  function parseAmount(text, cur) {
    let t = String(text);
    "٠١٢٣٤٥٦٧٨٩".split("").forEach((ch, i) => { t = t.split(ch).join(String(i)); });
    "۰۱۲۳۴۵۶۷۸۹".split("").forEach((ch, i) => { t = t.split(ch).join(String(i)); });
    t = t.replace(/،/g, ",").replace(/٬/g, ",").replace(/٫/g, ".");
    t = t.replace(/[ \u00a0,]/g, "");
    let minor;
    if (cur === "usd") {
      const m = /^(\d+)(?:\.(\d{1,2}))?$/.exec(t);
      if (!m) return null;
      const whole = Number(m[1]);
      if (whole > MAX_UNITS) return null;
      minor = whole * 100 + Number((m[2] || "0").padEnd(2, "0"));
    } else {
      if (!/^\d+$/.test(t)) return null;
      minor = Number(t);
      if (minor > MAX_UNITS) return null;
    }
    return minor > 0 ? minor : null;
  }

  /** What stays of text typed into the amount box (same rules as the Android app). */
  function cleanTyping(text, cur) {
    let out = "", dot = false, dec = 0, ints = 0;
    for (const ch of String(text)) {
      let d = null;
      if (ch >= "0" && ch <= "9") d = ch;
      else if (ch >= "\u0660" && ch <= "\u0669") d = String(ch.charCodeAt(0) - 0x660);
      else if (ch >= "\u06F0" && ch <= "\u06F9") d = String(ch.charCodeAt(0) - 0x6F0);
      if (d !== null) {
        if (dot) { if (dec < 2) { out += d; dec++; } }
        else if (ints < 12) { if (out === "0") out = ""; out += d; ints++; }
      } else if ((ch === "." || ch === "\u066B") && cur === "usd" && !dot) {
        if (out === "") out = "0";
        out += "."; dot = true;
      }
    }
    return out;
  }

  function groupTyping(clean) {
    const i = clean.indexOf(".");
    const whole = i < 0 ? clean : clean.slice(0, i), rest = i < 0 ? "" : clean.slice(i);
    return group(whole) + rest;
  }

  function balance(entries, pid, cur) {
    let sum = 0;
    for (const e of entries) if (e.p === pid && e.c === cur) sum += e.s * e.a;
    return sum;
  }

  function totals(entries, cur) {
    const pids = new Set(entries.map(e => e.p));
    let owed = 0, owe = 0;
    for (const p of pids) {
      const b = balance(entries, p, cur);
      if (b > 0) owed += b;
      if (b < 0) owe += -b;
    }
    return { owed, owe, net: owed - owe };
  }

  function plain(e) { return formatAmount(e.a, e.c).replace(/,/g, ""); }
  function cmp(a, b) { return a < b ? -1 : a > b ? 1 : 0; }

  function order(people, entries, query, cur, sort) {
    const q = String(query || "").trim().toLowerCase();
    let list = people.filter(p => {
      const mine = entries.filter(e => e.p === p.id);
      if (q) {
        const qn = q.replace(/,/g, "");
        const ok = p.name.toLowerCase().includes(q) ||
          mine.some(e => e.n.toLowerCase().includes(q) || e.d.includes(q) || plain(e).includes(qn));
        if (!ok) return false;
      }
      if (cur !== "all" && !mine.some(e => e.c === cur)) return false;
      return true;
    });
    const abs = (p, c) => Math.abs(balance(entries, p.id, c));
    const last = p => {
      let best = "";
      for (const e of entries) if (e.p === p.id && (cur === "all" || e.c === cur) && e.d > best) best = e.d;
      return best;
    };
    const tie = (a, b) => cmp(a.name.toLowerCase(), b.name.toLowerCase()) || cmp(a.id, b.id);
    if (sort === "name") list.sort(tie);
    else if (sort === "balance") {
      if (cur === "all") list.sort((a, b) => (abs(b, "usd") - abs(a, "usd")) || (abs(b, "lbp") - abs(a, "lbp")) || tie(a, b));
      else list.sort((a, b) => (abs(b, cur) - abs(a, cur)) || tie(a, b));
    } else {
      list.sort((a, b) => {
        const la = last(a), lb = last(b);
        if (!la !== !lb) return la ? -1 : 1;
        return cmp(lb, la) || tie(a, b);
      });
    }
    return list.map(p => p.id);
  }

  function closeBalance(entries, pid, cur, date, newId) {
    const b = balance(entries, pid, cur);
    const rest = entries.filter(e => !(e.p === pid && e.c === cur));
    if (b !== 0) rest.push({ id: newId, p: pid, c: cur, a: Math.abs(b), s: b > 0 ? 1 : -1, d: date, n: CARRY });
    return rest;
  }

  function validDate(iso) {
    const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso || "");
    if (!m) return false;
    const y = +m[1], mo = +m[2], d = +m[3];
    if (y < 1990 || y > 2100) return false;
    const dt = new Date(Date.UTC(y, mo - 1, d));
    return dt.getUTCFullYear() === y && dt.getUTCMonth() === mo - 1 && dt.getUTCDate() === d;
  }

  /** 1.20: a due time, "HH:mm" in 24 hours. Anything else is read as no time. */
  function validTime(t) { return typeof t === "string" && /^([01]\d|2[0-3]):[0-5]\d$/.test(t); }

  /** A person's entries in one currency, oldest first, each with the running balance after it. */
  function statementRows(entries, pid, cur) {
    const mine = entries.filter(e => e.p === pid && e.c === cur).sort((a, b) => cmp(a.d, b.d) || cmp(a.id, b.id));
    let run = 0;
    return mine.map(e => { run += e.s * e.a; return { d: e.d, n: e.n, a: e.a, s: e.s, run, due: e.due || "", dueTm: e.dueTm || "" }; });
  }

  /** Amount with its currency mark, the way it reads in messages: "$320" or "1,500,000 ل.ل". */
  function money(minor, cur) { return cur === "usd" ? "$" + formatAmount(minor, cur) : formatAmount(minor, cur) + " ل.ل"; }

  /** The ready WhatsApp reminder text for one person, one line per open currency. */
  function reminderText(person, entries) {
    const lines = [];
    for (const cur of CURRENCIES) {
      const b = balance(entries, person.id, cur);
      if (b > 0) lines.push("لي عندك: " + money(b, cur));
      else if (b < 0) lines.push("لك عندي: " + money(-b, cur));
    }
    const body = lines.length ? lines.join("\n") : "الحساب بيننا مسدّد بالكامل.";
    return "مرحباً " + person.name + "،\nتذكير ودّي بالحساب بيننا:\n" + body + "\nشكراً لك.";
  }

  /** The people with entries, most recent activity first, for the quick-add chips. */
  function recentPeople(people, entries, limit) {
    const last = p => { let best = ""; for (const e of entries) if (e.p === p.id && e.d > best) best = e.d; return best; };
    return people.filter(p => entries.some(e => e.p === p.id))
      .sort((a, b) => {
        const la = last(a), lb = last(b);
        if (!la !== !lb) return la ? -1 : 1;
        return cmp(lb, la) || cmp(a.name.toLowerCase(), b.name.toLowerCase()) || cmp(a.id, b.id);
      })
      .slice(0, limit).map(p => p.id);
  }

  /** "اليوم" / "أمس" / "منذ يومين" / "منذ N أيام" / "منذ N يوم" for the backup indicator. */
  function validPin(pin) { return /^[0-9]{4,8}$/.test(String(pin)); }

  function newSalt() {
    const chars = "abcdefghijklmnopqrstuvwxyz0123456789";
    let s = "";
    for (let i = 0; i < 16; i++) s += chars[Math.floor(Math.random() * chars.length)];
    return s;
  }

  function backupAgeText(days) {
    if (days <= 0) return "اليوم";
    if (days === 1) return "أمس";
    if (days === 2) return "منذ يومين";
    if (days <= 10) return "منذ " + days + " أيام";
    return "منذ " + days + " يوم";
  }

  /** A readable account statement for sharing. */
  function statement(person, entries, now) {
    const lines = ["كشف حساب: " + person.name, now];
    for (const cur of CURRENCIES) {
      const mine = entries.filter(e => e.p === person.id && e.c === cur).sort((a, b) => cmp(a.d, b.d) || cmp(a.id, b.id));
      if (!mine.length) continue;
      lines.push("", cur === "usd" ? "الدولار ($)" : "الليرة اللبنانية (ل.ل)");
      for (const e of mine) {
        lines.push(e.d + "  " + (e.s > 0 ? "+" : "-") + formatAmount(e.a, cur) + (e.n ? "  " + e.n : ""));
      }
      const b = balance(entries, person.id, cur);
      lines.push(b === 0 ? "الرصيد: صفر" : b > 0 ? "الرصيد: لي عنده " + formatAmount(b, cur) + " " + SYMBOL[cur] : "الرصيد: له عندي " + formatAmount(-b, cur) + " " + SYMBOL[cur]);
    }
    return lines.join("\n");
  }

  /** Stored shape: {v:1, people:[{id,name}], entries:[{id,p,c,a,s,d,n}]}. Bad rows are dropped; null if unreadable. */
  function decode(text) {
    if (!text) return { people: [], entries: [] };
    let root;
    try { root = JSON.parse(text); } catch (e) { return null; }
    if (!root || typeof root !== "object") return null;
    const people = [], seen = new Set();
    for (const p of Array.isArray(root.people) ? root.people : []) {
      if (!p || typeof p.id !== "string" || !p.id || typeof p.name !== "string" || seen.has(p.id)) continue;
      seen.add(p.id);
      people.push({ id: p.id, name: p.name.slice(0, 60) });
    }
    const entries = [];
    for (const e of Array.isArray(root.entries) ? root.entries : []) {
      if (!e || typeof e.id !== "string" || !seen.has(e.p) || !CURRENCIES.includes(e.c)) continue;
      if (!Number.isInteger(e.a) || e.a <= 0 || (e.s !== 1 && e.s !== -1) || !validDate(e.d)) continue;
      const due = typeof e.due === "string" ? e.due : "";
      if (due && !validDate(due)) continue;
      // 1.20: a due time rides along only when there is a due date and the time is well formed.
      const dueTm = due && validTime(e.dueTm) ? e.dueTm : "";
      const row = { id: e.id, p: e.p, c: e.c, a: e.a, s: e.s, d: e.d, n: typeof e.n === "string" ? e.n.slice(0, 200) : "", due };
      if (dueTm) row.dueTm = dueTm;
      entries.push(row);
    }
    return { people, entries };
  }

  function encode(data) { return JSON.stringify({ v: 1, people: data.people, entries: data.entries }); }

  function csv(data) {
    const esc = s => '"' + String(s).replace(/"/g, '""') + '"';
    const rows = [["person", "date", "currency", "direction", "amount", "note"].join(",")];
    const name = Object.fromEntries(data.people.map(p => [p.id, p.name]));
    for (const e of data.entries.slice().sort((a, b) => cmp(a.d, b.d) || cmp(a.id, b.id))) {
      rows.push([esc(name[e.p] || ""), e.d, e.c, e.s > 0 ? "owed_to_me" : "i_owe", formatAmount(e.a, e.c).replace(/,/g, ""), esc(e.n)].join(","));
    }
    return rows.join("\n") + "\n";
  }

  const L = { CARRY, CURRENCIES, SYMBOL, formatAmount, parseAmount, balance, totals, order, closeBalance, validDate, validTime, validPin, newSalt, cleanTyping, groupTyping, statement, statementRows, money, reminderText, recentPeople, backupAgeText, decode, encode, csv };
  if (typeof module !== "undefined" && module.exports) module.exports = L; else root.Ledger = L;
})(typeof window !== "undefined" ? window : globalThis);

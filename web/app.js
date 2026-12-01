/* Review build of Daftar: same rules as the Android app (logic.js), data kept in this browser only. */
(function () {
  "use strict";
  const L = window.Ledger;
  const KEY = "daftar.v1";
  const now = () => (typeof window.DAFTAR_NOW === "function" ? new Date(window.DAFTAR_NOW()) : new Date());
  const iso = d => d.getFullYear() + "-" + String(d.getMonth() + 1).padStart(2, "0") + "-" + String(d.getDate()).padStart(2, "0");
  const uid = () => "x" + Date.now().toString(36) + Math.floor(Math.random() * 9000 + 1000);
  const app = document.getElementById("app");

  let data = L.decode(localStorage.getItem(KEY) || "") || { people: [], entries: [] };
  const ui = { route: "home", pid: null, eid: null, dir: 0, cur: null, sort: "date", q: "", filter: null, dialog: null, error: "", draft: null };

  const save = () => localStorage.setItem(KEY, L.encode(data));
  const money = (m, c) => (c === "usd" ? "$" + L.formatAmount(m, c) : L.formatAmount(m, c) + " ل.ل");
  const side = b => (b > 0 ? "لي عنده" : b < 0 ? "له عندي" : "مسدد");
  const cls = b => (b > 0 ? "pos" : b < 0 ? "neg" : "zero");
  const esc = s => String(s).replace(/[&<>"]/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
  const count = (n, one, many) => (n === 1 ? one : n + " " + many);
  const person = id => data.people.find(p => p.id === id);

  function go(route, extra) { Object.assign(ui, { route, error: "", dialog: null, draft: null }, extra || {}); render(); window.scrollTo(0, 0); }

  function totalsCard() {
    const cells = L.CURRENCIES.map(c => {
      const t = L.totals(data.entries, c);
      return `<div class="paper" style="border:0"><div class="lbl">${c === "usd" ? "دولار" : "ليرة"}</div>
        <div class="val ${cls(t.net)}" data-total="${c}">${esc(money(Math.abs(t.net), c))}</div>
        <div class="lbl">${t.net === 0 ? "متوازن" : side(t.net)}</div></div>`;
    }).join("");
    return `<div class="paper totals">${cells.replace('<div class="paper" style="border:0">', "<div>").replace('<div class="paper" style="border:0">', "<div>")}</div>`;
  }

  function home() {
    const ids = L.order(data.people, data.entries, ui.q, ui.cur || "all", ui.sort);
    const rows = ids.map(id => {
      const p = person(id);
      const mine = data.entries.filter(e => e.p === id);
      const curs = L.CURRENCIES.filter(c => (!ui.cur || ui.cur === c) && mine.some(e => e.c === c));
      const amts = curs.map(c => { const b = L.balance(data.entries, id, c); return `<span class="${cls(b)}">${esc(b === 0 ? "مسدد" : side(b) + " " + money(Math.abs(b), c))}</span>`; }).join("<small></small>");
      return `<li class="person" data-id="${id}"><div><div class="name">${esc(p.name)}</div><div class="sub">${count(mine.length, "قيد واحد", "قيود")}</div></div><div class="amts">${amts}</div></li>`;
    }).join("");
    const emptyMsg = data.people.length ? "جرّب كلمة تانية أو غيّر العملة." : "اضغط «قيد جديد» لتسجل أول مبلغ.";
    return `<div class="bar"><h1 class="grow">دفتر</h1><button class="link" id="menu" aria-label="القائمة">&#8801;</button></div>
      ${totalsCard()}
      <div class="seg" id="curseg">${[["الكل", null], ["$", "usd"], ["ل.ل", "lbp"]].map(([t, c]) => `<button type="button" data-cur="${c || ""}" class="${ui.cur === c ? "on" : ""}">${t}</button>`).join("")}</div>
      ${data.people.length ? `<input type="search" id="search" placeholder="ابحث باسم أو ملاحظة" value="${esc(ui.q)}">
      <div class="row"><span class="lbl">ترتيب</span><div class="chips">${[["date", "الأحدث"], ["name", "الاسم"], ["balance", "الرصيد"]].map(([k, t]) => `<button type="button" class="chip ${ui.sort === k ? "on" : ""}" data-sort="${k}">${t}</button>`).join("")}</div></div>` : ""}
      ${rows ? `<ul class="paper" id="list">${rows}</ul>` : `<div class="empty" id="empty">${emptyMsg}</div>`}
      <div class="note">نسخة للمراجعة. البيانات محفوظة في هالمتصفح بس.</div>
      <div class="fab"><button class="btn" id="add" type="button">+  قيد جديد</button></div>`;
  }

  function personPage() {
    const p = person(ui.pid);
    if (!p) { ui.route = "home"; return home(); }
    const mine = data.entries.filter(e => e.p === p.id);
    const has = L.CURRENCIES.filter(c => mine.some(e => e.c === c));
    const cards = has.map(c => {
      const b = L.balance(data.entries, p.id, c);
      return `<div class="paper" style="padding:14px 16px;margin-bottom:10px"><div class="lbl">${c === "usd" ? "الدولار" : "الليرة"}</div>
        <div class="val ${cls(b)}" data-bal="${c}">${b === 0 ? "مسدد" : esc(side(b) + " " + money(Math.abs(b), c))}</div>
        <button class="link muted" data-close="${c}" type="button">إغلاق الحساب</button></div>`;
    }).join("");
    const list = mine.filter(e => !ui.filter || e.c === ui.filter).sort((a, b) => (a.d < b.d ? 1 : a.d > b.d ? -1 : a.id < b.id ? 1 : -1));
    const entries = list.map(e => `<li class="entry" data-eid="${e.id}"><div class="top"><span class="${e.s > 0 ? "pos" : "neg"}">${e.s > 0 ? "+" : "-"}${esc(money(e.a, e.c))}</span><span>${e.s > 0 ? "لي عنده" : "له عندي"}</span></div>
      <div class="meta">${e.d}${e.n ? " · " + esc(e.n) : ""}</div>
      <div class="acts"><button class="link" data-edit="${e.id}" type="button">تعديل</button><button class="link danger" data-del="${e.id}" type="button">حذف</button></div></li>`).join("");
    return `<div class="bar"><button class="link" id="back" type="button">&#8594;  رجوع</button><span class="grow"></span><button class="link muted" id="rename" type="button">تعديل الاسم</button><button class="link danger" id="delperson" type="button">حذف</button></div>
      <h1>${esc(p.name)}</h1><div style="height:12px"></div>
      ${cards || `<div class="paper empty" id="noentries">ما في قيود لهالشخص بعد.</div>`}
      ${mine.length ? `<div class="row"><h2 class="grow" style="flex:1">العمليات</h2><div class="chips"><button type="button" class="chip ${!ui.filter ? "on" : ""}" data-f="">الكل</button>${has.length > 1 ? `<button type="button" class="chip ${ui.filter === "usd" ? "on" : ""}" data-f="usd">$</button><button type="button" class="chip ${ui.filter === "lbp" ? "on" : ""}" data-f="lbp">ل.ل</button>` : ""}</div></div>
      <ul class="paper">${entries}</ul>
      <div class="row"><button class="btn alt" id="share" type="button">مشاركة كشف الحساب</button></div>` : ""}
      <div class="fab"><div class="dirs"><button class="btn" id="add-owed" style="background:var(--green)" type="button">لي عنده</button><button class="btn" id="add-owe" style="background:var(--red)" type="button">له عندي</button></div></div>`;
  }

  function editor() {
    const ex = data.entries.find(e => e.id === ui.eid);
    const fixed = person(ui.pid);
    const d = ui.draft || (ui.draft = {
      name: fixed ? fixed.name : "", dir: ex ? ex.s : ui.dir, cur: ex ? ex.c : ui.cur || "usd",
      amount: ex ? L.formatAmount(ex.a, ex.c).replace(/,/g, "") : "", date: ex ? ex.d : iso(now()), note: ex ? ex.n : "",
    });
    return `<div class="bar"><button class="link" id="back" type="button">&#8594;  رجوع</button></div>
      <h1 style="font-size:26px">${ex ? "تعديل القيد" : "قيد جديد"}</h1>
      <form id="form" novalidate>
      <div class="field"><label for="f-name">الاسم</label><input id="f-name" value="${esc(d.name)}" ${fixed ? "readonly" : ""} maxlength="60" autocomplete="off"></div>
      <div class="field dirs"><button type="button" class="dir green ${d.dir === 1 ? "on" : ""}" data-dir="1"><b>لي عنده</b><span>هو مديون إلي</span></button><button type="button" class="dir red ${d.dir === -1 ? "on" : ""}" data-dir="-1"><b>له عندي</b><span>أنا مديون إله</span></button></div>
      <div class="field"><label>العملة</label><div class="seg" id="f-cur">${[["usd", "$"], ["lbp", "ل.ل"]].map(([c, t]) => `<button type="button" data-c="${c}" class="${d.cur === c ? "on" : ""}">${t}</button>`).join("")}</div></div>
      <div class="field"><label for="f-amount">المبلغ</label><input id="f-amount" inputmode="decimal" dir="ltr" style="text-align:start" value="${esc(L.groupTyping(d.amount))}" autocomplete="off"></div>
      <div class="field"><label for="f-date">التاريخ</label><input id="f-date" type="date" value="${esc(d.date)}"></div>
      <div class="field"><label for="f-note">ملاحظة (اختياري)</label><input id="f-note" value="${esc(d.note)}" maxlength="200" autocomplete="off"></div>
      <div class="err" id="err">${esc(ui.error)}</div>
      <button class="btn" id="save" type="submit">حفظ القيد</button></form>`;
  }

  function menu() {
    return `<div class="bar"><button class="link" id="back" type="button">&#8594;  رجوع</button></div><h1 style="font-size:26px">القائمة</h1><div style="height:12px"></div>
      <div class="paper"><button class="menu-row" id="m-reports" type="button">التقارير<small>إجمالي كل عملة وأكبر الأرصدة</small></button>
      <button class="menu-row" id="m-backup" type="button">حفظ نسخة احتياطية<small>ملف تحفظه أو تبعته لحالك</small></button>
      <button class="menu-row" id="m-restore" type="button">استرجاع نسخة احتياطية<small>بتستبدل البيانات الحالية</small></button>
      <button class="menu-row" id="m-export" type="button">تصدير القيود (CSV)<small>لفتحها في إكسل</small></button></div>
      <input type="file" id="file" accept=".json,application/json" hidden>
      <div class="note">دفتر · نسخة المراجعة على الويب</div>`;
  }

  function reports() {
    const blocks = L.CURRENCIES.map(c => {
      const t = L.totals(data.entries, c);
      const rows = data.people.map(p => [p, L.balance(data.entries, p.id, c)]).filter(r => r[1] !== 0);
      const owed = rows.filter(r => r[1] > 0).sort((a, b) => b[1] - a[1]).slice(0, 5);
      const owe = rows.filter(r => r[1] < 0).sort((a, b) => a[1] - b[1]).slice(0, 5);
      const list = (title, arr) => arr.length ? `<div class="lbl" style="margin-top:12px">${title}</div>${arr.map(([p, b]) => `<div class="rank" data-open="${p.id}"><span>${esc(p.name)}</span><span>${esc(money(Math.abs(b), c))}</span></div>`).join("")}` : "";
      return `<div class="paper" style="padding:14px 16px;margin-bottom:12px"><h2 style="font-size:18px">${c === "usd" ? "الدولار" : "الليرة اللبنانية"}</h2>
        <div class="rank"><span>لي عند الناس</span><span class="pos">${esc(money(t.owed, c))}</span></div>
        <div class="rank"><span>للناس عندي</span><span class="neg">${esc(money(t.owe, c))}</span></div>
        <div class="rank"><b>الصافي</b><b class="${cls(t.net)}">${t.net === 0 ? "متوازن" : esc(side(t.net) + " " + money(Math.abs(t.net), c))}</b></div>
        ${list("أكثر ناس لي عندهم", owed)}${list("أكثر ناس لهم عندي", owe)}${!owed.length && !owe.length ? '<div class="lbl" style="margin-top:10px">ما في أرصدة مفتوحة.</div>' : ""}</div>`;
    }).join("");
    return `<div class="bar"><button class="link" id="back" type="button">&#8594;  رجوع</button></div><h1 style="font-size:26px">التقارير</h1><div style="height:12px"></div>${blocks}`;
  }

  function dialogHtml() {
    const d = ui.dialog;
    if (!d) return "";
    return `<div class="dialog-bg" id="dlg"><div class="dialog"><h2>${esc(d.title)}</h2>${d.body ? `<p>${esc(d.body)}</p>` : ""}${d.input !== undefined ? `<input id="dlg-input" value="${esc(d.input)}" maxlength="60">` : ""}
      <div class="acts"><button class="btn ${d.danger ? "" : ""}" id="dlg-ok" style="${d.danger ? "background:var(--red)" : ""}" type="button">${esc(d.ok)}</button><button class="btn alt" id="dlg-cancel" type="button">إلغاء</button></div></div></div>`;
  }

  function render() {
    app.innerHTML = (ui.route === "person" ? personPage() : ui.route === "editor" ? editor() : ui.route === "menu" ? menu() : ui.route === "reports" ? reports() : home()) + dialogHtml();
    wire();
  }

  function download(name, text, type) {
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([text], { type }));
    a.download = name;
    document.body.appendChild(a);
    a.click();
    a.remove();
  }

  function saveEntry() {
    const d = ui.draft;
    const name = d.name.trim();
    if (!name) { ui.error = "اكتب الاسم"; return render(); }
    if (d.dir === 0) { ui.error = "اختر: لي عنده أو له عندي"; return render(); }
    const a = L.parseAmount(d.amount, d.cur);
    if (a === null) { ui.error = "اكتب مبلغ صحيح أكبر من صفر"; return render(); }
    if (!L.validDate(d.date)) { ui.error = "التاريخ غير صحيح"; return render(); }
    let p = ui.pid ? person(ui.pid) : data.people.find(x => x.name.trim().toLowerCase() === name.toLowerCase());
    if (!p) { p = { id: uid(), name }; data.people.push(p); }
    const entry = { id: ui.eid || uid(), p: p.id, c: d.cur, a, s: d.dir, d: d.date, n: d.note.trim() };
    data.entries = ui.eid ? data.entries.map(e => (e.id === ui.eid ? entry : e)) : data.entries.concat([entry]);
    save();
    go("person", { pid: p.id, eid: null });
  }

  function wire() {
    const $ = id => document.getElementById(id);
    const on = (id, fn) => { const el = $(id); if (el) el.addEventListener("click", fn); };
    const all = (sel, fn) => app.querySelectorAll(sel).forEach(el => el.addEventListener("click", () => fn(el)));
    on("back", () => go(ui.route === "reports" ? "menu" : ui.route === "editor" && ui.pid ? "person" : ui.route === "menu" || ui.route === "person" || ui.route === "editor" ? "home" : "home"));
    on("menu", () => go("menu"));
    on("add", () => go("editor", { pid: null, eid: null, dir: 0 }));
    all("[data-cur]", el => { ui.cur = el.dataset.cur || null; render(); });
    all("[data-sort]", el => { ui.sort = el.dataset.sort; render(); });
    const s = $("search");
    if (s) s.addEventListener("input", () => {
      ui.q = s.value;
      const pos = s.selectionStart;
      render();
      const n = $("search"); n.focus(); n.setSelectionRange(pos, pos);
    });
    all("[data-id]", el => go("person", { pid: el.dataset.id, filter: null }));
    all("[data-open]", el => go("person", { pid: el.dataset.open, filter: null }));
    all("[data-f]", el => { ui.filter = el.dataset.f || null; render(); });
    on("add-owed", () => go("editor", { eid: null, dir: 1 }));
    on("add-owe", () => go("editor", { eid: null, dir: -1 }));
    all("[data-edit]", el => go("editor", { eid: el.dataset.edit }));
    all("[data-del]", el => { ui.dialog = { kind: "del", id: el.dataset.del, title: "حذف القيد؟", body: "ما بتقدر ترجّعو بعد الحذف.", ok: "حذف", danger: true }; render(); });
    on("delperson", () => { const n = data.entries.filter(e => e.p === ui.pid).length; ui.dialog = { kind: "delperson", title: "حذف " + person(ui.pid).name + "؟", body: "رح تنحذف كل قيوده (" + count(n, "قيد واحد", "قيود") + "). ما بتقدر ترجّعها بعد.", ok: "حذف", danger: true }; render(); });
    on("rename", () => { ui.dialog = { kind: "rename", title: "تعديل الاسم", input: person(ui.pid).name, ok: "حفظ" }; render(); });
    all("[data-close]", el => { ui.dialog = { kind: "close", cur: el.dataset.close, title: "إغلاق حساب " + (el.dataset.close === "usd" ? "الدولار" : "الليرة"), body: "رح يتحول الرصيد لقيد واحد باسم «" + L.CARRY + "» والقيود القديمة بتنحذف من هالعملة.", ok: "إغلاق", danger: true }; render(); });
    on("share", () => {
      const text = L.statement(person(ui.pid), data.entries, iso(now()));
      if (navigator.share) navigator.share({ text }).catch(() => {}); else download("statement.txt", text, "text/plain");
    });
    // editor
    const d = ui.draft;
    const bind = (id, key) => { const el = $(id); if (el) el.addEventListener("input", () => { d[key] = el.value; }); };
    bind("f-name", "name");
    const amt = $("f-amount");
    if (amt) amt.addEventListener("input", () => {
      const before = amt.value.slice(0, amt.selectionStart == null ? amt.value.length : amt.selectionStart);
      d.amount = L.cleanTyping(amt.value, d.cur);
      const keep = L.cleanTyping(before, d.cur).length;
      amt.value = L.groupTyping(d.amount);
      let pos = 0, seen = 0;
      while (pos < amt.value.length && seen < keep) { if (amt.value[pos] !== ",") seen++; pos++; }
      amt.setSelectionRange(pos, pos);
    }); bind("f-date", "date"); bind("f-note", "note");
    all("[data-dir]", el => { d.dir = +el.dataset.dir; ui.error = ""; render(); });
    all("[data-c]", el => { d.cur = el.dataset.c; d.amount = L.cleanTyping(d.amount, d.cur); render(); });
    const f = $("form");
    if (f) f.addEventListener("submit", e => { e.preventDefault(); saveEntry(); });
    // menu
    on("m-reports", () => go("reports"));
    on("m-backup", () => download("daftar-backup-" + iso(now()) + ".json", L.encode(data), "application/json"));
    on("m-export", () => download("daftar-entries-" + iso(now()) + ".csv", L.csv(data), "text/csv"));
    on("m-restore", () => $("file").click());
    const file = $("file");
    if (file) file.addEventListener("change", () => {
      const fl = file.files[0];
      if (!fl) return;
      fl.text().then(t => restoreFrom(t));
    });
    // dialog
    on("dlg-cancel", () => { ui.dialog = null; render(); });
    on("dlg-ok", () => confirmDialog());
  }

  function restoreFrom(text) {
    let ok = false;
    try { ok = Array.isArray(JSON.parse(text).people); } catch (e) { ok = false; }
    const parsed = ok ? L.decode(text) : null;
    if (!parsed) { ui.dialog = { kind: "info", title: "هاد الملف مش نسخة احتياطية من دفتر", ok: "تم" }; return render(); }
    ui.dialog = { kind: "restore", parsed, title: "استرجاع نسخة احتياطية؟", body: "في النسخة " + count(parsed.people.length, "شخص واحد", "أشخاص") + " و" + count(parsed.entries.length, "قيد واحد", "قيود") + ". رح تنستبدل بياناتك الحالية فيها.", ok: "استرجاع", danger: true };
    render();
  }
  window.__restoreFrom = restoreFrom;

  function confirmDialog() {
    const d = ui.dialog;
    if (d.kind === "del") { data.entries = data.entries.filter(e => e.id !== d.id); save(); ui.dialog = null; return render(); }
    if (d.kind === "delperson") { data.entries = data.entries.filter(e => e.p !== ui.pid); data.people = data.people.filter(p => p.id !== ui.pid); save(); return go("home"); }
    if (d.kind === "rename") {
      const n = document.getElementById("dlg-input").value.trim();
      if (n) { person(ui.pid).name = n.slice(0, 60); save(); }
      ui.dialog = null; return render();
    }
    if (d.kind === "close") { data.entries = L.closeBalance(data.entries, ui.pid, d.cur, iso(now()), uid()); save(); ui.dialog = null; return render(); }
    if (d.kind === "restore") { data = d.parsed; save(); return go("home"); }
    ui.dialog = null; render();
  }

  render();
})();

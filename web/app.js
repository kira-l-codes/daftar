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
  const SET = "daftar.settings";
  let settings = { remind: true, lastBackup: 0, lastCur: null, lockHash: "", lockSalt: "" };
  try { Object.assign(settings, JSON.parse(localStorage.getItem(SET) || "{}")); } catch (e) {}
  const saveSettings = () => localStorage.setItem(SET, JSON.stringify(settings));
  // A tiny sync hash is enough for this review build; the Android app uses SHA-256.
  const hash = (pin, salt) => {
    let h1 = 0x811c9dc5, h2 = 0x811c9dc5;
    const s = salt + ":" + pin;
    for (let i = 0; i < s.length; i++) {
      h1 = Math.imul(h1 ^ s.charCodeAt(i), 16777619) >>> 0;
      h2 = Math.imul(h2 ^ s.charCodeAt(s.length - 1 - i), 16777619) >>> 0;
    }
    return h1.toString(16) + h2.toString(16);
  };
  const ui = { route: "home", pid: null, eid: null, dir: 0, settle: false, cur: null, sort: "date", q: "", filter: null, dialog: null, error: "", draft: null, toast: null, locked: !!settings.lockHash };
  const daysSince = ms => (ms <= 0 ? -1 : Math.max(0, Math.round((new Date(iso(now())) - new Date(iso(new Date(ms)))) / 86400000)));

  const save = () => localStorage.setItem(KEY, L.encode(data));
  const money = (m, c) => (c === "usd" ? "$" + L.formatAmount(m, c) : L.formatAmount(m, c) + " ل.ل");
  const side = b => (b > 0 ? "لي عنده" : b < 0 ? "له عندي" : "مسدّد");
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
      const settled = mine.length && L.CURRENCIES.every(c => L.balance(data.entries, id, c) === 0);
      const curs = L.CURRENCIES.filter(c => (!ui.cur || ui.cur === c) && mine.some(e => e.c === c));
      const amts = settled ? '<span class="settled-badge">مسدّد ✓</span>' :
        curs.map(c => { const b = L.balance(data.entries, id, c); return `<span class="${cls(b)}">${esc(b === 0 ? "مسدّد" : side(b) + " " + money(Math.abs(b), c))}</span>`; }).join("<small></small>");
      return `<li class="person${settled ? " settled" : ""}" data-id="${id}"><div><div class="name">${esc(p.name)}</div><div class="sub">${settled ? "خالص الحساب" : count(mine.length, "قيد واحد", "قيود")}</div></div><div class="amts">${amts}</div></li>`;
    }).join("");
    const bDays = daysSince(settings.lastBackup);
    const backupLine = settings.remind ? `<div class="backup-line${data.entries.length && (bDays < 0 || bDays > 7) ? " stale" : ""}" id="backup-line">☁ ${bDays < 0 ? "لا توجد نسخة احتياطية بعد" : "آخر نسخة احتياطية: " + L.backupAgeText(bDays)}</div>` : "";
    const quickIds = L.recentPeople(data.people, data.entries, 3);
    const quick = quickIds.length ? `<div class="quick"><span class="lbl">إضافة سريعة:</span>${quickIds.map(id => `<button type="button" class="chip" data-quick="${id}">${esc(person(id).name)}</button>`).join("")}</div>` : "";
    const emptyMsg = data.people.length ? "جرّب كلمة أخرى أو غيّر العملة." : "اضغط «قيد جديد» لتسجيل أول مبلغ.";
    return `<div class="bar"><h1 class="grow">دفتر</h1><button class="link" id="menu" aria-label="القائمة">&#8801;</button></div>
      ${totalsCard()}
      <div class="seg" id="curseg">${[["الكل", null], ["$", "usd"], ["ل.ل", "lbp"]].map(([t, c]) => `<button type="button" data-cur="${c || ""}" class="${ui.cur === c ? "on" : ""}">${t}</button>`).join("")}</div>
      ${data.people.length ? `<input type="search" id="search" placeholder="ابحث باسم أو ملاحظة" value="${esc(ui.q)}">
      <div class="row"><span class="lbl">ترتيب</span><div class="chips">${[["date", "الأحدث"], ["name", "الاسم"], ["balance", "الرصيد"]].map(([k, t]) => `<button type="button" class="chip ${ui.sort === k ? "on" : ""}" data-sort="${k}">${t}</button>`).join("")}</div></div>` : ""}
      ${backupLine}
      ${rows ? `<ul class="paper" id="list">${rows}</ul>` : `<div class="empty" id="empty">${emptyMsg}</div>`}
      <div class="note">نسخة للمراجعة. البيانات محفوظة في هذا المتصفح فقط.</div>
      <div class="fab">${quick}<button class="btn" id="add" type="button">+  قيد جديد</button></div>`;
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
      <div class="meta">${e.d}${e.due ? ` · <span class="${e.due < iso(now()) ? "neg" : ""}">الاستحقاق: ${e.due}${e.dueTm ? " " + e.dueTm : ""}</span>` : ""}${e.n ? " · " + esc(e.n) : ""}</div>
      <div class="acts"><button class="link" data-edit="${e.id}" type="button">تعديل</button><button class="link danger" data-del="${e.id}" type="button">حذف</button></div></li>`).join("");
    const settled = mine.length && L.CURRENCIES.every(c => L.balance(data.entries, p.id, c) === 0);
    return `<div class="bar"><button class="link" id="back" type="button">&#8594;  رجوع</button><span class="grow"></span><button class="link muted" id="rename" type="button">تعديل الاسم</button><button class="link danger" id="delperson" type="button">حذف</button></div>
      <h1>${esc(p.name)} ${settled ? '<span class="settled-badge">مسدّد ✓</span>' : ""}</h1><div style="height:12px"></div>
      ${cards || `<div class="paper empty" id="noentries">لا توجد قيود لهذا الشخص بعد.</div>`}
      ${mine.length ? `<div class="row actions"><button class="btn alt" id="settle" type="button">تسديد</button><button class="btn alt" id="wa" type="button">تذكير واتساب</button><button class="btn alt" id="share" type="button">كشف حساب</button></div>
      <div class="row"><h2 class="grow" style="flex:1">العمليات</h2><div class="chips"><button type="button" class="chip ${!ui.filter ? "on" : ""}" data-f="">الكل</button>${has.length > 1 ? `<button type="button" class="chip ${ui.filter === "usd" ? "on" : ""}" data-f="usd">$</button><button type="button" class="chip ${ui.filter === "lbp" ? "on" : ""}" data-f="lbp">ل.ل</button>` : ""}</div></div>
      <ul class="paper">${entries}</ul>` : ""}
      <div class="fab"><div class="dirs"><button class="btn" id="add-owed" style="background:var(--green)" type="button">لي عنده</button><button class="btn" id="add-owe" style="background:var(--red)" type="button">له عندي</button></div></div>`;
  }

  function editor() {
    const ex = data.entries.find(e => e.id === ui.eid);
    const fixed = person(ui.pid);
    const settleInit = ui.settle && !ex && fixed ? L.CURRENCIES.map(c => [c, L.balance(data.entries, fixed.id, c)]).filter(r => r[1] !== 0).sort((a, b) => Math.abs(b[1]) - Math.abs(a[1]))[0] : null;
    const d = ui.draft || (ui.draft = {
      name: fixed ? fixed.name : "", dir: ex ? ex.s : (settleInit ? -Math.sign(settleInit[1]) : (ui.dir || 1)),
      cur: ex ? ex.c : (settleInit ? settleInit[0] : ui.cur || settings.lastCur || "usd"),
      amount: ex ? L.formatAmount(ex.a, ex.c).replace(/,/g, "") : (settleInit ? L.formatAmount(Math.abs(settleInit[1]), settleInit[0]).replace(/,/g, "") : ""),
      date: ex ? ex.d : iso(now()), due: ex ? ex.due || "" : "", dueTm: ex ? ex.dueTm || "" : "", note: ex ? ex.n : "",
    });
    const recent = L.recentPeople(data.people, data.entries, 4);
    return `<div class="bar"><button class="link" id="back" type="button">&#8594;  رجوع</button><span class="grow"></span>${!ex ? `<button class="link ${ui.settle ? "" : "muted"}" id="settle-toggle" type="button" style="color:${ui.settle ? "var(--ink)" : "var(--green)"}">${ui.settle ? "قيد عادي" : "تسديد سريع ⚡"}</button>` : ""}</div>
      <h1 style="font-size:26px">${ex ? "تعديل القيد" : "قيد معاملة جديدة"}</h1>
      ${ui.settle ? '<div class="lbl" style="margin-bottom:8px">يملأ التسديد الاتجاه والمبلغ من رصيد الشخص.</div>' : ""}
      <form id="form" novalidate>
      <div class="field dirs"><button type="button" class="dir green ${d.dir === 1 ? "on" : ""}" data-dir="1"><b>لي عنده ↗</b><span>مستحق لك بذمته</span></button><button type="button" class="dir red ${d.dir === -1 ? "on" : ""}" data-dir="-1"><b>له عندي ↙</b><span>مستحق عليك له</span></button></div>
      <div class="field"><label>المبلغ والعملة</label><div class="row" style="margin:0;gap:10px"><input id="f-amount" inputmode="decimal" dir="ltr" style="text-align:start;flex:1" value="${esc(L.groupTyping(d.amount))}" autocomplete="off"><div class="seg" id="f-cur" style="width:120px;flex:none">${[["usd", "$"], ["lbp", "ل.ل"]].map(([c, t]) => `<button type="button" data-c="${c}" class="${d.cur === c ? "on" : ""}">${t}</button>`).join("")}</div></div></div>
      <div class="field"><label for="f-name">الطرف المقابل (الاسم أو الحساب)</label><input id="f-name" value="${esc(d.name)}" ${fixed ? "readonly" : ""} maxlength="60" autocomplete="off" placeholder="اكتب اسم الشخص أو الجهة..."></div>
      ${!fixed && !ex && recent.length ? `<div class="chips" style="flex-wrap:wrap;margin:-4px 0 8px">${recent.map(id => `<button type="button" class="chip" data-recent="${id}">${esc(person(id).name)}</button>`).join("")}</div>` : ""}
      <div class="field"><label for="f-date">التاريخ</label><input id="f-date" type="date" value="${esc(d.date)}"></div>
      <div class="field"><label for="f-due">تاريخ الاستحقاق (اختياري)</label><div class="row" style="margin:0;gap:10px"><input id="f-due" type="date" value="${esc(d.due)}"><input id="f-due-tm" type="time" value="${esc(d.dueTm)}" style="width:130px;flex:none" aria-label="وقت الاستحقاق"></div></div>
      <div class="field"><label for="f-note">البيان (اختياري)</label><input id="f-note" value="${esc(d.note)}" maxlength="200" autocomplete="off" placeholder="أدخل تفاصيل إضافية..."></div>
      <div class="err" id="err">${esc(ui.error)}</div>
      <button class="btn" id="save" type="submit">حفظ القيد</button></form>`;
  }

  function menu() {
    const bDays = daysSince(settings.lastBackup);
    return `<div class="bar"><button class="link" id="back" type="button">&#8594;  رجوع</button></div><h1 style="font-size:26px">الإعدادات</h1>
      <div class="sec">الأمان</div>
      <div class="paper"><div class="toggle-row"><div><div>قفل التطبيق</div><small class="muted">رمز PIN على هذه النسخة؛ بصمة الإصبع على التطبيق</small></div><button class="switch ${settings.lockHash ? "on" : ""}" id="m-lock" role="switch" aria-checked="${!!settings.lockHash}" type="button"></button></div></div>
      <div class="sec">النسخ الاحتياطي</div>
      <div class="paper"><button class="menu-row" id="m-backup" type="button">حفظ نسخة احتياطية<small>${bDays < 0 ? "لا توجد نسخة بعد" : "آخر نسخة: " + L.backupAgeText(bDays)}</small></button>
      <div class="toggle-row"><div><div>تذكير بالنسخ</div><small class="muted">سطر على الصفحة الرئيسية</small></div><button class="switch ${settings.remind ? "on" : ""}" id="m-remind" role="switch" aria-checked="${!!settings.remind}" type="button"></button></div>
      <button class="menu-row" id="m-restore" type="button">استرجاع نسخة<small>استرجاع البيانات من ملف سابق</small></button></div>
      <div class="sec">التقارير</div>
      <div class="paper"><button class="menu-row" id="m-reports" type="button">كشوفات الحسابات<small>الإجماليات وأكبر الأرصدة</small></button>
      <button class="menu-row" id="m-pdf" type="button">تصدير كشف حساب PDF<small>كشف برصيد متحرك لكل شخص (نافذة طباعة)</small></button>
      <button class="menu-row" id="m-export" type="button">تصدير القيود (CSV)<small>لفتحها في إكسل</small></button></div>
      <input type="file" id="file" accept=".json,application/json" hidden>
      <div class="note">دفتر · نسخة المراجعة على الويب</div>`;
  }

  function lockScreen() {
    return `<div class="lock"><h1 style="font-size:40px">دفتر</h1><div class="lbl" style="margin-bottom:18px">التطبيق مقفول</div>
      <form id="lockform"><input id="lock-pin" type="password" inputmode="numeric" pattern="[0-9]*" placeholder="رمز PIN" autocomplete="off">
      <div class="err" id="lock-err"></div>
      <button class="btn" type="submit">فتح</button></form></div>`;
  }

  function statementPrint(p) {
    const rows = c => L.statementRows(data.entries, p.id, c).map(r =>
      `<tr><td>${r.d}</td><td>${esc(r.n)}${r.due ? ` (استحقاق ${r.due}${r.dueTm ? " " + r.dueTm : ""})` : ""}</td><td class="${r.s > 0 ? "pos" : "neg"}">${r.s > 0 ? "+" : "-"}${esc(L.money(r.a, c))}</td><td>${esc(L.money(Math.abs(r.run), c))}</td></tr>`).join("");
    const sections = L.CURRENCIES.filter(c => L.statementRows(data.entries, p.id, c).length).map(c => {
      const b = L.balance(data.entries, p.id, c);
      const bal = b === 0 ? "الرصيد: صفر (مسدّد)" : b > 0 ? "الرصيد: لي عنده " + L.money(b, c) : "الرصيد: له عندي " + L.money(-b, c);
      return `<h2>${c === "usd" ? "الدولار الأمريكي ($)" : "الليرة اللبنانية (ل.ل)"}</h2>
        <table><tr><th>التاريخ</th><th>البيان</th><th>المبلغ</th><th>الرصيد المتحرك</th></tr>${rows(c)}</table><p class="bal">${esc(bal)}</p>`;
    }).join("");
    const w = window.open("", "_blank");
    if (!w) { ui.dialog = { kind: "info", title: "المتصفح منع النافذة المنبثقة", ok: "تم" }; return render(); }
    w.document.write(`<!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><title>كشف حساب ${esc(p.name)}</title>
      <style>body{font-family:"Noto Naskh Arabic",Tahoma,sans-serif;margin:36px;color:#1f1c18}h1{font-size:22px}h2{font-size:16px;margin:22px 0 8px}
      table{width:100%;border-collapse:collapse}td,th{border-bottom:1px solid #e3dccb;padding:6px 8px;text-align:right;font-size:13px}th{color:#7a7367}
      .pos{color:#246345}.neg{color:#9e382b}.bal{font-weight:700;margin-top:8px}</style></head>
      <body><h1>كشف حساب: ${esc(p.name)}</h1><div>${iso(now())} · دفتر</div>${sections}
      <script>onload=()=>print()<\/script></body></html>`);
    w.document.close();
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
        ${list("أكثر ناس لي عندهم", owed)}${list("أكثر ناس لهم عندي", owe)}${!owed.length && !owe.length ? '<div class="lbl" style="margin-top:10px">لا توجد أرصدة مفتوحة.</div>' : ""}</div>`;
    }).join("");
    return `<div class="bar"><button class="link" id="back" type="button">&#8594;  رجوع</button></div><h1 style="font-size:26px">التقارير</h1><div style="height:12px"></div>${blocks}`;
  }

  function dialogHtml() {
    const d = ui.dialog;
    if (!d) return "";
    if (d.kind === "lock-setup" || d.kind === "lock-off") {
      const two = d.kind === "lock-setup";
      return `<div class="dialog-bg" id="dlg"><div class="dialog"><h2>${esc(d.title)}</h2>${d.body ? `<p>${esc(d.body)}</p>` : ""}
        <input id="lock-p1" type="password" inputmode="numeric" placeholder="الرمز (4-8 أرقام)" autocomplete="off">
        ${two ? '<input id="lock-p2" type="password" inputmode="numeric" placeholder="تأكيد الرمز" autocomplete="off" style="margin-top:8px">' : ""}
        <div class="err" id="lock-dlg-err"></div>
        <div class="acts"><button class="btn" id="dlg-ok" type="button">${esc(d.ok)}</button><button class="btn alt" id="dlg-cancel" type="button">إلغاء</button></div></div></div>`;
    }
    return `<div class="dialog-bg" id="dlg"><div class="dialog"><h2>${esc(d.title)}</h2>${d.body ? `<p>${esc(d.body)}</p>` : ""}${d.input !== undefined ? `<input id="dlg-input" value="${esc(d.input)}" maxlength="60">` : ""}
      <div class="acts"><button class="btn ${d.danger ? "" : ""}" id="dlg-ok" style="${d.danger ? "background:var(--red)" : ""}" type="button">${esc(d.ok)}</button>${d.alt ? `<button class="btn alt" id="dlg-alt" type="button">${esc(d.alt)}</button>` : ""}<button class="btn alt" id="dlg-cancel" type="button">إلغاء</button></div></div></div>`;
  }

  function toastHtml() {
    if (!ui.toast) return "";
    return `<div class="toast" id="toast"><span class="grow">تم حذف القيد</span><button class="toast-act" id="toast-undo" type="button">تراجع</button><button class="toast-x" id="toast-x" type="button">✕</button></div>`;
  }

  let toastTimer = null;
  function showToast() {
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { ui.toast = null; render(); }, 6000);
  }

  function render() {
    if (ui.locked) {
      app.innerHTML = lockScreen();
      const f = document.getElementById("lockform");
      f.addEventListener("submit", e => {
        e.preventDefault();
        const pin = document.getElementById("lock-pin").value;
        if (hash(pin, settings.lockSalt) === settings.lockHash) { ui.locked = false; render(); }
        else document.getElementById("lock-err").textContent = "الرمز غير صحيح";
      });
      return;
    }
    app.innerHTML = (ui.route === "person" ? personPage() : ui.route === "editor" ? editor() : ui.route === "menu" ? menu() : ui.route === "reports" ? reports() : home()) + dialogHtml() + toastHtml();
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
    if (d.due && !L.validDate(d.due)) { ui.error = "تاريخ الاستحقاق غير صحيح"; return render(); }
    if (d.dueTm && !d.due) { ui.error = "اختر تاريخ الاستحقاق أولاً"; return render(); }
    if (d.dueTm && !L.validTime(d.dueTm)) { ui.error = "وقت الاستحقاق غير صحيح"; return render(); }
    const entry = { id: ui.eid || uid(), p: p.id, c: d.cur, a, s: d.dir, d: d.date, n: d.note.trim(), due: d.due || "", dueTm: d.due ? d.dueTm || "" : "" };
    data.entries = ui.eid ? data.entries.map(e => (e.id === ui.eid ? entry : e)) : data.entries.concat([entry]);
    if (!ui.eid) { settings.lastCur = d.cur; saveSettings(); }
    save();
    go("person", { pid: p.id, eid: null, settle: false });
  }

  function wire() {
    const $ = id => document.getElementById(id);
    const on = (id, fn) => { const el = $(id); if (el) el.addEventListener("click", fn); };
    const all = (sel, fn) => app.querySelectorAll(sel).forEach(el => el.addEventListener("click", () => fn(el)));
    on("back", () => { ui.draft = null; go(ui.route === "reports" ? "menu" : ui.route === "editor" && ui.pid ? "person" : ui.route === "menu" || ui.route === "person" || ui.route === "editor" ? "home" : "home"); });
    on("menu", () => go("menu"));
    on("add", () => { ui.draft = null; ui.settle = false; go("editor", { pid: null, eid: null, dir: 0 }); });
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
    all("[data-quick]", el => { ui.draft = null; ui.settle = false; go("editor", { pid: el.dataset.quick, eid: null, dir: 1 }); });
    all("[data-f]", el => { ui.filter = el.dataset.f || null; render(); });
    on("add-owed", () => { ui.draft = null; ui.settle = false; go("editor", { eid: null, dir: 1 }); });
    on("add-owe", () => { ui.draft = null; ui.settle = false; go("editor", { eid: null, dir: -1 }); });
    all("[data-edit]", el => { ui.draft = null; ui.settle = false; go("editor", { eid: el.dataset.edit }); });
    all("[data-del]", el => {
      const e = data.entries.find(x => x.id === el.dataset.del);
      if (!e) return;
      data.entries = data.entries.filter(x => x.id !== e.id);
      save();
      ui.toast = { entry: e };
      render();
      showToast();
    });
    on("toast-undo", () => { if (ui.toast) { data.entries = data.entries.concat([ui.toast.entry]); save(); ui.toast = null; render(); } });
    on("toast-x", () => { ui.toast = null; render(); });
    on("settle", () => { ui.draft = null; ui.settle = true; go("editor", { eid: null, dir: 0 }); });
    on("wa", () => {
      const t = L.reminderText(person(ui.pid), data.entries);
      if (!t) return;
      const w = window.open("https://wa.me/?text=" + encodeURIComponent(t), "_blank");
      if (!w && navigator.clipboard) navigator.clipboard.writeText(t);
    });
    on("delperson", () => { const n = data.entries.filter(e => e.p === ui.pid).length; ui.dialog = { kind: "delperson", title: "حذف " + person(ui.pid).name + "؟", body: "ستُحذف كل قيوده (" + count(n, "قيد واحد", "قيود") + "). لا يمكنك استرجاعها بعد ذلك.", ok: "حذف", danger: true }; render(); });
    on("rename", () => { ui.dialog = { kind: "rename", title: "تعديل الاسم", input: person(ui.pid).name, ok: "حفظ" }; render(); });
    all("[data-close]", el => { ui.dialog = { kind: "close", cur: el.dataset.close, title: "إغلاق حساب " + (el.dataset.close === "usd" ? "الدولار" : "الليرة"), body: "سيتحول الرصيد إلى قيد واحد باسم «" + L.CARRY + "» وستُحذف القيود القديمة من هذه العملة.", ok: "إغلاق", danger: true }; render(); });
    on("share", () => {
      ui.dialog = { kind: "stmt", title: "كشف حساب " + person(ui.pid).name, body: "كشف مرتّب برصيد متحرك بعد كل قيد.", ok: "ملف PDF", alt: "نص للمشاركة" };
      render();
    });
    // editor
    const d = ui.draft;
    const bind = (id, key) => { const el = $(id); if (el) el.addEventListener("input", () => { d[key] = el.value; }); };
    bind("f-name", "name");
    const amt = $("f-amount");
    if (amt) {
      amt.addEventListener("input", () => {
        const before = amt.value.slice(0, amt.selectionStart == null ? amt.value.length : amt.selectionStart);
        d.amount = L.cleanTyping(amt.value, d.cur);
        const keep = L.cleanTyping(before, d.cur).length;
        amt.value = L.groupTyping(d.amount);
        let pos = 0, seen = 0;
        while (pos < amt.value.length && seen < keep) { if (amt.value[pos] !== ",") seen++; pos++; }
        amt.setSelectionRange(pos, pos);
      });
      if (!ui.eid && ui.route === "editor" && document.activeElement === document.body) amt.focus();
    }
    bind("f-date", "date"); bind("f-due", "due"); bind("f-due-tm", "dueTm"); bind("f-note", "note");
    all("[data-dir]", el => { d.dir = +el.dataset.dir; ui.error = ""; render(); });
    all("[data-c]", el => { d.cur = el.dataset.c; d.amount = L.cleanTyping(d.amount, d.cur); render(); });
    on("settle-toggle", () => { ui.settle = !ui.settle; ui.draft = null; render(); });
    all("[data-recent]", el => {
      const rp = person(el.dataset.recent);
      d.name = rp.name;
      if (ui.settle) {
        const rows = L.CURRENCIES.map(c => [c, L.balance(data.entries, rp.id, c)]).filter(r => r[1] !== 0).sort((a, b) => Math.abs(b[1]) - Math.abs(a[1]));
        if (rows.length) { const [c, b] = rows[0]; d.cur = c; d.dir = -Math.sign(b); d.amount = L.formatAmount(Math.abs(b), c).replace(/,/g, ""); }
      }
      render();
    });
    const f = $("form");
    if (f) f.addEventListener("submit", e => { e.preventDefault(); saveEntry(); });
    // menu
    on("m-reports", () => go("reports"));
    on("m-backup", () => { settings.lastBackup = now(); saveSettings(); download("daftar-backup-" + iso(now()) + ".json", L.encode(data), "application/json"); });
    on("m-export", () => download("daftar-entries-" + iso(now()) + ".csv", L.csv(data), "text/csv"));
    on("m-restore", () => $("file").click());
    on("m-remind", () => { settings.remind = !settings.remind; saveSettings(); render(); });
    on("m-lock", () => {
      ui.dialog = settings.lockHash
        ? { kind: "lock-off", title: "إيقاف قفل التطبيق", body: "أدخل الرمز الحالي لإزالة القفل.", ok: "إيقاف" }
        : { kind: "lock-setup", title: "قفل التطبيق برمز", body: "يُحفظ الرمز مشفّراً عندك في المتصفح. إذا نسيته لا يوجد استرجاع إلا بمسح بيانات الموقع.", ok: "تفعيل" };
      render();
    });
    on("m-pdf", () => {
      if (!data.people.length) { ui.dialog = { kind: "info", title: "لا يوجد أشخاص بعد", ok: "تم" }; return render(); }
      ui.dialog = { kind: "pdfpick", title: "كشف حساب PDF لمين؟", ok: "إلغاء" };
      render();
    });
    all("[data-pdfpick]", el => { ui.dialog = null; statementPrint(person(el.dataset.pdfpick)); });
    const file = $("file");
    if (file) file.addEventListener("change", () => {
      const fl = file.files[0];
      if (!fl) return;
      fl.text().then(t => restoreFrom(t));
    });
    // dialog
    on("dlg-cancel", () => { ui.dialog = null; render(); });
    on("dlg-alt", () => {
      const dlg = ui.dialog;
      ui.dialog = null;
      if (dlg.kind === "stmt") {
        const text = L.statement(person(ui.pid), data.entries, iso(now()));
        if (navigator.share) navigator.share({ text }).catch(() => {}); else download("statement.txt", text, "text/plain");
        render();
      }
    });
    on("dlg-ok", () => confirmDialog());
  }

  function restoreFrom(text) {
    let ok = false;
    try { ok = Array.isArray(JSON.parse(text).people); } catch (e) { ok = false; }
    const parsed = ok ? L.decode(text) : null;
    if (!parsed) { ui.dialog = { kind: "info", title: "هذا الملف ليس نسخة احتياطية من دفتر", ok: "تم" }; return render(); }
    ui.dialog = { kind: "restore", parsed, title: "استرجاع نسخة احتياطية؟", body: "تحتوي النسخة على " + count(parsed.people.length, "شخص واحد", "أشخاص") + " و" + count(parsed.entries.length, "قيد واحد", "قيود") + ". وستستبدل بياناتك الحالية بها.", ok: "استرجاع", danger: true };
    render();
  }
  window.__restoreFrom = restoreFrom;

  function confirmDialog() {
    const d = ui.dialog;
    if (d.kind === "delperson") { data.entries = data.entries.filter(e => e.p !== ui.pid); data.people = data.people.filter(p => p.id !== ui.pid); save(); return go("home"); }
    if (d.kind === "rename") {
      const n = document.getElementById("dlg-input").value.trim();
      if (n) { person(ui.pid).name = n.slice(0, 60); save(); }
      ui.dialog = null; return render();
    }
    if (d.kind === "close") { data.entries = L.closeBalance(data.entries, ui.pid, d.cur, iso(now()), uid()); save(); ui.dialog = null; return render(); }
    if (d.kind === "restore") { data = d.parsed; save(); return go("home"); }
    if (d.kind === "stmt") { ui.dialog = null; statementPrint(person(ui.pid)); return; }
    if (d.kind === "pdfpick") { ui.dialog = null; return render(); }
    if (d.kind === "lock-setup") {
      const p1 = document.getElementById("lock-p1").value;
      const p2 = document.getElementById("lock-p2").value;
      const err = m => { document.getElementById("lock-dlg-err").textContent = m; };
      if (!L.validPin(p1)) return err("الرمز لازم يكون بين 4 و8 أرقام");
      if (p1 !== p2) return err("الرمزان غير متطابقين");
      settings.lockSalt = L.newSalt();
      settings.lockHash = hash(p1, settings.lockSalt);
      saveSettings();
      ui.dialog = null; return render();
    }
    if (d.kind === "lock-off") {
      const p1 = document.getElementById("lock-p1").value;
      if (hash(p1, settings.lockSalt) !== settings.lockHash) { document.getElementById("lock-dlg-err").textContent = "الرمز غير صحيح"; return; }
      settings.lockHash = ""; settings.lockSalt = "";
      saveSettings();
      ui.dialog = null; return render();
    }
    ui.dialog = null; render();
  }

  render();
})();

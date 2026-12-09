import test from "node:test";
import assert from "node:assert/strict";
import { JSDOM } from "jsdom";
import { readFileSync } from "node:fs";

const dir = new URL("../", import.meta.url);
const html = readFileSync(new URL("index.html", dir), "utf8").replace(/<script src="[^"]+"><\/script>/g, "");
const logicSrc = readFileSync(new URL("logic.js", dir), "utf8");
const appSrc = readFileSync(new URL("app.js", dir), "utf8");

function open(store = {}) {
  const dom = new JSDOM(html, { runScripts: "outside-only", url: "https://example.test/", pretendToBeVisual: true });
  const w = dom.window;
  w.DAFTAR_NOW = () => new Date(2026, 11, 1, 12).getTime();
  w.URL.createObjectURL = () => "blob:fake";
  w.URL.revokeObjectURL = () => {};
  for (const k of Object.keys(store)) w.localStorage.setItem(k, store[k]);
  w.scrollTo = () => {};
  w.eval(logicSrc);
  w.eval(appSrc);
  return w;
}
const $ = (w, id) => w.document.getElementById(id);
const click = (w, sel) => w.document.querySelector(sel).click();
function fill(w, id, v) { const el = $(w, id); el.value = v; el.dispatchEvent(new w.Event("input", { bubbles: true })); }
function submit(w) { $(w, "form").dispatchEvent(new w.Event("submit", { cancelable: true, bubbles: true })); }
function addEntry(w, name, dir, cur, amount, note = "") {
  $(w, "add").click();
  fill(w, "f-name", name);
  click(w, `[data-dir="${dir}"]`);
  click(w, `[data-c="${cur}"]`);
  fill(w, "f-amount", amount);
  fill(w, "f-note", note);
  submit(w);
}
const stored = w => JSON.parse(w.localStorage.getItem("daftar.v1"));

test("first open shows the empty state", () => {
  const w = open();
  assert.match($(w, "empty").textContent, /أول مبلغ/);
  assert.equal(w.document.title, "دفتر");
  assert.equal(w.document.documentElement.dir, "rtl");
});

test("adding an entry creates the person and saves it", () => {
  const w = open();
  addEntry(w, "سارة", 1, "usd", "120.5", "قرض");
  const s = stored(w);
  assert.equal(s.people[0].name, "سارة");
  assert.deepEqual([s.entries[0].a, s.entries[0].s, s.entries[0].c, s.entries[0].d, s.entries[0].n], [12050, 1, "usd", "2026-12-01", "قرض"]);
  assert.match($(w, "app").textContent, /لي عنده \$120.50/);
});

test("a missing amount shows a message and saves nothing; direction is preset", () => {
  const w = open();
  $(w, "add").click();
  assert.ok(w.document.querySelector('[data-dir="1"].on'));
  fill(w, "f-name", "سارة");
  submit(w);
  assert.match($(w, "err").textContent, /مبلغ/);
  assert.equal(w.localStorage.getItem("daftar.v1"), null);
  fill(w, "f-amount", "0");
  submit(w);
  assert.match($(w, "err").textContent, /مبلغ/);
  assert.equal(w.localStorage.getItem("daftar.v1"), null);
});

test("two currencies stay apart and the home totals show each", () => {
  const w = open();
  addEntry(w, "خالد", 1, "usd", "100");
  click(w, "#back");
  addEntry(w, "خالد", -1, "lbp", "1500000");
  assert.equal(stored(w).people.length, 1);
  click(w, "#back");
  assert.match(w.document.querySelector('[data-total="usd"]').textContent, /\$100/);
  assert.match(w.document.querySelector('[data-total="lbp"]').textContent, /1,500,000 ل.ل/);
});

test("closing a balance leaves one carry entry", () => {
  const w = open();
  addEntry(w, "رنا", 1, "usd", "50");
  click(w, "#add-owe");
  fill(w, "f-amount", "20");
  submit(w);
  click(w, '[data-close="usd"]');
  click(w, "#dlg-ok");
  const e = stored(w).entries;
  assert.equal(e.length, 1);
  assert.equal(e[0].a, 3000);
  assert.equal(e[0].n, "رصيد مُغلق");
});

test("deleting an entry is instant and offers undo", () => {
  const w = open();
  addEntry(w, "رنا", 1, "usd", "50");
  click(w, "[data-del]");
  assert.equal(stored(w).entries.length, 0);
  assert.ok($(w, "toast"));
  click(w, "#toast-undo");
  assert.equal(stored(w).entries.length, 1);
  assert.match(w.document.querySelector(".entry .top").textContent, /50/);
});

test("restore previews and replaces; a wrong file is refused", () => {
  const w = open();
  addEntry(w, "رنا", 1, "usd", "50");
  click(w, "#back");
  click(w, "#menu");
  w.__restoreFrom("not json");
  assert.match($(w, "dlg").textContent, /ليس نسخة احتياطية/);
  click(w, "#dlg-ok");
  w.__restoreFrom(JSON.stringify({ v: 1, people: [{ id: "a", name: "أحمد" }], entries: [{ id: "e", p: "a", c: "lbp", a: 5000, s: -1, d: "2026-01-02", n: "" }] }));
  assert.match($(w, "dlg").textContent, /شخص واحد/);
  click(w, "#dlg-ok");
  assert.deepEqual(stored(w).people.map(p => p.name), ["أحمد"]);
});

test("search filters the list", () => {
  const w = open();
  addEntry(w, "سارة", 1, "usd", "10", "قرض");
  click(w, "#back");
  addEntry(w, "خالد", 1, "usd", "10", "سلفة");
  click(w, "#back");
  fill(w, "search", "قرض");
  assert.deepEqual([...w.document.querySelectorAll("#list .name")].map(n => n.textContent), ["سارة"]);
});

test("amount shows thousands while typing and saves the plain number", () => {
  const w = open();
  $(w, "add").click();
  fill(w, "f-name", "سارة");
  click(w, '[data-dir="1"]');
  click(w, '[data-c="lbp"]');
  fill(w, "f-amount", "900000");
  assert.equal($(w, "f-amount").value, "900,000");
  fill(w, "f-amount", "1,000,000");
  assert.equal($(w, "f-amount").value, "1,000,000");
  submit(w);
  assert.equal(stored(w).entries[0].a, 1000000);
});

test("dollars keep their decimals while grouping", () => {
  const w = open();
  $(w, "add").click();
  fill(w, "f-name", "سارة");
  click(w, '[data-dir="1"]');
  fill(w, "f-amount", "1234.5");
  assert.equal($(w, "f-amount").value, "1,234.5");
  submit(w);
  assert.equal(stored(w).entries[0].a, 123450);
});

test("quick-add chips open the editor for that person", () => {
  const w = open();
  addEntry(w, "سارة", 1, "usd", "10");
  click(w, "#back");
  click(w, "[data-quick]");
  assert.equal($(w, "f-name").value, "سارة");
  assert.ok($(w, "f-name").readOnly);
  assert.ok(w.document.querySelector('[data-dir="1"].on'));
});

test("settle prefills the direction and amount from the balance", () => {
  const w = open();
  addEntry(w, "رنا", 1, "usd", "50");
  click(w, "#add-owe");
  fill(w, "f-amount", "20");
  submit(w);
  click(w, "#settle");
  assert.equal($(w, "f-amount").value, "30");
  assert.ok(w.document.querySelector('[data-dir="-1"].on'));
  submit(w);
  assert.match($(w, "app").textContent, /مسدّد ✓/);
});

test("the home backup line warns until a backup is saved", () => {
  const w = open();
  addEntry(w, "رنا", 1, "usd", "50");
  click(w, "#back");
  assert.match($(w, "backup-line").textContent, /لا توجد نسخة احتياطية بعد/);
  assert.ok($(w, "backup-line").classList.contains("stale"));
  click(w, "#menu");
  click(w, "#m-backup");
  click(w, "#back");
  assert.match($(w, "backup-line").textContent, /اليوم/);
  assert.ok(!$(w, "backup-line").classList.contains("stale"));
});

test("app lock: set a PIN, locked on next open, wrong PIN refused, right PIN opens", () => {
  const w = open();
  click(w, "#menu");
  click(w, "#m-lock");
  fill(w, "lock-p1", "4321");
  fill(w, "lock-p2", "4321");
  click(w, "#dlg-ok");
  const set = JSON.parse(w.localStorage.getItem("daftar.settings"));
  assert.ok(set.lockHash);
  const w2 = open({ "daftar.settings": w.localStorage.getItem("daftar.settings") });
  assert.ok($(w2, "lockform"));
  fill(w2, "lock-pin", "0000");
  $(w2, "lockform").dispatchEvent(new w2.Event("submit", { cancelable: true, bubbles: true }));
  assert.match($(w2, "lock-err").textContent, /غير صحيح/);
  fill(w2, "lock-pin", "4321");
  $(w2, "lockform").dispatchEvent(new w2.Event("submit", { cancelable: true, bubbles: true }));
  assert.ok(!$(w2, "lockform"));
  assert.match($(w2, "app").textContent, /دفتر/);
});

test("lock setup refuses a short PIN and a mismatch", () => {
  const w = open();
  click(w, "#menu");
  click(w, "#m-lock");
  fill(w, "lock-p1", "12");
  fill(w, "lock-p2", "12");
  click(w, "#dlg-ok");
  assert.match($(w, "lock-dlg-err").textContent, /4 و8/);
  fill(w, "lock-p1", "4321");
  fill(w, "lock-p2", "4322");
  click(w, "#dlg-ok");
  assert.match($(w, "lock-dlg-err").textContent, /غير متطابقين/);
  assert.ok(!JSON.parse(w.localStorage.getItem("daftar.settings") || "{}").lockHash);
});

test("the statement dialog offers PDF and text", () => {
  const w = open();
  addEntry(w, "رنا", 1, "usd", "50");
  click(w, "#share");
  assert.match($(w, "dlg").textContent, /كشف حساب رنا/);
  assert.match($(w, "dlg").textContent, /ملف PDF/);
  assert.match($(w, "dlg").textContent, /نص للمشاركة/);
});

test("a due time saves with the entry and shows on the row", () => {
  const w = open();
  $(w, "add").click();
  fill(w, "f-name", "سارة");
  fill(w, "f-amount", "10");
  fill(w, "f-due", "2026-12-20");
  fill(w, "f-due-tm", "18:30");
  submit(w);
  assert.equal(stored(w).entries[0].dueTm, "18:30");
  assert.match(w.document.querySelector(".entry .meta").textContent, /الاستحقاق: 2026-12-20 18:30/);
});

test("a due time without a date is refused", () => {
  const w = open();
  $(w, "add").click();
  fill(w, "f-name", "سارة");
  fill(w, "f-amount", "10");
  fill(w, "f-due-tm", "18:30");
  submit(w);
  assert.match($(w, "err").textContent, /اختر تاريخ الاستحقاق أولاً/);
  assert.equal(((stored(w) || {}).entries || []).length, 0);
});

test("a due date saves with the entry and shows on the row", () => {
  const w = open();
  $(w, "add").click();
  fill(w, "f-name", "سارة");
  fill(w, "f-amount", "10");
  fill(w, "f-due", "2026-12-20");
  submit(w);
  assert.equal(stored(w).entries[0].due, "2026-12-20");
  assert.match(w.document.querySelector(".entry .meta").textContent, /الاستحقاق: 2026-12-20/);
});

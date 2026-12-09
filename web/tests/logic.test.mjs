import test from "node:test";
import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { readFileSync } from "node:fs";

const require = createRequire(import.meta.url);
const L = require("../logic.js");
const V = JSON.parse(readFileSync(new URL("../../docs/vectors.json", import.meta.url), "utf8"));

test("carry note matches the contract", () => assert.equal(L.CARRY, V.carry));

for (const c of V.format) test(`format ${c.minor} ${c.cur}`, () => assert.equal(L.formatAmount(c.minor, c.cur), c.out));
for (const c of V.parse) test(`parse "${c.text}" ${c.cur}`, () => assert.equal(L.parseAmount(c.text, c.cur), c.out));

V.scenarios.forEach((s, i) => {
  test(`scenario ${i}: balances and totals`, () => {
    for (const p of s.people) for (const c of L.CURRENCIES) assert.equal(L.balance(s.entries, p.id, c), s.balances[p.id][c]);
    for (const c of L.CURRENCIES) assert.deepEqual(L.totals(s.entries, c), s.totals[c]);
  });
  test(`scenario ${i}: search, filter and sort`, () => {
    for (const [key, want] of Object.entries(s.orders)) {
      const [q, cur, sort] = key.split("|");
      assert.deepEqual(L.order(s.people, s.entries, q, cur, sort), want, key);
    }
  });
  test(`scenario ${i}: close balance`, () => {
    for (const c of s.closes) assert.deepEqual(L.closeBalance(s.entries, c.pid, c.cur, c.date, c.newId), c.result);
  });
  test(`scenario ${i}: statement rows with running balance`, () => {
    const pid = s.people.length ? s.people[0].id : "zz";
    for (const c of L.CURRENCIES) assert.deepEqual(L.statementRows(s.entries, pid, c), s.statement[c]);
  });
  test(`scenario ${i}: reminder text`, () => {
    const person = s.people.length ? s.people[0] : { id: "zz", name: "فاضي" };
    assert.equal(L.reminderText(person, s.entries), s.reminder);
  });
  test(`scenario ${i}: recent people`, () => assert.deepEqual(L.recentPeople(s.people, s.entries, 4), s.recent));
});

for (const c of V.age) test(`backup age ${c.days}`, () => assert.equal(L.backupAgeText(c.days), c.out));

test("validPin accepts 4-8 digits only", () => {
  for (const ok of ["1234", "123456", "12345678"]) assert.ok(L.validPin(ok), ok);
  for (const bad of ["", "123", "123456789", "12a4", "12 4", "١٢٣٤"]) assert.ok(!L.validPin(bad), bad);
});

test("decode drops entries with a bad due date and keeps good ones", () => {
  const raw = JSON.stringify({ v: 1, people: [{ id: "a", name: "سارة" }],
    entries: [{ id: "e1", p: "a", c: "usd", a: 500, s: 1, d: "2026-03-04", n: "", due: "2026-04-01" },
      { id: "e2", p: "a", c: "usd", a: 500, s: 1, d: "2026-03-04", n: "", due: "2026-13-40" }] });
  const d = L.decode(raw);
  assert.deepEqual(d.entries.map(e => e.id), ["e1"]);
  assert.equal(d.entries[0].due, "2026-04-01");
});

test("money puts the $ before and ل.ل after", () => {
  assert.equal(L.money(12345, "usd"), "$123.45");
  assert.equal(L.money(1500000, "lbp"), "1,500,000 ل.ل");
});

test("decode drops bad rows and keeps good ones", () => {
  const raw = JSON.stringify({ v: 1, people: [{ id: "a", name: "سارة" }, { id: "a", name: "dup" }, { name: "x" }],
    entries: [{ id: "e1", p: "a", c: "usd", a: 500, s: 1, d: "2026-03-04", n: "x" }, { id: "e2", p: "a", c: "eur", a: 5, s: 1, d: "2026-03-04" },
      { id: "e3", p: "zz", c: "usd", a: 5, s: 1, d: "2026-03-04" }, { id: "e4", p: "a", c: "usd", a: 5, s: 1, d: "2026-02-30" }, { id: "e5", p: "a", c: "usd", a: 0, s: 1, d: "2026-03-04" }] });
  const d = L.decode(raw);
  assert.equal(d.people.length, 1);
  assert.deepEqual(d.entries.map(e => e.id), ["e1"]);
  assert.equal(L.decode("not json"), null);
  assert.deepEqual(L.decode(""), { people: [], entries: [] });
});

test("encode then decode returns the same data", () => {
  const data = { people: [{ id: "a", name: "A" }], entries: [{ id: "e", p: "a", c: "lbp", a: 1500000, s: -1, d: "2026-12-01", n: "ملاحظة", due: "2026-12-15" }] };
  assert.deepEqual(L.decode(L.encode(data)), data);
});

test("statement shows each currency apart with its own balance", () => {
  const person = { id: "a", name: "أحمد" };
  const entries = [
    { id: "1", p: "a", c: "usd", a: 12000, s: 1, d: "2026-05-01", n: "قرض" },
    { id: "2", p: "a", c: "usd", a: 2000, s: -1, d: "2026-05-09", n: "" },
    { id: "3", p: "a", c: "lbp", a: 1500000, s: -1, d: "2026-05-02", n: "" },
  ];
  const t = L.statement(person, entries, "2026-12-01");
  assert.match(t, /الرصيد: لي عنده 100 \$/);
  assert.match(t, /الرصيد: له عندي 1,500,000 ل\.ل/);
});

test("csv escapes quotes and keeps Western digits", () => {
  const data = { people: [{ id: "a", name: 'A "B"' }], entries: [{ id: "e", p: "a", c: "usd", a: 150, s: 1, d: "2026-12-01", n: "x,y" }] };
  assert.match(L.csv(data), /"A ""B""",2026-12-01,usd,owed_to_me,1.50,"x,y"/);
});

test("validTime", () => {
  assert.ok(L.validTime("00:00")); assert.ok(L.validTime("23:59"));
  assert.ok(!L.validTime("24:00")); assert.ok(!L.validTime("9:30")); assert.ok(!L.validTime("")); assert.ok(!L.validTime(undefined));
});

test("a due time is kept only with a date and only when well formed", () => {
  const raw = JSON.stringify({ v: 1, people: [{ id: "a", name: "أحمد" }], entries: [
    { id: "1", p: "a", c: "usd", a: 100, s: 1, d: "2026-05-01", due: "2026-06-01", dueTm: "18:30" },
    { id: "2", p: "a", c: "usd", a: 100, s: 1, d: "2026-05-01", due: "2026-06-01", dueTm: "25:99" },
    { id: "3", p: "a", c: "usd", a: 100, s: 1, d: "2026-05-01", dueTm: "18:30" },
  ] });
  const d = L.decode(raw);
  assert.deepEqual(d.entries.map(e => e.dueTm || ""), ["18:30", "", ""]);
  assert.equal(L.statementRows(d.entries, "a", "usd")[0].dueTm, "18:30");
  // A file written before 1.20 has no dueTm and reads exactly as before.
  const old = L.decode(JSON.stringify({ v: 1, people: [{ id: "a", name: "أحمد" }], entries: [{ id: "1", p: "a", c: "usd", a: 100, s: 1, d: "2026-05-01", due: "2026-06-01" }] }));
  assert.equal(old.entries[0].dueTm || "", "");
  assert.equal(old.entries[0].due, "2026-06-01");
});

test("validDate", () => {
  assert.ok(L.validDate("2026-02-28")); assert.ok(L.validDate("2024-02-29"));
  assert.ok(!L.validDate("2026-02-29")); assert.ok(!L.validDate("26-1-1")); assert.ok(!L.validDate(""));
});

test("typing helpers match the Android rules", async () => {
  const L = (await import("../logic.js")).default;
  assert.equal(L.cleanTyping("100,000", "lbp"), "100000");
  assert.equal(L.cleanTyping("1.5", "lbp"), "15");
  assert.equal(L.cleanTyping("1.259", "usd"), "1.25");
  assert.equal(L.cleanTyping(".5", "usd"), "0.5");
  assert.equal(L.cleanTyping("007", "usd"), "7");
  assert.equal(L.groupTyping("1234567.89"), "1,234,567.89");
  assert.equal(L.groupTyping("1000."), "1,000.");
  assert.equal(L.groupTyping("900000"), "900,000");
});

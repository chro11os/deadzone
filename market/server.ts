// Dead Zone Market: local app for the shop, cases and your stats, outside the game.
// Reads and writes the mod's files in config/deadzone. Items go to deliveries.json, which the mod hands out on join.
// Buying is off while a world is open (world.lock): the game keeps your money in memory and would overwrite ours.
import { readFile, writeFile } from "./nbt.ts";
import { HOUR, MARKET_FEE, quote, history as priceHistory, index, events, addTrade, setTrades, allTrades, botTick } from "./econ.ts";
import { join } from "node:path";
import { existsSync, readFileSync, renameSync, unlinkSync } from "node:fs";

const INSTANCE = process.env.DZ_INSTANCE ?? join(process.env.APPDATA!, "ModrinthApp/profiles/Looter Shooter Remastered");
const DIR = join(INSTANCE, "config/deadzone");
const PORT = Number(process.env.DZ_PORT ?? 7370), URL = `http://localhost:${PORT}`;

// Odds per gun tier (uncommon, rare, epic, legendary). Shop prices are 150 / 400 / 900 / 2000,
// so a Field case pays back ~89% on average and a Spec ops case ~87%.
const CASES = [
  { id: "field", name: "Field case", price: 300, odds: [0.70, 0.24, 0.05, 0.01] },
  { id: "specops", name: "Spec ops case", price: 900, odds: [0, 0.50, 0.38, 0.12] },
];
const TIERS = ["uncommon", "rare", "epic", "legendary"];
/** Graph ranges: [hours, points]. */
const RANGES: Record<string, [number, number]> = { "1d": [24, 48], "7d": [168, 84], "30d": [720, 120] };

type Stack = { item: string; count: number; nbt?: string; id?: string }; // id: case drops, so they can be trashed
type Drop = { id: string; at: number; caseName: string; casePrice: number; name: string; tier: string; trashed?: boolean; soldFor?: number };
const TRASH_REFUND = 0.2; // of the case price
const HISTORY = join(DIR, "cases.json"), HISTORY_MAX = 200;
async function history(): Promise<Drop[]> {
  const f = Bun.file(HISTORY);
  return (await f.exists()) ? f.json() : [];
}
type Product = { id: string; name: string; price: number; tier: string; cat: string; items: Stack[] };

// ---- Trade flow (see econ.ts): the bots' and your trades, saved so prices carry over between sessions ----
const FLOW = join(DIR, "market.json");
let botHour = 0;
async function loadFlow() {
  const f = Bun.file(FLOW);
  const d = (await f.exists()) ? await f.json() : { last: Math.floor(Date.now() / HOUR) - 168, trades: [] } // first run: a week of bot history;
  botHour = d.last; setTrades(d.trades);
}
async function saveFlow() { await Bun.write(FLOW, JSON.stringify({ last: botHour, trades: allTrades() })); }
/** Catches the bots up to now. Call before reading any price. */
async function syncBots() {
  const end = botTick((await catalog()).filter(x => x.cat === "guns"), Date.now(), botHour);
  if (end !== botHour) { botHour = end; await saveFlow(); }
}
/** Your trade moves the price too: q > 0 buys, q < 0 sells or adds supply. */
async function playerTrade(name: string, q: number) { addTrade({ g: name, t: Date.now() / HOUR, q }); await saveFlow(); }

// ---- Shop catalog, from shop.json ----

const nice = (s: string) => s.replace(/_/g, " ").replace(/^./, c => c.toUpperCase());
function label(e: Stack & { name?: string }): string {
  if (e.name) return e.count > 1 ? `${e.name} x${e.count}` : e.name; // attachments and TaCZ gear carry their pack name
  const gun = e.nbt?.match(/GunId:"[^:"]*:([^"]+)"/)?.[1];
  if (gun) return gun.length <= 6 ? gun.toUpperCase().replace(/_/g, " ") : nice(gun);
  const ammo = e.nbt?.match(/AmmoId:"[^:"]*:([^"]+)"/)?.[1];
  if (ammo) return `${nice(ammo.replace(/_?ammo$/, ""))} ammo x${e.count}`;
  const name = nice(e.item.split(":")[1]);
  return e.count > 1 ? `${name} x${e.count}` : name;
}

async function catalog(): Promise<Product[]> {
  const shop = await Bun.file(join(DIR, "shop.json")).json();
  const out: Product[] = [];
  const add = (cat: string, tier: string, list: any[]) => list.forEach((e, i) =>
    out.push({ id: `${cat}.${tier}.${i}`, name: label(e), price: e.price, tier: e.tier ?? tier, cat, items: [{ item: e.item, count: e.count, ...(e.nbt && { nbt: e.nbt }) }] }));
  for (const t of TIERS) add("guns", t, shop.guns[t] ?? []);
  add("attachments", "", shop.attachments ?? []);
  add("ammoMeds", "", shop.ammoMeds ?? []);
  add("gear", "", shop.gear ?? []);
  add("armor", "", shop.armor ?? []);
  add("materials", "", shop.materials ?? []);
  (shop.kits ?? []).forEach((k: any, i: number) => out.push({ id: `kits..${i}`, name: k.name, price: k.price, tier: "", cat: "kits", items: k.items }));
  return out;
}

// ---- Profile files ----

function worldOpen(): boolean {
  const lock = join(DIR, "world.lock");
  if (!existsSync(lock)) return false;
  try { process.kill(Number(readFileSync(lock, "utf8")), 0); return true; }
  catch { return false; } // game crashed and left the lock behind
}

const num = (t: any) => (t ? Number(t.v) : 0);

async function profile() {
  const ranks = existsSync(join(DIR, "ranks.dat")) ? (await readFile(join(DIR, "ranks.dat"))).tag.v.data.v : {};
  const bank = existsSync(join(DIR, "bank.dat")) ? await readFile(join(DIR, "bank.dat")) : null;
  const rr = ranks.rr?.v ?? {};
  const key = Object.keys(rr)[0] ?? Object.keys(bank?.tag.v.data.v ?? {})[0]; // single-player: one entry
  const st = ranks.stats?.v?.[key]?.v ?? {};
  const stats: Record<string, number> = {};
  for (const k of ["kills", "headshots", "deaths", "raids", "extractions", "longestKill", "bosses", "medals", "peakRr", "seasonPeakRr"]) stats[k] = num(st[k]);
  let contracts: any[] = [];
  if (existsSync(join(DIR, "contracts.dat"))) {
    const c = (await readFile(join(DIR, "contracts.dat"))).tag.v.data.v[key]?.v;
    contracts = (c?.list?.v.items ?? []).map((x: any) => ({ type: x.v.type.v, target: x.v.target.v, progress: x.v.progress.v }));
  }
  let name = "You";
  try { name = JSON.parse(readFileSync(join(INSTANCE, "usercache.json"), "utf8")).find((u: any) => u.uuid === key)?.name ?? name; } catch {}
  return {
    key, bank, name,
    balance: num(bank?.tag.v.data.v[key]),
    rr: num(rr[key]),
    pending: num(ranks.pending?.v?.[key]),
    season: num(ranks.season),
    clan: st.clan?.v ?? "",
    history: (st.history?.v.items ?? []).map((h: any) => ({ season: h.v.season.v, peak: num(h.v.peakRr) })),
    stats, contracts,
  };
}

async function deliveries(): Promise<Stack[]> {
  const f = Bun.file(join(DIR, "deliveries.json"));
  return (await f.exists()) ? f.json() : [];
}

/**
 * Takes the money (a negative price pays out) and queues the items, or pulls the queued delivery `remove`.
 * Bank is written to a temp file and swapped in, so a crash can't half-write it.
 */
async function spend(price: number, items: Stack[], remove?: string): Promise<string | null> {
  if (worldOpen()) return "Leave your world first. The game would overwrite your balance.";
  const p = await profile();
  if (!p.bank || !p.key) return "No profile yet. Play a raid first.";
  if (p.balance < price) return "Not enough money.";
  let list = await deliveries();
  if (remove) {
    const before = list.length;
    list = list.filter(x => x.id !== remove);
    if (list.length === before) return "That one's already in your inventory, so it can't be trashed here.";
  }
  await Bun.write(join(DIR, "deliveries.json"), JSON.stringify([...list, ...items], null, 1));
  p.bank.tag.v.data.v[p.key] = { t: 4, v: BigInt(p.balance - price) };
  await writeFile(join(DIR, "bank.dat.tmp"), p.bank.name, p.bank.tag);
  renameSync(join(DIR, "bank.dat.tmp"), join(DIR, "bank.dat"));
  return null;
}

const pick = <T>(a: T[]) => a[crypto.getRandomValues(new Uint32Array(1))[0] % a.length];
const roll = () => crypto.getRandomValues(new Uint32Array(1))[0] / 2 ** 32;
function rollTier(odds: number[]) { let r = roll(); for (let i = 0; i < odds.length; i++) if ((r -= odds[i]) < 0) return i; return 0; }

// ---- HTTP ----

let lastSeen = Date.now();
const json = (o: any, status = 200) => new Response(JSON.stringify(o), { status, headers: { "content-type": "application/json" } });

function serve() {
  return Bun.serve({
    port: PORT,
    async fetch(req) {
      lastSeen = Date.now();
      const path = new globalThis.URL(req.url).pathname;
      if (path === "/") return new Response(Bun.file(join(import.meta.dir, "index.html")));
      if (path === "/icon.png") return new Response(Bun.file(join(import.meta.dir, "icon.png")));
      if (path === "/api/catalog") return json({ products: await catalog(), cases: CASES, tiers: TIERS });
      if (path === "/api/state") {
        await syncBots();
        const { bank, key, ...p } = await profile();
        const queued = await deliveries(), waiting = new Set(queued.map(x => x.id));
        const guns = (await catalog()).filter(x => x.cat === "guns"), quotes: Record<string, any> = {};
        for (const g of guns) quotes[g.id] = quote(g);
        const drops = (await history()).map(d => {
          const g = guns.find(x => x.name === d.name && x.tier === d.tier);
          return { ...d, status: d.soldFor ? "sold" : d.trashed ? "trashed" : waiting.has(d.id) ? "waiting" : "delivered",
            refund: Math.round(d.casePrice * TRASH_REFUND), sellFor: g ? Math.floor(quote(g).price * (1 - MARKET_FEE)) : 0 };
        });
        return json({ ...p, locked: worldOpen(), queued: queued.length, drops, quotes, news: events(Date.now() / HOUR, 5), fee: MARKET_FEE });
      }
      if (path === "/api/history") {
        await syncBots();
        const q = new globalThis.URL(req.url).searchParams, range = RANGES[q.get("range") ?? "7d"] ?? RANGES["7d"];
        const guns = (await catalog()).filter(x => x.cat === "guns");
        if (q.get("id") === "index") return json(index(guns, range[0], range[1]));
        const g = guns.find(x => x.id === q.get("id"));
        return g ? json(priceHistory(g, range[0], range[1])) : json({ error: "Unknown gun." }, 404);
      }
      if (req.method !== "POST") return new Response("not found", { status: 404 });
      const body: any = await req.json();
      await syncBots();
      if (path === "/api/buy") {
        const prod = (await catalog()).find(x => x.id === body.id);
        if (!prod) return json({ error: "That item is gone from the shop." }, 400);
        const gun = prod.cat === "guns", price = gun ? quote(prod).price : prod.price, id = crypto.randomUUID();
        // A gun bought here is a holding until a world delivers it: it can be sold back from the case history.
        const err = await spend(price, gun ? prod.items.map(x => ({ ...x, id })) : prod.items);
        if (err) return json({ error: err }, 400);
        if (gun) {
          await Bun.write(HISTORY, JSON.stringify([{ id, at: Date.now(), caseName: "Market buy", casePrice: price, name: prod.name, tier: prod.tier }, ...(await history())].slice(0, HISTORY_MAX)));
          await playerTrade(prod.name, 1);
        }
        return json({ ok: true, name: prod.name, price });
      }
      if (path === "/api/open") {
        const c = CASES.find(x => x.id === body.id);
        if (!c) return json({ error: "Unknown case." }, 400);
        const guns = (await catalog()).filter(x => x.cat === "guns");
        const byTier = TIERS.map(t => guns.filter(g => g.tier === t));
        const draw = () => { let t = rollTier(c.odds); while (!byTier[t].length) t--; return pick(byTier[t]); };
        const win = draw(), id = crypto.randomUUID();
        const err = await spend(c.price, win.items.map(s => ({ ...s, id })));
        if (err) return json({ error: err }, 400);
        const drop: Drop = { id, at: Date.now(), caseName: c.name, casePrice: c.price, name: win.name, tier: win.tier };
        await Bun.write(HISTORY, JSON.stringify([drop, ...(await history())].slice(0, HISTORY_MAX)));
        await playerTrade(win.name, -1); // a new gun on the market
        // The strip the client spins past: filler drawn with the same odds, the real drop at index 40.
        const reel = Array.from({ length: 48 }, () => draw()).map(g => ({ name: g.name, tier: g.tier }));
        reel[40] = { name: win.name, tier: win.tier };
        return json({ ok: true, reel, winAt: 40, win: { id, name: win.name, tier: win.tier, price: quote(win).price, refund: Math.round(c.price * TRASH_REFUND), sellFor: Math.floor(quote(win).price * (1 - MARKET_FEE)) } });
      }
      if (path === "/api/sell") {
        // Sell a waiting case drop on the market: current price minus the market fee.
        const all = await history(), d = all.find(x => x.id === body.id);
        if (!d || d.trashed || d.soldFor) return json({ error: "Already gone." }, 400);
        const g = (await catalog()).find(x => x.cat === "guns" && x.name === d.name && x.tier === d.tier);
        if (!g) return json({ error: "Nobody is buying that gun right now." }, 400);
        const amount = Math.floor(quote(g).price * (1 - MARKET_FEE));
        const err = await spend(-amount, [], d.id);
        if (err) return json({ error: err }, 400);
        d.soldFor = amount;
        await Bun.write(HISTORY, JSON.stringify(all));
        await playerTrade(d.name, -1);
        return json({ ok: true, amount });
      }
      if (path === "/api/trash") {
        const all = await history(), d = all.find(x => x.id === body.id);
        if (!d || d.trashed || d.soldFor) return json({ error: "Already gone." }, 400);
        const refund = Math.round(d.casePrice * TRASH_REFUND);
        const err = await spend(-refund, [], d.id);
        if (err) return json({ error: err }, 400);
        d.trashed = true;
        await Bun.write(HISTORY, JSON.stringify(all));
        return json({ ok: true, refund });
      }
      if (path === "/api/roulette") {
        // Red/black/green, CS:GO double style: 0 is green (14x), 1-7 red (2x), 8-14 black (2x).
        const bets = [body.bets?.red, body.bets?.black, body.bets?.green].map(x => x ?? 0);
        if (!bets.every(x => Number.isInteger(x) && x >= 0) || !bets.some(x => x > 0)) return json({ error: "Bad bet." }, 400);
        const total = bets[0] + bets[1] + bets[2];
        if ((await profile()).balance < total) return json({ error: "Not enough money." }, 400);
        const n = Math.floor(roll() * 15), win = n === 0 ? bets[2] * 14 : n <= 7 ? bets[0] * 2 : bets[1] * 2;
        const err = await spend(total - win, []);
        return err ? json({ error: err }, 400) : json({ ok: true, n, win, total });
      }
      return new Response("not found", { status: 404 });
    },
  });
}

const openWindow = () => Bun.spawn(["cmd", "/c", "start", "", "msedge", `--app=${URL}`, "--window-size=1180,760"]);

try {
  await loadFlow();
  serve();
  console.log(`Dead Zone Market on ${URL}`);
  // Close when the window has been gone a while (the page polls every few seconds).
  setInterval(() => { if (Date.now() - lastSeen > 30_000) process.exit(0); }, 5_000);
} catch {
  console.log("Already running, opening the window.");
}
if (!process.env.DZ_NO_WINDOW) openWindow();
if (existsSync(join(DIR, "bank.dat.tmp"))) unlinkSync(join(DIR, "bank.dat.tmp"));

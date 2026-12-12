// Gun market, CS:GO community market style. Every price is a pure function of (gun, time), so the history is the
// same every time you open the app and nothing has to be stored.
//  - Each gun has its own popularity (some legendaries are chase items worth 2-4x the shop price).
//  - Prices drift on several time scales (hours to weeks), legendaries swing harder.
//  - Every 9 days a case update hits one tier: a flood (drop rate up, prices crash and slowly recover)
//    or a pull (taken out of cases, collectors buy up).
//  - Floor of 50% of the shop price, so buying here and selling at the base shop (40%) never profits.

export const HOUR = 3_600_000;
export const MARKET_FEE = 0.15; // taken when you sell a drop on the market
const FLOOR = 0.5;
const SWING: Record<string, number> = { uncommon: 0.6, rare: 0.8, epic: 1, legendary: 1.3 };
const DAILY_VOLUME: Record<string, number> = { uncommon: 900, rare: 400, epic: 160, legendary: 45 };
const TIERS = ["uncommon", "rare", "epic", "legendary"];
const EVENT_EVERY = 216; // hours

export type Gun = { name: string; tier: string; price: number };

function hash(a: number, b: number): number {
  let h = Math.imul(a ^ 0x9e3779b9, 0x85ebca6b) ^ Math.imul(b + 0x632be5ab, 0xc2b2ae35);
  h = Math.imul(h ^ (h >>> 16), 0x7feb352d); h = Math.imul(h ^ (h >>> 15), 0x846ca68b);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}
const seedOf = (s: string) => { let h = 2166136261; for (const c of s) h = Math.imul(h ^ c.charCodeAt(0), 16777619); return h | 0; };

/** Smooth noise in [-1, 1]. */
function noise(seed: number, t: number) {
  const i = Math.floor(t), f = t - i, u = f * f * (3 - 2 * f);
  return (hash(seed, i) * (1 - u) + hash(seed, i + 1) * u) * 2 - 1;
}

export function popularity(g: Gun) {
  const s = seedOf(g.name), r = hash(s, 1);
  if (g.tier === "legendary" && r < 0.12) return 2 + hash(s, 2) * 2; // chase item
  return 0.7 + r * 0.8;
}

export type MarketEvent = { start: number; tier: string; mag: number; text: string };

function event(k: number): MarketEvent {
  const start = k * EVENT_EVERY + Math.floor(hash(k, 7) * 48);
  const tier = TIERS[Math.floor(hash(k, 8) * 4)], flood = k % 3 !== 0 /* two floods, then a pull */, size = 0.15 + hash(k, 10) * 0.2;
  const T = tier[0].toUpperCase() + tier.slice(1);
  return flood
    ? { start, tier, mag: -size, text: `Case update: ${T} guns drop more often. Prices falling.` }
    : { start, tier, mag: size * 0.8, text: `${T} guns pulled from cases. Collectors are buying.` };
}

/** Events that have started by `hour`, newest first. */
export function events(hour: number, count = 4): MarketEvent[] {
  const out: MarketEvent[] = [];
  for (let k = Math.floor(hour / EVENT_EVERY); out.length < count && k > 0; k--) { const e = event(k); if (e.start <= hour) out.push(e); }
  return out;
}

/** Multiplier from recent events: hits over about 6 hours, fades over about 5 days. */
function shock(tier: string, hour: number) {
  let f = 1;
  for (const e of events(hour, 3)) if (e.tier === tier) f *= 1 + e.mag * Math.min(1, (hour - e.start) / 6) * Math.exp(-(hour - e.start) / 120);
  return f;
}

// ---- Trade flow: your trades and the bots' ----
// Each trade pushes the gun's price by IMPACT (log) per unit, and the push fades with TAU hours.
// Bots trade a few times a day per gun and lean the way the price has been moving, so they pile onto your trades.
export type Trade = { g: string; t: number; q: number }; // t: epoch hours, q: units, + buy / - sell
const IMPACT = 0.03, TAU = 36, MAX_IMPACT = 0.4, BOT_P = 0.04, BOT_CATCHUP = 168;
let trades = new Map<string, Trade[]>();

export function addTrade(x: Trade) { const l = trades.get(x.g); l ? l.push(x) : trades.set(x.g, [x]); }
export function setTrades(list: Trade[]) { trades = new Map(); list.forEach(addTrade); }
/** Trades still worth keeping: older than 240h they weigh under 0.2%. */
export const allTrades = (now = Date.now()) => [...trades.values()].flat().filter(x => x.t > now / HOUR - 240);

function impact(name: string, hour: number) {
  let s = 0;
  for (const x of trades.get(name) ?? []) if (x.t <= hour) s += x.q * Math.exp(-(hour - x.t) / TAU);
  return Math.max(-MAX_IMPACT, Math.min(MAX_IMPACT, s * IMPACT));
}

/** Market price in whole dollars at a (fractional) epoch hour. */
export function priceAt(g: Gun, hour: number): number {
  const s = seedOf(g.name), v = SWING[g.tier] ?? 1;
  const own = noise(s, hour / 8) * 0.03 + noise(s + 1, hour / 48) * 0.08 * v + noise(s + 2, hour / 240) * 0.16 * v + noise(s + 3, hour / 900) * 0.22 * v;
  const all = noise(91, hour / 120) * 0.05 + noise(92, hour / 600) * 0.08;
  const raw = g.price * popularity(g) * Math.exp(own + all + impact(g.name, hour)) * shock(g.tier, hour), floor = g.price * FLOOR, k = floor * 0.15;
  // Soft floor: prices bend toward it instead of sitting flat on it. softplus stays above `floor`.
  return Math.round(floor + k * Math.log1p(Math.exp((raw - floor) / k)));
}

/** Plays the bots' trades for every hour since `last` (at most a week back). Returns the hour reached. */
export function botTick(guns: Gun[], now: number, last: number): number {
  const end = Math.floor(now / HOUR);
  for (let h = Math.max(last + 1, end - BOT_CATCHUP); h <= end; h++)
    for (const g of guns) {
      const s = seedOf(g.name);
      if (hash(s, h + 5000) >= BOT_P) continue;
      const mom = priceAt(g, h) / priceAt(g, h - 6) - 1;
      const buy = hash(s, h + 9000) < 0.5 + Math.max(-0.35, Math.min(0.35, mom * 3));
      const n = 1 + Math.floor(hash(s, h + 7000) * 3);
      addTrade({ g: g.name, t: h + hash(s, h + 8000), q: buy ? n : -n });
    }
  return end;
}

/** Sales in one hour: cheaper and more common guns trade more, and crashes bring a rush of sellers. */
export function volumeAt(g: Gun, hour: number): number {
  const h = Math.floor(hour), base = (DAILY_VOLUME[g.tier] ?? 100) / 24 / popularity(g);
  const rush = 1 + 3 * Math.abs(shock(g.tier, h) - 1);
  return Math.max(0, Math.round(base * rush * (0.6 + 0.8 * hash(seedOf(g.name), h))));
}

export function quote(g: Gun, now = Date.now()) {
  const h = now / HOUR, p = priceAt(g, h), day = priceAt(g, h - 24);
  let vol = 0;
  for (let i = 0; i < 24; i++) vol += volumeAt(g, h - i);
  return { price: p, change: (p - day) / day, volume: vol, listings: Math.round(vol * 0.35 + 3) };
}

/** Points for the graph: price at each bucket, sales summed over it. */
export function history(g: Gun, rangeHours: number, buckets: number, now = Date.now()) {
  const h = now / HOUR, step = rangeHours / buckets, out = [];
  for (let i = buckets - 1; i >= 0; i--) {
    const t = h - i * step;
    let v = 0;
    for (let k = 0; k < step; k++) v += volumeAt(g, t - k);
    out.push({ t: t * HOUR, price: priceAt(g, t), volume: Math.round(v) });
  }
  return out;
}

/** Market index: average price over each gun's normal price, 100 = normal. */
export function index(guns: Gun[], rangeHours: number, buckets: number, now = Date.now()) {
  const h = now / HOUR, step = rangeHours / buckets, out = [];
  for (let i = buckets - 1; i >= 0; i--) {
    const t = h - i * step;
    let sum = 0;
    for (const g of guns) sum += priceAt(g, t) / (g.price * popularity(g));
    out.push({ t: t * HOUR, price: Math.round((sum / guns.length) * 1000) / 10 });
  }
  return out;
}

// Self-check: bun econ.ts
if (import.meta.main) {
  const g: Gun = { name: "TEST", tier: "legendary", price: 2000 };
  const h = Date.now() / HOUR;
  console.assert(priceAt(g, h) === priceAt(g, h), "deterministic");
  let min = Infinity, max = 0;
  for (let i = 0; i < 24 * 365; i++) { const p = priceAt(g, h - i); min = Math.min(min, p); max = Math.max(max, p); }
  console.assert(min >= 1000, "floor holds");
  // Pumping a gun by buying it and selling it back must lose money (15% fee, price moves against you both ways).
  const t0 = Date.now() / HOUR;
  let cost = 0, got = 0;
  for (let i = 0; i < 20; i++) { cost += priceAt(g, t0); addTrade({ g: g.name, t: t0, q: 1 }); }
  for (let i = 0; i < 20; i++) { got += priceAt(g, t0) * (1 - MARKET_FEE); addTrade({ g: g.name, t: t0, q: -1 }); }
  console.assert(got < cost, "round trip loses", { cost, got });
  setTrades([]);
  setTrades([]); botTick([g], Date.now(), Math.floor(t0) - 100);
  console.assert(allTrades().length > 0 && allTrades().every(x => Math.abs(x.q) <= 3), "bots trade small");
  setTrades([]);
  console.log("legendary over a year: min", min, "max", max, "now", quote(g), "events", events(h).map(e => e.text));
}

// Builds the default shop list (src/main/resources/deadzone/shop_default.json) from the tier loot tables
// and the instance's TACZ gun packs. Run: bun tools/gen-shop.ts
// In game the shop reads config/deadzone/shop.json, copied from this default on first start; edit that one to tune prices.
import { readdirSync, existsSync, readFileSync } from "fs";
import { join } from "path";

const root = join(import.meta.dir, "..");
const tiers = join(root, "src/main/resources/data/deadzone/loot_tables/tiers");
const tacz = join(process.env.APPDATA!, "ModrinthApp/profiles/Looter Shooter Remastered/tacz");

const GUN_PRICE = { uncommon: 150, rare: 400, epic: 900, legendary: 2000 } as const;
const AMMO_PRICE = { uncommon: 15, rare: 25, epic: 40, legendary: 60 } as const; // per 30 rounds, by cheapest gun that uses it
type Tier = keyof typeof GUN_PRICE;
const ORDER: Tier[] = ["uncommon", "rare", "epic", "legendary"];

// GunId "ns:id" -> ammo id, via tacz/<pack>/data/<ns>/index/guns/<id>.json -> "data" -> data/<ns>/data/guns/<name>.json
function ammoFor(gunId: string): string | undefined {
  const [ns, id] = gunId.split(":");
  for (const pack of readdirSync(tacz)) {
    const index = join(tacz, pack, "data", ns, "index/guns", id + ".json");
    if (!existsSync(index)) continue;
    // these files have comments, so pull fields with a regex instead of JSON.parse
    const [dns, dname] = /"data"\s*:\s*"([^"]+)"/.exec(readFileSync(index, "utf8"))![1].split(":");
    for (const p2 of readdirSync(tacz)) {
      const data = join(tacz, p2, "data", dns, "data/guns", dname + ".json");
      if (existsSync(data)) return /"ammo"\s*:\s*"([^"]+)"/.exec(readFileSync(data, "utf8"))?.[1];
    }
  }
}

const guns: Record<string, object[]> = {};
const ammoTier = new Map<string, Tier>();
for (const tier of ORDER) {
  const table = JSON.parse(readFileSync(join(tiers, tier + ".json"), "utf8"));
  guns[tier] = [];
  for (const pool of table.pools) for (const e of pool.entries) {
    const nbt = e.functions?.find((f: any) => f.function === "minecraft:set_nbt")?.tag;
    if (e.name !== "tacz:modern_kinetic_gun" || !nbt) continue;
    guns[tier].push({ item: e.name, nbt, count: 1, price: GUN_PRICE[tier] });
    const ammo = ammoFor(/GunId:"([^"]+)"/.exec(nbt)![1]);
    if (ammo && !ammoTier.has(ammo)) ammoTier.set(ammo, tier);
  }
}

const item = (id: string, count: number, price: number) => ({ item: id, count, price });
const ammoMeds = [
  ...[...ammoTier].sort((a, b) => ORDER.indexOf(a[1]) - ORDER.indexOf(b[1]))
    .map(([ammo, tier]) => ({ item: "tacz:ammo", nbt: `{AmmoId:"${ammo}"}`, count: 30, price: AMMO_PRICE[tier] })),
  item("minecraft:enchanted_golden_apple", 1, 80),
];

// ---- Everything else TaCZ: every attachment and ammo type in the gun packs, plus TaCZ's own blocks and boxes ----
// Only the market app lists these (the in-game shop tabs hold 45 each); the in-game shop still buys them back.

// English names from every pack's lang file, for the market's labels.
const lang: Record<string, string> = {};
const packIds = (kind: string) => readdirSync(tacz).flatMap(pack => {
  const data = join(tacz, pack, "data");
  if (!existsSync(data)) return [];
  return readdirSync(data).flatMap(ns => {
    const dir = join(data, ns, "index", kind);
    return existsSync(dir) ? readdirSync(dir).filter(f => f.endsWith(".json")).map(f => ({ id: `${ns}:${f.slice(0, -5)}`, file: join(dir, f) })) : [];
  });
});
for (const pack of readdirSync(tacz)) {
  const assets = join(tacz, pack, "assets");
  if (existsSync(assets)) for (const ns of readdirSync(assets)) {
    const f = join(assets, ns, "lang/en_us.json");
    if (existsSync(f)) for (const [, k, v] of readFileSync(f, "utf8").matchAll(/"([^"]+)"\s*:\s*"((?:[^"\\]|\\.)*)"/g)) lang[k] = v.replace(/§./g, "");
  }
}
const nameOf = (file: string) => lang[/"name"\s*:\s*"([^"]+)"/.exec(readFileSync(file, "utf8"))?.[1] ?? ""];

// Attachment tier: the lowest loot tier it drops from (same as its rarity in game). Factory OEM parts aren't loot: uncommon.
const ATTACHMENT_PRICE = { uncommon: 60, rare: 100, epic: 250, legendary: 500 } as const;
const lootText = Object.fromEntries(ORDER.map(t => [t, readFileSync(join(tiers, t + ".json"), "utf8")]));
const lootTier = (key: string, id: string) => ORDER.find(t => lootText[t].includes(`${key}:\\"${id}\\"`));
const attachments = packIds("attachments")
  .map(({ id, file }) => ({ id, name: nameOf(file), tier: lootTier("AttachmentId", id) ?? "uncommon" as Tier }))
  .sort((a, b) => ORDER.indexOf(a.tier) - ORDER.indexOf(b.tier) || a.id.localeCompare(b.id))
  .map(a => ({ item: "tacz:attachment", nbt: `{AttachmentId:"${a.id}"}`, count: 1, price: ATTACHMENT_PRICE[a.tier], tier: a.tier, ...(a.name && { name: a.name }) }));

// Workbenches are one item per block size, told apart by BlockId. Ammo boxes by Level (0 iron, 1 gold, 2 diamond).
const gear = [
  // Ammo no gun's index points at, priced like rare ammo. Here and not in ammoMeds: that in-game tab is full at 45.
  ...packIds("ammo").filter(a => !ammoTier.has(a.id)).map(a => ({ item: "tacz:ammo", nbt: `{AmmoId:"${a.id}"}`, count: 30, price: AMMO_PRICE.rare })),
  ...packIds("blocks").map(({ id, file }) => ({
    item: /"id"\s*:\s*"([^"]+)"/.exec(readFileSync(file, "utf8"))![1], nbt: `{BlockId:"${id}"}`, count: 1,
    price: id.endsWith("gun_smith_table") || id.includes("elitebench") ? 300 : 250, name: nameOf(file) || undefined })),
  { item: "tacz:ammo_box", nbt: "{Level:0}", count: 1, price: 100, name: "Iron Ammo Box" },
  { item: "tacz:ammo_box", nbt: "{Level:1}", count: 1, price: 250, name: "Gold Ammo Box" },
  { item: "tacz:ammo_box", nbt: "{Level:2}", count: 1, price: 500, name: "Diamond Ammo Box" },
  { ...item("tacz:ammo_storage", 1, 150), name: "Iron Ammo Storage" },
  { ...item("tacz:ammo_storage_gold", 1, 300), name: "Gold Ammo Storage" },
  { ...item("tacz:ammo_storage_diamond", 1, 600), name: "Diamond Ammo Storage" },
  { ...item("tacz:gun_display_case", 1, 150), name: "Gun Display Case" },
  { ...item("tacz:gun_pegboard", 1, 40), name: "Pegboard" },
  { ...item("tacz:glow_gun_pegboard", 1, 60), name: "Glow Pegboard" },
  { ...item("tacz:target", 1, 50), name: "Humanoid Target" },
  { ...item("tacz:target_minecart", 1, 80), name: "Minecart with Target" },
  { ...item("tacz:statue", 1, 50), name: "Stone Statue" },
];

// Same tiers as armorTierOverrides in deadzone-common.toml
const armor = [
  ["sunglasses", 60], ["fbi_jacket", 60],
  ["fbi_green_trousers", 120], ["fbi_blue_trousers", 120], ["shoes", 120],
  ["fbi_helmet", 250], ["fbi_bulletproof_vest", 250],
  ["swat_helmet", 500], ["swat_bulletproof_vest", 500], ["swat_trousers", 500],
].map(([id, price]) => item("fbi_swat_armors:" + id, 1, price as number));
// Immersive Armors sets, cheapest tier first. Wooden and slime are left out: the tab holds 45 items.
const IA_SET_PRICE = [["robe", 60], ["bone", 120], ["warrior", 120], ["prismarine", 250], ["steampunk", 250],
  ["heavy", 500], ["divine", 500], ["wither", 900]] as const;
for (const [set, price] of IA_SET_PRICE)
  for (const piece of ["helmet", "chestplate", "leggings", "boots"])
    armor.push(item(`immersive_armors:${set}_${piece}`, 1, price));

const materials = ([
  ["iron_ingot", 4, 20], ["gold_ingot", 2, 30], ["copper_ingot", 8, 15], ["gunpowder", 4, 20], ["redstone", 8, 20],
  ["lapis_lazuli", 8, 20], ["coal", 8, 10], ["quartz", 4, 20], ["amethyst_shard", 4, 25], ["diamond", 1, 120],
  ["blaze_rod", 1, 60], ["oak_log", 8, 15], ["glass", 8, 15], ["leather", 4, 20], ["string", 8, 15], ["paper", 8, 10],
  ["glistering_melon_slice", 1, 30], ["red_dye", 4, 10],
] as const).map(([id, n, p]) => item("minecraft:" + id, n, p));
materials.push(item("deadzone:flashlight", 1, 40)); // ammo/meds tab is full at 45
// Tom's Simple Storage: a terminal searches every chest wired to it.
materials.push(item("toms_storage:ts.storage_terminal", 1, 150), item("toms_storage:ts.crafting_terminal", 1, 250),
  item("toms_storage:ts.inventory_connector", 1, 100), item("toms_storage:ts.inventory_cable", 16, 40),
  item("toms_storage:ts.wireless_terminal", 1, 400));

// Kits: one click buys a whole loadout. Priced at 90% of the parts (the silencer isn't sold alone; counted as $200).
const kit = (name: string, items: { item: string; nbt?: string; count: number }[], partsPrice: number) =>
  ({ name, price: Math.round(partsPrice * 0.9 / 50) * 50, items });
const kits = [
  kit("AN-94 kit", [
    { item: "tacz:modern_kinetic_gun", count: 1,
      nbt: `{GunId:"elitex:an94",GunFireMode:"AUTO",GunCurrentAmmoCount:30,AttachmentMUZZLE:{id:"tacz:attachment",Count:1b,tag:{AttachmentId:"tacz:muzzle_silencer_knight_qd"}}}` },
    { item: "tacz:ammo", nbt: `{AmmoId:"tacz:556x45"}`, count: 150 },
    ...["swat_helmet", "swat_bulletproof_vest", "swat_trousers", "shoes"].map(id => ({ item: "fbi_swat_armors:" + id, count: 1 })),
  ], 900 + 200 + 5 * 25 + 3 * 500 + 120),
];

const shop = { sellRatio: 0.4, cashValue: 10, guns, ammoMeds, armor, materials, kits, attachments, gear };
await Bun.write(join(root, "src/main/resources/deadzone/shop_default.json"), JSON.stringify(shop, null, 2) + "\n");
console.log(Object.fromEntries(ORDER.map(t => [t, guns[t].length])), "ammo types:", ammoTier.size, "armor:", armor.length, "materials:", materials.length,
  "attachments:", attachments.length, "unnamed:", attachments.filter(a => !a.name).length, "gear:", gear.length);

// Minimal NBT codec for the mod's gzipped .dat files (bank.dat, ranks.dat). Round-trips every tag type.
// ponytail: strings use plain UTF-8, not Java's modified UTF-8; only differs for NUL and emoji, which these files never hold.

export type Tag = { t: number; v: any };
// t: 1 byte, 2 short, 3 int, 4 long (bigint), 5 float, 6 double, 7 byte[], 8 string, 9 list {et, items: Tag[]},
//    10 compound Record<string, Tag>, 11 int[], 12 long[]

export function read(buf: Uint8Array): { name: string; tag: Tag } {
  const d = new DataView(buf.buffer, buf.byteOffset, buf.byteLength);
  let p = 0;
  const str = () => { const n = d.getUint16(p); p += 2; const s = new TextDecoder().decode(buf.subarray(p, p + n)); p += n; return s; };
  const payload = (t: number): any => {
    switch (t) {
      case 1: return d.getInt8(p++);
      case 2: p += 2; return d.getInt16(p - 2);
      case 3: p += 4; return d.getInt32(p - 4);
      case 4: p += 8; return d.getBigInt64(p - 8);
      case 5: p += 4; return d.getFloat32(p - 4);
      case 6: p += 8; return d.getFloat64(p - 8);
      case 7: { const n = payload(3); const a = Array.from(buf.subarray(p, p + n), b => (b << 24) >> 24); p += n; return a; }
      case 8: return str();
      case 9: { const et = d.getInt8(p++), n = payload(3); const items: Tag[] = []; for (let i = 0; i < n; i++) items.push({ t: et, v: payload(et) }); return { et, items }; }
      case 10: { const o: Record<string, Tag> = {}; for (let ct; (ct = d.getInt8(p++)) !== 0;) { const k = str(); o[k] = { t: ct, v: payload(ct) }; } return o; }
      case 11: { const n = payload(3); const a = []; for (let i = 0; i < n; i++) a.push(payload(3)); return a; }
      case 12: { const n = payload(3); const a = []; for (let i = 0; i < n; i++) a.push(payload(4)); return a; }
    }
    throw new Error("bad NBT tag type " + t);
  };
  const t = d.getInt8(p++), name = str();
  return { name, tag: { t, v: payload(t) } };
}

export function write(name: string, tag: Tag): Uint8Array {
  const out: number[] = [];
  const num = (bytes: number, set: (v: DataView) => void) => { const b = new DataView(new ArrayBuffer(bytes)); set(b); out.push(...new Uint8Array(b.buffer)); };
  const str = (s: string) => { const b = new TextEncoder().encode(s); num(2, v => v.setUint16(0, b.length)); out.push(...b); };
  const payload = (t: number, v: any) => {
    switch (t) {
      case 1: return num(1, d => d.setInt8(0, v));
      case 2: return num(2, d => d.setInt16(0, v));
      case 3: return num(4, d => d.setInt32(0, v));
      case 4: return num(8, d => d.setBigInt64(0, BigInt(v)));
      case 5: return num(4, d => d.setFloat32(0, v));
      case 6: return num(8, d => d.setFloat64(0, v));
      case 7: payload(3, v.length); return v.forEach((b: number) => payload(1, b));
      case 8: return str(v);
      case 9: num(1, d => d.setInt8(0, v.items.length ? v.et : 0)); payload(3, v.items.length); return v.items.forEach((i: Tag) => payload(v.et, i.v));
      case 10: for (const [k, c] of Object.entries(v as Record<string, Tag>)) { num(1, d => d.setInt8(0, c.t)); str(k); payload(c.t, c.v); } return out.push(0);
      case 11: payload(3, v.length); return v.forEach((i: number) => payload(3, i));
      case 12: payload(3, v.length); return v.forEach((i: bigint) => payload(4, i));
    }
    throw new Error("bad NBT tag type " + t);
  };
  num(1, d => d.setInt8(0, tag.t)); str(name); payload(tag.t, tag.v);
  return new Uint8Array(out);
}

export const readFile = async (path: string) => read(Bun.gunzipSync(new Uint8Array(await Bun.file(path).arrayBuffer())));
export const writeFile = (path: string, name: string, tag: Tag) => Bun.write(path, Bun.gzipSync(write(name, tag)));

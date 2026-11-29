import { GrItem, GrCounter } from "@/models/grItem";
import { connectToDB } from "@/utils/database";

// Keeps the bilty (GR generator) data the same on the PC and the phone app.
// Body: { key, biz: "llp" | "mbt", since, push: [{ type, id, d, del }] }
//  - push: items changed on this device (d = JSON text of the item)
//  - since: the last change number this device has already received
// Answer: { ok, items: [{ type, id, d, del, seq }], seq, more }
// The key must match the MBT_SYNC_KEY environment variable on Vercel.

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
};
const json = (obj, status = 200) =>
  new Response(JSON.stringify(obj), { status, headers: { ...CORS, "Content-Type": "application/json" } });

const BIZ = new Set(["llp", "mbt"]);
const TYPES = new Set(["gr", "reg", "party", "learned", "meta"]);
const PULL_LIMIT = 150;
const MAX_PUSH = 300;

const stamp = () =>
  new Date()
    .toLocaleString("en-GB", { timeZone: "Asia/Kolkata", day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", hour12: false })
    .replace(/\//g, "-")
    .replace(",", "");

export const dynamic = "force-dynamic";
export const OPTIONS = async () => new Response(null, { status: 204, headers: CORS });

export const POST = async (request) => {
  let body;
  try {
    body = JSON.parse(await request.text());
  } catch (e) {
    return json({ ok: false, error: "bad data" }, 400);
  }
  const secret = process.env.MBT_SYNC_KEY;
  if (!secret) return json({ ok: false, error: "MBT_SYNC_KEY is not set on the server" }, 500);
  if (!body || body.key !== secret) return json({ ok: false, error: "bad key" }, 401);
  const biz = String(body.biz || "");
  if (!BIZ.has(biz)) return json({ ok: false, error: "bad business" }, 400);

  const push = (Array.isArray(body.push) ? body.push : [])
    .filter((it) => it && TYPES.has(it.type) && String(it.id || "").trim())
    .slice(0, MAX_PUSH);
  const since = Math.max(0, Number(body.since) || 0);

  try {
    await connectToDB();
    let saved = 0;
    if (push.length) {
      // reserve one change number per item, in order
      const c = await GrCounter.findOneAndUpdate({ _id: "grdata" }, { $inc: { seq: push.length } }, { upsert: true, new: true });
      let seq = c.seq - push.length;
      const now = stamp();
      const ops = push.map((it) => {
        seq += 1;
        const del = !!it.del;
        return {
          updateOne: {
            filter: { biz, type: it.type, id: String(it.id).trim() },
            update: { $set: { d: del ? "" : String(it.d ?? ""), del, seq, upd: now } },
            upsert: true,
          },
        };
      });
      await GrItem.bulkWrite(ops, { ordered: true });
      saved = ops.length;
    }
    const docs = await GrItem.find({ biz, seq: { $gt: since } }).sort({ seq: 1 }).limit(PULL_LIMIT).lean();
    const items = docs.map((x) => ({ type: x.type, id: x.id, d: x.d, del: x.del, seq: x.seq }));
    const last = items.length ? items[items.length - 1].seq : since;
    return json({ ok: true, saved, items, seq: last, more: items.length === PULL_LIMIT });
  } catch (error) {
    return json({ ok: false, error: "database error" }, 500);
  }
};

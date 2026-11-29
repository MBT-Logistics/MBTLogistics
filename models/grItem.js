import { Schema, model, models } from "mongoose";

// One saved piece of bilty data (a GR, a register row, a party, …) shared
// between the PC and the phone app. `d` is the item as JSON text; `del`
// marks an item deleted on one device so the others delete it too.
const GrItemSchema = new Schema({
  biz: { type: String, required: true }, // "llp" or "mbt"
  type: { type: String, required: true }, // gr | reg | party | learned | meta
  id: { type: String, required: true },
  d: { type: String, default: "" },
  del: { type: Boolean, default: false },
  seq: { type: Number, required: true },
  upd: { type: String, default: "" },
});
GrItemSchema.index({ biz: 1, type: 1, id: 1 }, { unique: true });
GrItemSchema.index({ biz: 1, seq: 1 });

const CounterSchema = new Schema({ _id: String, seq: { type: Number, default: 0 } });

export const GrItem = models.GrItem || model("GrItem", GrItemSchema);
export const GrCounter = models.GrCounter || model("GrCounter", CounterSchema);

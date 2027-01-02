"""Rewrite ItemShuffle.buildPack (the first draft was wrong) and add the source loader."""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()
start = s.index("  /** Copies the models of `ids` from the index into one pack")
end = s.index("  private static int align32(int value) {")
new = '''  /** Copies the models of `ids` into one pack: this room's own blobs where it has the id, the smallest variant
   *  elsewhere. All BIN blobs first, then all TPL blobs, each 32-byte aligned (GX data needs it). */
  private static byte[] buildPack(byte[] own, Arc arc, int ownEntry, int[] ids, Map<Integer, Model> index,
      Sources sources) throws IOException {
    int count = ids.length;
    Model[] ownModels = ownEntry < 0 ? null : models(own, arc, ownEntry);
    int[] ownIds = ownEntry < 0 ? new int[0] : ownIds(own, arc, ownEntry);
    byte[][] bins = new byte[count][];
    byte[][] tpls = new byte[count][];
    for (int i = 0; i < count; i++) {
      int seen = ownIndex(ownIds, ids[i]);
      if (ownModels != null && seen >= 0 && seen < ownModels.length) {
        Model model = ownModels[seen];
        bins[i] = Arrays.copyOfRange(own, model.binAt, model.binAt + model.binLen);
        tpls[i] = Arrays.copyOfRange(own, model.tplAt, model.tplAt + model.tplLen);
        continue;
      }
      Model model = index.get(ids[i]);
      if (model == null || model.file == null) {
        throw new IOException("no model for item 0x" + Integer.toHexString(ids[i]));
      }
      byte[] from = load(sources, model.file);
      bins[i] = Arrays.copyOfRange(from, model.binAt, model.binAt + model.binLen);
      tpls[i] = Arrays.copyOfRange(from, model.tplAt, model.tplAt + model.tplLen);
    }
    int ofsId = 0x10;
    int ofsBin = ofsId + 4 + count * ITM_ID;
    int ofsTpl = ofsBin + 4 + count * 4;
    int dataAt = align32(ofsTpl + 4 + count * 4);
    int at = dataAt;
    int[] binRel = new int[count];
    int[] tplRel = new int[count];
    for (int i = 0; i < count; i++) {
      at = align32(at);
      binRel[i] = at - ofsBin;
      at += bins[i].length;
    }
    for (int i = 0; i < count; i++) {
      at = align32(at);
      tplRel[i] = at - ofsTpl;
      at += tpls[i].length;
    }
    byte[] pack = new byte[align32(at)];
    put32(pack, 0, 0);
    put32(pack, 4, ofsId);
    put32(pack, 8, ofsBin);
    put32(pack, 12, ofsTpl);
    put32(pack, ofsId, count);
    put32(pack, ofsBin, count);
    put32(pack, ofsTpl, count);
    for (int i = 0; i < count; i++) {
      put16(pack, ofsId + 4 + i * ITM_ID, ids[i]);
      put32(pack, ofsBin + 4 + i * 4, binRel[i]);
      put32(pack, ofsTpl + 4 + i * 4, tplRel[i]);
    }
    int pos = dataAt;
    for (int i = 0; i < count; i++) {
      pos = align32(pos);
      System.arraycopy(bins[i], 0, pack, pos, bins[i].length);
      pos += bins[i].length;
    }
    for (int i = 0; i < count; i++) {
      pos = align32(pos);
      System.arraycopy(tpls[i], 0, pack, pos, tpls[i].length);
      pos += tpls[i].length;
    }
    return pack;
  }

  /** A sidecar's bytes, kept for the last three files read: the models of other rooms come from there. */
  private static byte[] load(Sources sources, File file) throws IOException {
    byte[] cached = sources.get(file);
    if (cached == null) {
      cached = readAll(file);
      sources.put(file, cached);
    }
    return cached;
  }

'''
p.write_text(s[:start] + new + s[end:])
print("buildPack rewritten and load() added")

"""buildPack must drop unresolvable ids instead of leaving holes (the skip added before left nulls)."""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()
start = s.index("  /** Copies the models of `ids` into one pack")
end = s.index("  /** A sidecar's bytes, kept for the last three files read")
new = '''  /** Copies the models of every id it can resolve into one pack: this room's own blobs where it has the id, the
   *  smallest variant elsewhere. An id nothing can supply is dropped (the room keeps its original pack for it).
   *  All BIN blobs first, then all TPL blobs, each 32-byte aligned (GX data needs it). Null when nothing resolves. */
  private static byte[] buildPack(byte[] own, Arc arc, int ownEntry, int[] ids, Map<Integer, Model> index,
      Sources sources) throws IOException {
    Model[] ownModels = ownEntry < 0 ? null : models(own, arc, ownEntry);
    int[] ownIds = ownEntry < 0 ? new int[0] : ownIds(own, arc, ownEntry);
    List<Integer> kept = new ArrayList<>();
    List<byte[]> bins = new ArrayList<>();
    List<byte[]> tpls = new ArrayList<>();
    for (int id : ids) {
      byte[] bin = null;
      byte[] tpl = null;
      int seen = ownIndex(ownIds, id);
      if (ownModels != null && seen >= 0 && seen < ownModels.length) {
        Model model = ownModels[seen];
        bin = Arrays.copyOfRange(own, model.binAt, model.binAt + model.binLen);
        tpl = Arrays.copyOfRange(own, model.tplAt, model.tplAt + model.tplLen);
      } else {
        Model model = index.get(id);
        if (model != null && model.file != null) {
          byte[] from = load(sources, model.file);
          bin = Arrays.copyOfRange(from, model.binAt, model.binAt + model.binLen);
          tpl = Arrays.copyOfRange(from, model.tplAt, model.tplAt + model.tplLen);
        }
      }
      if (bin == null || tpl == null) continue;   // nothing can show it: leave this id out
      kept.add(id);
      bins.add(bin);
      tpls.add(tpl);
    }
    int count = kept.size();
    if (count == 0) return null;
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
      at += bins.get(i).length;
    }
    for (int i = 0; i < count; i++) {
      at = align32(at);
      tplRel[i] = at - ofsTpl;
      at += tpls.get(i).length;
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
      put16(pack, ofsId + 4 + i * ITM_ID, kept.get(i));
      put32(pack, ofsBin + 4 + i * 4, binRel[i]);
      put32(pack, ofsTpl + 4 + i * 4, tplRel[i]);
    }
    int pos = dataAt;
    for (int i = 0; i < count; i++) {
      pos = align32(pos);
      System.arraycopy(bins.get(i), 0, pack, pos, bins.get(i).length);
      pos += bins.get(i).length;
    }
    for (int i = 0; i < count; i++) {
      pos = align32(pos);
      System.arraycopy(tpls.get(i), 0, pack, pos, tpls.get(i).length);
      pos += tpls.get(i).length;
    }
    return pack;
  }

'''
p.write_text(s[:start] + new + s[end:])
print("buildPack rewritten without holes")

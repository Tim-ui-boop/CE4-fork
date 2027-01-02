"""Exact model blob spans: a blob ends where the NEXT blob starts, whichever table it is in.

The old code ended the last BIN blob at the end of the whole ITM block, which is where the
TPL blobs start: the copied "model" then carried the pack's whole texture half. The port's
convertBin converts a model up to its next section, so those extra bytes were converted as
part of the model and the model's own pointer fields ended up in the wrong place - that is
the cModel::modelInit crash when the farm room set its first item up.
"""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

old = """    Model[] result = new Model[count];
    for (int i = 0; i < count; i++) {
      Model model = new Model();
      model.binAt = bins[i];
      model.binLen = clampSpan(bins[i], i + 1 < count ? bins[i + 1] : blockEnd, blockEnd);
      model.tplAt = tpls[i];
      model.tplLen = clampSpan(tpls[i], i + 1 < count ? tpls[i + 1] : blockEnd, blockEnd);
      result[i] = model;
    }
    return result;"""
new = """    // a blob ends at the next blob of EITHER table, else at the block's end: BIN and TPL data share the block,
    // so "next BIN" is not the end of the last BIN (the TPL half follows it)
    int[] starts = new int[count * 2];
    for (int i = 0; i < count; i++) {
      starts[i] = bins[i];
      starts[count + i] = tpls[i];
    }
    Arrays.sort(starts);
    Model[] result = new Model[count];
    for (int i = 0; i < count; i++) {
      Model model = new Model();
      model.binAt = bins[i];
      model.binLen = clampSpan(bins[i], nextStart(starts, bins[i], blockEnd), blockEnd);
      model.tplAt = tpls[i];
      model.tplLen = clampSpan(tpls[i], nextStart(starts, tpls[i], blockEnd), blockEnd);
      result[i] = model;
    }
    return result;"""
assert old in s
s = s.replace(old, new)

old = """  /** A blob's length: up to the next blob or the end of the block, never past it. */"""
new = """  /** The first blob start above `at` (that blob's end), or `end` when it is the last one. */
  private static int nextStart(int[] starts, int at, int end) {
    for (int start : starts) {
      if (start > at) return start;
    }
    return end;
  }

  /** A blob's length: up to the next blob or the end of the block, never past it. */"""
assert old in s
s = s.replace(old, new)

p.write_text(s)
print("exact spans:", "nextStart(starts" in s)

"""Header of the log: what the seed contains, and proof that no id was lost."""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

old = """    List<Slot> movable = new ArrayList<>();"""
new = """    StringBuilder contents = new StringBuilder();
    java.util.Map<Integer, Integer> counts = new java.util.HashMap<>();
    for (Slot slot : slots) counts.merge(slot.id, 1, Integer::sum);
    Integer[] keys = counts.keySet().toArray(new Integer[0]);
    Arrays.sort(keys);
    for (Integer id : keys) contents.append(itemLabel(id)).append(" x").append(counts.get(id)).append(", ");
    List<Slot> movable = new ArrayList<>();"""
assert old in s
s = s.replace(old, new)

old = """    int[] dealt = movable.stream().mapToInt(s -> s.id).toArray();
    long[] state = {seed};"""
new = """    int[] dealt = movable.stream().mapToInt(s -> s.id).toArray();
    int[] original = dealt.clone();
    long[] state = {seed};"""
assert old in s
s = s.replace(old, new)

old = """    Map<String, Integer> changed = new HashMap<>();
    for (int i = 0; i < movable.size(); i++) {"""
new = """    // swaps cannot change the multiset, but a seed that loses an id is a softlock - so check it
    int[] checkA = original.clone();
    int[] checkB = dealt.clone();
    Arrays.sort(checkA);
    Arrays.sort(checkB);
    boolean keptIds = Arrays.equals(checkA, checkB);
    Map<String, Integer> changed = new HashMap<>();
    for (int i = 0; i < movable.size(); i++) {"""
assert old in s
s = s.replace(old, new)

old = """    String head = "RE4 offline randomizer - item shuffle\\nseed " + seed + "   fingerprint " + fingerprint
        + "\\n" + rooms + " rooms, " + changedAreas + " item areas changed of " + areas
        + ", models merged: " + (MERGE_MODELS ? "yes" : "no") + "\\n"
        + "  record  placement   position                 was -> now\\n";"""
new = """    String head = "RE4 offline randomizer - item shuffle\\nseed " + seed + "   fingerprint " + fingerprint
        + "\\n" + rooms + " rooms, " + changedAreas + " item areas changed of " + areas
        + ", models merged: " + (MERGE_MODELS ? "yes" : "no") + "\\n"
        + "every id kept: " + (keptIds ? "yes" : "NO - TELL THE DEVELOPER") + "   swaps tried: " + swaps + "\\n"
        + "the seed holds: " + contents.toString().trim() + "\\n"
        + "  record  placement   position                 was -> now\\n";"""
assert old in s
s = s.replace(old, new)

p.write_text(s)
print("header extended; braces:", s.count("{") - s.count("}"), "parens:", s.count("(") - s.count(")"))

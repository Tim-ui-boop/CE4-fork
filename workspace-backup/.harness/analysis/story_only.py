"""Shuffle only the story's stages, and report ids the pack could not supply.

- St4 is the extra games (Mercenaries / Ada's assignment): its rooms carry items the story
  can never show (0x0C, the Mercenaries hourglass) and must stay out of the deal.
- Every id that has no model anywhere is logged per room, so an invisible pick-up (a crate that
  seems empty) is visible in the log instead of guessed at.
"""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

old = """  private static List<File> sidecars(File root) {
    List<File> files = new ArrayList<>();
    for (String stage : new String[] {"st1", "st2", "st3", "st4"}) {"""
new = """  /** The story's stages. St4 is the extra games (Mercenaries, Ada's assignment): its rooms hold items the story
   *  never shows (0x0C, the Mercenaries time hourglass) and are left out of the deal and of the model index. */
  private static final String[] STORY = {"st1", "st2", "st3"};

  private static List<File> sidecars(File root) {
    List<File> files = new ArrayList<>();
    for (String stage : STORY) {"""
assert old in s
s = s.replace(old, new)

old = """  static String restore(File root) {
    File folder = new File(root, "randomizer");
    int files = 0;
    for (File file : sidecars(root)) {
      if (file.delete()) files++;
    }
    for (String stage : new String[] {"st1", "st2", "st3", "st4"}) {"""
new = """  static String restore(File root) {
    File folder = new File(root, "randomizer");
    int files = 0;
    List<File> all = new ArrayList<>();
    for (String stage : new String[] {"st1", "st2", "st3", "st4"}) {
      File[] found = new File(folder, stage).listFiles();
      if (found == null) continue;
      for (File file : found) if (file.getName().endsWith(".das.raw")) all.add(file);
    }
    for (File file : all) {
      if (file.delete()) files++;
    }
    for (String stage : new String[] {"st1", "st2", "st3", "st4"}) {"""
assert old in s
s = s.replace(old, new)

old = """          // the room's own pack already carries it, or nothing on the discs can supply its model: leave it alone
          if (ownIndex(ownAll, want) >= 0 || !index.containsKey(want) || ownIndex(needed, want) >= 0) continue;
          needed[neededCount++] = want;"""
new = """          // the room's own pack already carries it, or nothing on the discs can supply its model: leave it alone
          if (ownIndex(ownAll, want) >= 0 || ownIndex(needed, want) >= 0) continue;
          if (!index.containsKey(want)) {
            if (missing.isEmpty()) Log.i(TAG, file.getParentFile().getName() + "/" + file.getName()
                + ": no model on the discs for");
            if (missing.size() < 8) missing.add(String.format("0x%02x", want));
            continue;
          }
          needed[neededCount++] = want;"""
assert old in s
s = s.replace(old, new)

old = """        int[] needed = new int[count];
        int neededCount = 0;
        boolean touched = false;"""
new = """        int[] needed = new int[count];
        int neededCount = 0;
        boolean touched = false;
        List<String> missing = new ArrayList<>();   // ids the deal moved here that nothing can show"""
assert old in s
s = s.replace(old, new)

p.write_text(s)
print("story stages only, and missing models are logged")

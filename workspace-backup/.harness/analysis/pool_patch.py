"""ItemShuffle: the pool becomes every room item that is not a key, a file or a giant model.

The port's own cheat pool (cheats.cpp) is deliberately narrow. A full shuffle covers the weapons,
treasures, ammo, recovery and money that actually lie in the rooms, and only leaves out what a
softlock or the memory budget cannot survive.
"""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

old_head = s[s.index("  /** Leon's ammunition"):s.index("  private ItemShuffle() {")]
new_head = '''  /**
   * The ids a room slot may not deal freely, from src/game/item.cpp itemInfo's types and the survey of the discs:
   * type 7 is the default branch, the key / quest / misc class (the ids the port's own key gates read), type 9 the
   * weapon parts, type 10 the files (their models are megabytes). 0x1000.. are the game's own random drops.
   * Keys are dealt by a rule of their own (see the key rules); the rest of the room items move anywhere.
   */
  private static final int[] KEYS_AND_FILES = {0x0F, 0x1D, 0x1E, 0x1F, 0x39, 0x3A, 0x3B, 0x3C, 0x3D, 0x47,
      0x48, 0x49, 0x4A, 0x4B, 0x4C, 0x4D, 0x4E, 0x4F, 0x50, 0x69, 0x6E, 0x6F, 0x74, 0x7A, 0x7B, 0x80, 0x82,
      0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x8B, 0x8C, 0x8D, 0x92, 0xA3, 0xA4, 0xA5, 0xA6, 0xA7, 0xAE, 0xAF,
      0xB0, 0xB1, 0xB2, 0xB3, 0xB4, 0xB5, 0xB6, 0xB7, 0xC3, 0xC4, 0xC5, 0xF4, 0xF5, 0xF6, 0xF7, 0xF8, 0xF9,
      0xFA, 0xFB, 0x1000, 0x1001, 0x1002, 0x1003, 0x1004, 0x1005};
  /** No model bigger than this goes into a room: a merged pack has to stay small (a room's own is about 250 KB). */
  private static final int MODEL_CAP = 512 * 1024;

'''
s = s.replace(old_head, new_head)

old_pool = s[s.index("  /** The ids that may move: the port's cheat pool"):s.index("  private static boolean has(int[] list, int id) {")]
new_pool = '''  /** The ids that may move: every room item that is not a key, a file or a part, and that a room has a model for. */
  private static boolean inPool(int id, Map<Integer, Model> index) {
    if (has(KEYS_AND_FILES, id)) return false;
    Model model = index.get(id);
    return model != null && model.bytes() <= MODEL_CAP;
  }

'''
s = s.replace(old_pool, new_pool)
p.write_text(s)
print("pool replaced:", "KEYS_AND_FILES" in s, "TREASURE" not in s)

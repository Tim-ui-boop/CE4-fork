package com.ast.re4decomp;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Builds the experimental per-room enemy sound plan from the imported disc's real bank sizes. */
final class EnemySoundPlanner {
  static final int VANILLA = 0, MUTE = 1, ALLOW = 2;
  private static final int TABLE = 0x400, RECORD = 32;
  private static final long MRAM_LIMIT = 0x10000L;
  private static final long ARAM_LIMIT = 0x700000L - 0x1F4100L;

  private final File discFiles;
  private final File secondDiscFiles;
  private final Map<Integer, Bank> banks = new LinkedHashMap<>();
  private final Map<Integer, Bank> music = new LinkedHashMap<>();
  private byte[] bgmTable;
  private byte[] bgmHeader;

  EnemySoundPlanner(File discFiles) {
    this.discFiles = discFiles;
    File parent = discFiles.getParentFile();
    File root = parent != null ? parent.getParentFile() : null;
    this.secondDiscFiles = parent != null && "disc1".equals(parent.getName()) && root != null
        ? new File(root, "disc2/files") : discFiles;
  }

  private File file(String relative) {
    File primary = new File(discFiles, relative);
    if (primary.isFile()) return primary;
    File secondary = new File(secondDiscFiles, relative);
    return secondary.isFile() ? secondary : primary;
  }

  private static final class Bank {
    final int id;
    final long mram;
    final long aram;

    Bank(int id, long mram, long aram) {
      this.id = id;
      this.mram = mram;
      this.aram = aram;
    }
  }

  private static final class Candidate {
    int bankId;
    int rank;
    int poolIndex;
    final List<Integer> modules = new ArrayList<>();
    Bank bank;
    boolean allow;
    String reason = "";
  }

  static final class RoomPlan {
    private final Map<Integer, Integer> decisions;
    private final int allowedBanks;
    private final String text;
    private final String diagnostics;

    RoomPlan(Map<Integer, Integer> decisions, int allowedBanks, String text, String diagnostics) {
      this.decisions = decisions;
      this.allowedBanks = allowedBanks;
      this.text = text;
      this.diagnostics = diagnostics;
    }

    int decision(int moduleId) {
      Integer value = decisions.get(moduleId);
      return value != null ? value : VANILLA;
    }

    int allowedBankCount() {
      return allowedBanks;
    }

    String text() {
      return text;
    }

    String diagnostics() {
      return diagnostics;
    }
  }

  private static long align(long value) {
    return (value + 31L) & ~31L;
  }

  private static int u32(byte[] data, int at) {
    return ((data[at] & 0xFF) << 24) | ((data[at + 1] & 0xFF) << 16)
        | ((data[at + 2] & 0xFF) << 8) | (data[at + 3] & 0xFF);
  }

  private static int u16(byte[] data, int at) {
    return ((data[at] & 0xFF) << 8) | (data[at + 1] & 0xFF);
  }

  private static byte[] read(File file, long offset, int length) throws IOException {
    RandomAccessFile in = new RandomAccessFile(file, "r");
    try {
      if (offset < 0 || length < 0 || offset + length > in.length()) {
        throw new IOException("short read in " + file.getPath());
      }
      byte[] out = new byte[length];
      in.seek(offset);
      in.readFully(out);
      return out;
    } finally {
      in.close();
    }
  }

  private static byte[] readWhole(File file) throws IOException {
    RandomAccessFile in = new RandomAccessFile(file, "r");
    try {
      if (in.length() > Integer.MAX_VALUE) throw new IOException("file too large: " + file.getPath());
      return read(file, 0, (int) in.length());
    } finally {
      in.close();
    }
  }

  /** Returns the appended sound bank's offset in an outer DRS/DAS part table. */
  private static int soundOffset(byte[] outer) {
    for (int at = 0x20; at + RECORD <= outer.length; at += RECORD) {
      int type = u32(outer, at);
      if (type == 0xFFFFFFFF) break;
      if (type == 4) return u32(outer, at + 0x0C);
    }
    return -1;
  }

  /** Reads an inner sound-bank table; p0 is the block kind and p1 the sound bank id. */
  private static Bank bankAt(File file, long offset) throws IOException {
    byte[] table = read(file, offset, TABLE);
    int id = -1;
    long mram = 0, aram = 0;
    for (int at = 0x20; at + RECORD <= table.length; at += RECORD) {
      int type = u32(table, at);
      if (type == 0xFFFFFFFF) break;
      if (type != 1 && type != 2) continue;
      int kind = u32(table, at + 0x10);
      long size = u32(table, at + 4) & 0xFFFFFFFFL;
      if (type == 1) {
        id = u32(table, at + 0x14);
        mram = size;
        if (kind != 3 && kind != 5 && kind != 6 && kind != 8) {
          throw new IOException("unexpected sound block " + kind + " in " + file.getPath());
        }
      } else {
        aram = size;
      }
    }
    if (id < 0 || mram == 0 || aram == 0) {
      throw new IOException("incomplete sound bank in " + file.getPath());
    }
    return new Bank(id, mram, aram);
  }

  private Bank bank(int moduleId) throws IOException {
    Integer key = moduleId;
    Bank cached = banks.get(key);
    if (cached != null) return cached;
    File file = file(String.format(Locale.ROOT, "em/em%02x.drs", moduleId));
    if (!file.isFile()) {
      Bank none = new Bank(-1, 0, 0);
      banks.put(key, none);
      return none;
    }
    int offset = soundOffset(read(file, 0, TABLE));
    if (offset < 0) {
      Bank none = new Bank(-1, 0, 0);
      banks.put(key, none);
      return none;
    }
    Bank value = bankAt(file, offset);
    banks.put(key, value);
    return value;
  }

  int bankId(int moduleId) throws IOException {
    return bank(moduleId).id;
  }

  private Bank musicBank(int id) throws IOException {
    Bank cached = music.get(id);
    if (cached != null) return cached;
    if (bgmHeader == null) bgmHeader = readWhole(file("bgm/bio4midi.hed"));
    if (id < 0 || (id + 1) * 4 > bgmHeader.length) throw new IOException("invalid music bank " + id);
    int offset = u32(bgmHeader, id * 4);
    File file = file("bgm/bio4midi.dat");
    Bank value = bankAt(file, offset & 0xFFFFFFFFL);
    music.put(id, value);
    return value;
  }

  private static void addBudget(long[] total, Bank bank) {
    total[0] += align(bank.mram);
    total[1] += align(bank.aram);
  }

  private void addRoomBudget(int room, long[] total) throws IOException {
    File file = file(String.format(Locale.ROOT, "st%d/r%03x.das", room >> 8, room));
    int offset = soundOffset(read(file, 0, TABLE));
    if (offset < 0) return;  // some rooms have no appended room/foot bank
    byte[] table = read(file, offset, TABLE);
    for (int at = 0x20; at + RECORD <= table.length; at += RECORD) {
      int type = u32(table, at);
      if (type == 0xFFFFFFFF) break;
      if (type != 1 && type != 2) continue;
      int kind = u32(table, at + 0x10);
      long size = u32(table, at + 4) & 0xFFFFFFFFL;
      if (kind == 6) {
        total[type == 1 ? 0 : 1] += align(size);
      } else if (kind == 5) {
        total[type == 1 ? 0 : 1] += align(size);
      }
    }
  }

  private void addMusicBudget(int room, long[] total) throws IOException {
    if (bgmTable == null) bgmTable = readWhole(file("bgm/bgmtbl.dat"));
    int roomOffsets = u32(bgmTable, 0), list = u32(bgmTable, 4);
    Set<Integer> ids = new LinkedHashSet<>();
    for (int i = 0; list + i * 2 + 2 <= bgmTable.length; i++) {
      int id = u16(bgmTable, list + i * 2);
      if (id == 0xFFFF) break;
      if (id != room) continue;
      int relative = u32(bgmTable, roomOffsets + i * 4);
      int entry = roomOffsets + relative + 4;
      for (int slot = 0; slot < 2; slot++) {
        int value = u32(bgmTable, entry + 4 + slot * 4);
        if ((value & 0x8000) != 0) ids.add(value & 0xFF);
      }
      break;
    }
    for (int id : ids) addBudget(total, musicBank(id));
  }

  private static int priority(int poolIndex) {
    if (poolIndex == 10 || poolIndex == 11 || poolIndex == 13 || poolIndex == 15
        || poolIndex == 36 || poolIndex == 39) return 0;
    if ((poolIndex >= 0 && poolIndex <= 2) || (poolIndex >= 16 && poolIndex <= 34)) return 2;
    return 1;
  }

  private static void include(Map<Integer, Candidate> map, int moduleId, int bankId, int poolIndex) {
    Candidate candidate = map.get(bankId);
    if (candidate == null) {
      candidate = new Candidate();
      candidate.bankId = bankId;
      candidate.rank = priority(poolIndex);
      candidate.poolIndex = poolIndex < 0 ? Integer.MAX_VALUE : poolIndex;
      map.put(bankId, candidate);
    } else {
      candidate.rank = Math.min(candidate.rank, priority(poolIndex));
      if (poolIndex >= 0) candidate.poolIndex = Math.min(candidate.poolIndex, poolIndex);
    }
    if (!candidate.modules.contains(moduleId)) candidate.modules.add(moduleId);
  }

  RoomPlan plan(int room, int[] vanillaIds, int[] finalIds, int[] forcedIds, int[] poolIndices)
      throws IOException {
    if (vanillaIds == null || finalIds == null || forcedIds == null || poolIndices == null
        || finalIds.length != poolIndices.length) {
      throw new IllegalArgumentException("final ids and pool indices must have the same length");
    }
    Set<Integer> vanillaModules = new LinkedHashSet<>();
    for (int id : vanillaIds) vanillaModules.add(id);
    for (int id : forcedIds) vanillaModules.add(id);

    Map<Integer, Candidate> kept = new LinkedHashMap<>();
    Map<Integer, Candidate> introduced = new LinkedHashMap<>();
    for (int i = 0; i < finalIds.length; i++) {
      int id = finalIds[i], bankId = bankId(id);
      if (bankId < 0) continue;  // partner/event actors without an appended enemy sound bank
      if (vanillaModules.contains(id)) {
        include(kept, id, bankId, -1);
      } else {
        include(introduced, id, bankId, poolIndices[i]);
      }
    }
    for (int id : forcedIds) {
      int bankId = bankId(id);
      if (bankId >= 0) include(kept, id, bankId, -1);
    }

    long[] total = {0, 0};
    addRoomBudget(room, total);
    addMusicBudget(room, total);
    for (Candidate candidate : kept.values()) {
      candidate.bank = bank(candidate.modules.get(0));
      addBudget(total, candidate.bank);
    }
    StringBuilder diagnostics = new StringBuilder();
    diagnostics.append(String.format(Locale.ROOT,
        "r%03x sound base MRAM=0x%x/0x%x ARAM=0x%x/0x%x keptBanks=%d\n",
        room, total[0], MRAM_LIMIT, total[1], ARAM_LIMIT, kept.size()));

    List<Candidate> candidates = new ArrayList<>(introduced.values());
    Collections.sort(candidates, new Comparator<Candidate>() {
      @Override public int compare(Candidate a, Candidate b) {
        if (a.rank != b.rank) return a.rank - b.rank;
        if (a.poolIndex != b.poolIndex) return a.poolIndex - b.poolIndex;
        return a.bankId - b.bankId;
      }
    });
    int allowed = 0;
    Map<Integer, Integer> decisions = new LinkedHashMap<>();
    StringBuilder text = new StringBuilder();
    for (Candidate candidate : candidates) {
      candidate.bank = bank(candidate.modules.get(0));
      long mram = total[0] + align(candidate.bank.mram);
      long aram = total[1] + align(candidate.bank.aram);
      if (allowed < 2 && mram <= MRAM_LIMIT && aram <= ARAM_LIMIT) {
        candidate.allow = true;
        allowed++;
        total[0] = mram;
        total[1] = aram;
        candidate.reason = "allow priority=" + candidate.rank;
      } else if (allowed >= 2) {
        candidate.reason = "mute two-bank cap";
      } else {
        candidate.reason = String.format(Locale.ROOT,
            "mute budget MRAM=0x%x ARAM=0x%x", mram, aram);
      }
      diagnostics.append(String.format(Locale.ROOT,
          "  bank=0x%02x modules=%s pool=%d MRAM=0x%x ARAM=0x%x %s\n",
          candidate.bankId, candidate.modules.toString(), candidate.poolIndex,
          align(candidate.bank.mram), align(candidate.bank.aram), candidate.reason));
      for (int id : candidate.modules) decisions.put(id, candidate.allow ? ALLOW : MUTE);
    }
    List<Integer> modules = new ArrayList<>(decisions.keySet());
    Collections.sort(modules);
    for (int id : modules) {
      text.append(String.format(Locale.ROOT, "r%03x 0x%02x em%02x %s\n", room, bankId(id),
          id, decisions.get(id) == ALLOW ? "allow" : "mute"));
    }
    return new RoomPlan(decisions, allowed, text.toString(), diagnostics.toString());
  }
}

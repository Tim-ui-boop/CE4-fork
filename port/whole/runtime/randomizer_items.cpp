/* True Randomizer Stage 3: Item & Enemy-Drop runtime sidecar.
 *
 * Reads <data>/randomizer/items.txt (explicit room-ITA and enemy-drop overrides
 * written by ItemShuffle.java from verified live ESL slots) and applies:
 *   1. Once-per-room-load marking via SCE_AT_UNIT pad2[0] bit 0x40 (coexists with
 *      cheats.cpp kMark 0xA5) so re-triggered crate/enemy items never double-roll.
 *   2. Explicit overrides for (room_id, area_no) from items.txt.
 *   3. Crate-snake (0x1000) replacement when items_replace_snakes=1.
 *   4. Deterministic supply/treasure/container-drop (0x1001..0x1005) randomization
 *      for non-key, non-file, non-script items. Never touches Ashley's segment
 *      (pl_type == 1) or Extra modes (Mercenaries / Assignment Ada).
 *   5. PC-style enemy-drop synthesis (Exclusions.txt rules) in EmSetDropItem's
 *      random-drop branch so ITA item flags are never corrupted.
 *
 * Zero heap allocations; all override tables live in fixed static arrays.
 */

#include "re4_runtime.h"

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>

extern "C" const char* re4_data_dir(void);

namespace {

struct ItemOverride {
    unsigned short kind; // 0 = ITA (room, area_no), 1 = DROP (room, esl_no)
    unsigned short room;
    unsigned short index;
    unsigned short item_id;
    unsigned short item_num;
};

const int kMaxOverrides = 512;
ItemOverride g_ovr[kMaxOverrides];
int g_ovr_count = 0;
int g_loaded = 0;
long g_last_mtime = -1;
long g_last_mtime_nsec = -1;
long g_last_size = -1;

struct SupplyPick {
    unsigned short id;
    unsigned short num;
};

// Safe, piece_info[]-verified GameCube supplies, ammo, healing, grenades, pesetas, and non-script gems.
// Peseta multipliers (src/game/item.cpp:1866): 0x78 = num*10, 0x79 = num*100, 0x71 = num*1000.
const SupplyPick kSupplyPool[] = {
    {0x04, 15}, // Handgun Ammo x15
    {0x04, 25}, // Handgun Ammo x25
    {0x18, 10}, // Shotgun Shells x10
    {0x07, 5},  // Rifle Ammo x5
    {0x20, 50}, // TMP Ammo x50
    {0x00, 5},  // Magnum Ammo x5
    {0x46, 3},  // Mine Darts x3
    {0x06, 1},  // Green Herb
    {0x19, 1},  // Red Herb
    {0x1C, 1},  // Yellow Herb
    {0x05, 1},  // First Aid Spray
    {0x01, 1},  // Hand Grenade
    {0x02, 1},  // Incendiary Grenade
    {0x0E, 1},  // Flash Grenade
    {0x78, 100},// 1,000 Pesetas
    {0x78, 250},// 2,500 Pesetas
    {0x79, 50}, // 5,000 Pesetas
    {0x56, 1},  // Spinel
    {0x57, 1},  // Velvet Blue
    {0x5F, 1},  // Ruby
};

// Safe enemy-drop pool: strictly non-item_save (sceAtCheckSaveItem == 0) supplies & pesetas so
// uncollected random enemy drops despawn normally and can never exhaust pG->item_save[256].
const SupplyPick kEnemyDropPool[] = {
    {0x04, 15}, // Handgun Ammo x15
    {0x04, 25}, // Handgun Ammo x25
    {0x18, 10}, // Shotgun Shells x10
    {0x07, 5},  // Rifle Ammo x5
    {0x20, 50}, // TMP Ammo x50
    {0x00, 5},  // Magnum Ammo x5
    {0x46, 3},  // Mine Darts x3
    {0x06, 1},  // Green Herb
    {0x19, 1},  // Red Herb
    {0x1C, 1},  // Yellow Herb
    {0x05, 1},  // First Aid Spray
    {0x01, 1},  // Hand Grenade
    {0x02, 1},  // Incendiary Grenade
    {0x0E, 1},  // Flash Grenade
    {0x78, 100},// 1,000 Pesetas
    {0x78, 250},// 2,500 Pesetas
    {0x79, 50}, // 5,000 Pesetas
};

unsigned long long mix64(unsigned long long x)
{
    x ^= x >> 33;
    x *= 0xFF51AFD7ED558CCDULL;
    x ^= x >> 33;
    x *= 0xC4CEB9FE1A85EC53ULL;
    x ^= x >> 33;
    return x;
}

void ensureLoaded(void)
{
    const char* base = re4_data_dir();
    if (!base || base[0] == '\0') {
        g_ovr_count = 0;
        g_loaded = 1;
        return;
    }
    char path[512];
    int n = snprintf(path, sizeof(path), "%s/randomizer/items.txt", base);
    if (n <= 0 || n >= (int)sizeof(path)) {
        g_ovr_count = 0;
        g_loaded = 1;
        return;
    }
    struct stat st;
    if (stat(path, &st) != 0 || st.st_size <= 0) {
        g_ovr_count = 0;
        g_loaded = 1;
        g_last_mtime = -1;
        g_last_mtime_nsec = -1;
        g_last_size = -1;
        return;
    }
    if (g_loaded && (long)st.st_mtime == g_last_mtime
        && (long)st.st_mtim.tv_nsec == g_last_mtime_nsec && (long)st.st_size == g_last_size) {
        return;
    }
    FILE* f = fopen(path, "rb");
    if (!f) {
        g_ovr_count = 0;
        g_loaded = 1;
        return;
    }
    g_ovr_count = 0;
    char line[128];
    while (fgets(line, sizeof(line), f) && g_ovr_count < kMaxOverrides) {
        if (line[0] == '#' || line[0] == '\n' || line[0] == '\r') continue;
        char kindStr[16];
        unsigned int rm = 0, idx = 0, iid = 0, inum = 0;
        if (sscanf(line, "%15s %x %x %x %u", kindStr, &rm, &idx, &iid, &inum) == 5) {
            ItemOverride& o = g_ovr[g_ovr_count++];
            o.kind = (strcmp(kindStr, "DROP") == 0) ? 1 : 0;
            o.room = (unsigned short)rm;
            o.index = (unsigned short)idx;
            o.item_id = (unsigned short)iid;
            o.item_num = (unsigned short)(inum > 0 ? inum : 1);
        }
    }
    fclose(f);
    g_last_mtime = (long)st.st_mtime;
    g_last_mtime_nsec = (long)st.st_mtim.tv_nsec;
    g_last_size = (long)st.st_size;
    g_loaded = 1;
    re4_log("randomizer: loaded %s (%d item/drop overrides)", path, g_ovr_count);
}

// Rooms whose C++ scripts call SceAtItemModelPtr(0x80+idx)->... directly.
// Leaving free-standing (waiting_type==0) items alone in these rooms guarantees
// no script ever dereferences a null pModel when a replacement isn't in the room's ITM.
bool hasItemModelPtrScript(int room_id)
{
    switch (room_id) {
    case 0x101: case 0x104: case 0x108: case 0x118:
    case 0x201: case 0x207: case 0x209: case 0x20B:
    case 0x20D: case 0x20E: case 0x222:
    case 0x307: case 0x308: case 0x316: case 0x31C: case 0x326:
        return true;
    default:
        return false;
    }
}

// Returns true for ordinary world supplies, ammo, healing, grenades, pesetas, safe non-script
// gems, and dynamic container drops (0x1001..0x1005). Never matches key items, files, maps,
// weapons, weapon parts, or script-checked treasures (0x89, 0x8A, 0xA2).
bool isRandomizableSupply(unsigned short id)
{
    switch (id) {
    case 0x00: case 0x01: case 0x02: case 0x04: case 0x05: case 0x06:
    case 0x07: case 0x08: case 0x09: case 0x0A: case 0x0E: case 0x12:
    case 0x13: case 0x14: case 0x15: case 0x16: case 0x18: case 0x19:
    case 0x1C: case 0x20: case 0x46: case 0x56: case 0x57: case 0x5F:
    case 0x71: case 0x78: case 0x79: case 0xA8:
    case 0x1001: case 0x1002: case 0x1003: case 0x1004: case 0x1005:
        return true;
    default:
        return false;
    }
}

// Mirrors PC Rnd_April_11_B Tools/ItemRandomizerData/Exclusions.txt.
bool enemyDropAllowed(int em_id, int em_type)
{
    if (em_id <= 0 || em_id == 0x18 || em_id == 0x2A || em_id == 0x03) return false;
    if (em_type == 6 && (em_id == 0x13 || em_id == 0x14 || em_id == 0x1E)) return false;
    if (em_id == 0x35 && em_type == 0) return false;
    if (em_id == 0x38 && (em_type == 1 || em_type == 2)) return false;
    if (em_id == 0x39 && em_type == 1) return false;
    if (em_id == 0x3A && em_type == 0) return false;
    return true;
}

unsigned short defaultAmmoDropCount(int ammo_id)
{
    switch (ammo_id) {
    case 0x04: return 15; // Handgun
    case 0x18: return 10; // Shotgun
    case 0x07: return 5;  // Rifle
    case 0x20: return 50; // TMP
    case 0x00: return 5;  // Magnum
    case 0x46: return 3;  // Mine Darts
    case 0x1A: return 10; // Chicago Typewriter
    case 0x6A: return 10; // Handcannon
    default: return 10;
    }
}

bool isAmmoId(unsigned short id)
{
    return id == 0x04 || id == 0x18 || id == 0x07 || id == 0x20 || id == 0x00
        || id == 0x46 || id == 0x1A || id == 0x6A;
}

// PC per-ammo maxima (items_max_ammo_<id>) and the max-pesetas setting. Caps only lower a
// value: they can never turn a real drop into nothing.
unsigned short clampDrop(unsigned short id, unsigned short num)
{
    int cap = 0;
    if (id == 0x78 || id == 0x79 || id == 0x71) {
        int maxMoney = re4_randomizer_config_int("items_peseta_max", 0);
        if (maxMoney > 0) {
            int unit = (id == 0x78) ? 10 : (id == 0x79 ? 100 : 1000);
            cap = maxMoney / unit;
        }
    } else if (isAmmoId(id)) {
        cap = re4_randomizer_config_int_idx("items_max_ammo_", (int) id, 0);
    }
    if (cap > 0 && (int) num > cap) {
        num = (unsigned short) cap;
    }
    if (num == 0) {
        num = 1;
    }
    return num;
}

const SupplyPick kPesetaPool[] = {
    {0x78, 100}, // 1,000 Pesetas
    {0x78, 250}, // 2,500 Pesetas
    {0x79, 50},  // 5,000 Pesetas
};

void pickFromPools(unsigned long long h, bool enemyDrop, unsigned short* out_id, unsigned short* out_num)
{
    int pesetaPct = re4_randomizer_config_int("items_peseta_pct", 25);
    if (pesetaPct < 0) pesetaPct = 0;
    if (pesetaPct > 90) pesetaPct = 90;
    if ((int)(h % 100ULL) < pesetaPct) {
        int pn = (int)(sizeof(kPesetaPool) / sizeof(kPesetaPool[0]));
        int pi = (int)((h >> 8) % (unsigned long long)pn);
        *out_id = kPesetaPool[pi].id;
        *out_num = clampDrop(kPesetaPool[pi].id, kPesetaPool[pi].num);
        return;
    }
    const SupplyPick* pool = enemyDrop ? kEnemyDropPool : kSupplyPool;
    int poolN = enemyDrop
        ? (int)(sizeof(kEnemyDropPool) / sizeof(kEnemyDropPool[0]))
        : (int)(sizeof(kSupplyPool) / sizeof(kSupplyPool[0]));
    int idx = (int)((h >> 8) % (unsigned long long)poolN);
    unsigned short id = pool[idx].id;
    unsigned short num = pool[idx].num;

    // PC yellowHerbAmountTrackBar. There is no verified free-slot database for a hard
    // placement quota, so this is a frequency: 0 removes yellow herbs, higher values make
    // them more likely. Documented as an adaptation, not a quota.
    int yellow = re4_randomizer_config_int("items_yellow_herb", -1);
    if (yellow == 0 && id == 0x1C) {
        id = 0x06;
        num = 1;
    } else if (yellow > 0 && ((h >> 34) % 100ULL) < (unsigned long long) yellow) {
        id = 0x1C;
        num = 1;
    }

    // PC ammoBonusChanceTrackBar: chance that an ammo drop favors the starting weapons.
    // 0..5 maps to 0/15/25/35/50/65%; the legacy boolean keeps the old fixed 35%.
    int bonusChance = re4_randomizer_config_int("items_bonus_ammo_chance", -1);
    if (bonusChance < 0) {
        bonusChance = re4_randomizer_config_int("items_bonus_start_ammo", 1) != 0 ? 3 : 0;
    }
    static const int kBonusPct[6] = {0, 15, 25, 35, 50, 65};
    if (bonusChance > 5) bonusChance = 5;
    if (isAmmoId(id) && ((h >> 20) % 100ULL) < (unsigned long long) kBonusPct[bonusChance]) {
        int a0 = re4_randomizer_config_int("briefcase_ammo_0", -1);
        int a1 = re4_randomizer_config_int("briefcase_ammo_1", -1);
        int chosen = -1;
        if (a0 >= 0 && a1 >= 0) {
            chosen = (((h >> 28) & 1ULL) == 0ULL) ? a0 : a1;
        } else if (a0 >= 0) {
            chosen = a0;
        } else if (a1 >= 0) {
            chosen = a1;
        }
        if (chosen >= 0 && isAmmoId((unsigned short)chosen)) {
            id = (unsigned short)chosen;
            num = defaultAmmoDropCount(chosen);
        }
    }
    if (isAmmoId(id)) {
        int ascale = re4_randomizer_config_int("items_ammo_scale", 100);
        if (ascale != 100 && ascale >= 25 && ascale <= 250) {
            int scaled = ((int)num * ascale + 50) / 100;
            if (scaled < 1) scaled = 1;
            if (scaled > 250) scaled = 250;
            num = (unsigned short)scaled;
        }
    }
    *out_id = id;
    *out_num = clampDrop(id, num);
}

// Build B's ordered ticket ranges, adapted to known GameCube item identities.
// Unverified PC treasures are excluded rather than assigned guessed IDs.
const unsigned short kPcConsumables[] = {
    0x12, 0x06, 0x06, 0x06, 0x19, 0x0E, 0x01, 0x02,
    0x0E, 0x01, 0x02, 0x08, 0x09, 0x0A,
};
const unsigned short kPcTreasureC[] = {0x57, 0x56, 0xA1};
// Build B method 258, in draw order; all entries occur in US ITA records.
const unsigned short kPcTreasureB[] = {0xBB, 0xD4, 0x5F, 0xB9, 0xC7, 0xD2, 0xC9, 0x60, 0xBA, 0xC8, 0xD3, 0x61};
const unsigned short kPcTreasureA[] = {
    0x5D, 0x5B, 0x5E, 0x59, 0xB8, 0x9A, 0x9C, 0x9B, 0x5A, 0xC6,
    0x71, 0x5C, 0xD1, 0x96, 0x58, 0x77, 0x70, 0x93, 0x90, 0x98};
const unsigned short kPcAmmoIds[] = {0x04, 0x18, 0x20, 0x07, 0x00, 0x46, 0x1A, 0x6A};
const int kPcAmmoDefaults[] = {40, 16, 100, 15, 15, 15, 15, 80};

int pcBounded(int value, int low, int high)
{
    return value < low ? low : (value > high ? high : value);
}

void pickPcWorldLoot(unsigned long long h, bool enemyHeld, unsigned short* out_id, unsigned short* out_num)
{
    int ratio = pcBounded(re4_randomizer_config_int("items_pc_ratio", 6), 0, 20);
    unsigned ticket = (unsigned)(h % (unsigned long long)(75 + 5 * ratio));
    unsigned long long indexHash = mix64(h ^ 0x50434C4F4F54ULL);
    unsigned short id = 0x78;
    int weights[sizeof(kPcAmmoIds) / sizeof(kPcAmmoIds[0])];
    int total = 0;
    for (unsigned i = 0; i < sizeof(kPcAmmoIds) / sizeof(kPcAmmoIds[0]); ++i) {
        weights[i] = pcBounded(re4_randomizer_config_int_idx("items_pc_ammo_", kPcAmmoIds[i], 0), 0, 256);
        total += weights[i];
    }
    // Build B 258 filters the enemy list after the empty-pool money fallback.
    // Removing the last ammo type therefore exposes the 45-47 treasure overlap.
    bool filteredEmpty = false;
    if (enemyHeld && total > 0) {
        for (unsigned i = 0; i < sizeof(kPcAmmoIds) / sizeof(kPcAmmoIds[0]); ++i) {
            if (kPcAmmoIds[i] != 0x00) continue;
            total -= weights[i];
            weights[i] = 0;
        }
        filteredEmpty = total == 0;
    }
    if (ticket <= 11) {
        id = kPcConsumables[indexHash % (sizeof(kPcConsumables) / sizeof(kPcConsumables[0]))];
    } else if (ticket <= 47 && !(filteredEmpty && ticket >= 45)) {
        // Method 258 inserts one small-money entry when the weapon-ammo pool is empty.
        if (total > 0) {
            int pick = (int)(indexHash % (unsigned)total);
            for (unsigned i = 0; i < sizeof(kPcAmmoIds) / sizeof(kPcAmmoIds[0]); ++i) {
                if (pick < weights[i]) {
                    id = kPcAmmoIds[i];
                    break;
                }
                pick -= weights[i];
            }
        }
    } else if (ticket <= 54) {
        id = kPcTreasureC[indexHash % (sizeof(kPcTreasureC) / sizeof(kPcTreasureC[0]))];
    } else if (ticket >= 55 && ticket <= 70) {
        id = kPcTreasureB[indexHash % (sizeof(kPcTreasureB) / sizeof(kPcTreasureB[0]))];
    } else if (ticket >= 71 && ticket <= 74) {
        id = kPcTreasureA[indexHash % (sizeof(kPcTreasureA) / sizeof(kPcTreasureA[0]))];
    }

    unsigned long long amountHash = mix64(h ^ 0x5043414D4F554E54ULL);
    int num = 1;
    if (isAmmoId(id)) {
        unsigned i = 0;
        while (i < sizeof(kPcAmmoIds) / sizeof(kPcAmmoIds[0]) && kPcAmmoIds[i] != id) ++i;
        if (i < sizeof(kPcAmmoIds) / sizeof(kPcAmmoIds[0])) {
            // Older UI labels associated 0x1A and 0x6A with the opposite special
            // guns. Interpret those saved maxima by weapon name in PC mode only.
            int settingId = id == 0x1A ? 0x6A : (id == 0x6A ? 0x1A : id);
            int maximum = pcBounded(re4_randomizer_config_int_idx("items_max_ammo_", settingId,
                kPcAmmoDefaults[i]), 1, 999);
            int minimum = maximum / 3;
            if (minimum < 1) minimum = 1;
            num = minimum + (int)(amountHash % (unsigned)(maximum - minimum + 1));
            int scale = pcBounded(re4_randomizer_config_int("items_ammo_scale", 100), 25, 250);
            num = pcBounded((num * scale + 50) / 100, 1, maximum);
        }
    } else if (id == 0x71 || id == 0x78) {
        int amount = pcBounded(re4_randomizer_config_int("items_pc_money", 1), 0, 20);
        if (id == 0x71) {
            num = amount == 0 ? 1 : 1 + (int)(amountHash % (unsigned)(4 + amount));
        } else if (amount > 0) {
            num = 10 * amount + (int)(amountHash % (unsigned)(90 * amount));
        }
        int maximum = re4_randomizer_config_int("items_peseta_max", 0);
        int units = id == 0x71 ? 1000 : 10;
        if (maximum > 0 && maximum < units) {
            if (maximum >= 10) {
                id = 0x78;
                units = 10;
                num = 1 + (int)(amountHash % (unsigned)(maximum / units));
            } else {
                // No positive money denomination fits a malformed tiny cap.
                id = 0x06;
                num = 1;
            }
        } else if (maximum > 0) {
            num = pcBounded(num, 1, maximum / units);
        }
    }

    // Yellow-herb frequency remains an explicit Android adaptation.
    int yellow = pcBounded(re4_randomizer_config_int("items_yellow_herb", 0), 0, 15);
    if (yellow > 0 && (int)(mix64(h ^ 0x59454C4C4F57ULL) % 100ULL) < yellow) {
        id = 0x1C;
        num = 1;
    }
    *out_id = id;
    *out_num = (unsigned short)num;
}

bool pcFixedTreasure(int room, int area, unsigned short id)
{
    // USA-disc item areas inspected in both the room survey and room scripts.
    // Same-ID treasures in other areas, held items and script-owned boxes stay vanilla.
    return id == 0xA1 && ((room == 0x301 && area == 0x88)
        || (room == 0x318 && area == 0x81) || (room == 0x31A && area == 0x83));
}

bool pcWorldRoom(int room)
{
    // These rooms use their chests as scripted item events; keep their ordinary
    // contents under the legacy roll (and preserve its snake-only replacement).
    return room != 0x305 && room != 0x306;
}

void pickWorldLoot(unsigned long long h, int room, int waitingType, unsigned short* id, unsigned short* num)
{
    // US waiting type 1 denotes an enemy-bound ITA pickup, not a death roll.
    const bool enemyHeld = waitingType == 1 && *id != 0x1000;
    if ((waitingType == 0 || waitingType == 2 || enemyHeld) && pcWorldRoom(room)
        && re4_randomizer_config_int("items_pc_loot", 0) == 1) {
        pickPcWorldLoot(h, enemyHeld, id, num);
    } else {
        pickFromPools(h, false, id, num);
    }
}

}  // namespace

extern "C" void re4_randomizer_item_override(int room_id, int pl_type, int omake, int area_no,
    int waiting_type, int ctrl_flag, unsigned char* mark_byte,
    unsigned short* item_id, unsigned short* item_num, unsigned char* eff_type)
{
    if (!item_id || !item_num) return;
    if (omake != 0) return;
    if (room_id == 0x20D || room_id == 0x20E) {
        if (pl_type != 1 || waiting_type != 0) return;
        if (!re4_randomizer_config_int("items", 0) || !re4_randomizer_config_int("items_key_items", 0)) return;
        ensureLoaded();
        if (room_id == 0x20E && (area_no == 0x80 || area_no == 0x85)) {
            int first = 0, second = 0, rows = 0;
            for (int i = 0; i < g_ovr_count; ++i) {
                const auto& row = g_ovr[i];
                if (row.kind || row.room != 0x20E || (row.index != 0x80 && row.index != 0x85)) continue;
                if (row.item_num != 1) return;
                ++rows;
                (row.index == 0x80 ? first : second) = row.item_id;
            }
            if (rows != 2 || first != 0x39 || second != 0x0F) return;
            if (area_no == 0x80 && ctrl_flag == 2 && *item_id == 0x0F) *item_id = 0x39;
            if (area_no == 0x85 && ctrl_flag == 4 && *item_id == 0x39) *item_id = 0x0F;
            return;
        }
        if (ctrl_flag != 0) return;
        int targets = 0, sources = 0, target = -1;
        for (int i = 0; i < g_ovr_count; ++i) {
            const auto& row = g_ovr[i];
            if (row.kind != 0 || row.item_num != 1) continue;
            if (row.room == 0x20D && (row.index == 0x80 || row.index == 0x82 || row.index == 0x8B) && row.item_id == 0x1D) {
                ++targets;
                target = row.index;
            }
            if (row.room == 0x20E && row.index == 0x89 && row.item_id == 0x57) ++sources;
        }
        if (targets != 1 || sources != 1) return;
        if (room_id == 0x20D && area_no == target && *item_id == 0x57) { *item_id = 0x1D; *item_num = 1; }
        if (room_id == 0x20E && area_no == 0x89 && *item_id == 0x1D) { *item_id = 0x57; *item_num = 1; }
        return;
    }
    if (pl_type == 1) return;
    if (re4_randomizer_config_int("items", 0) == 0) return;
    // Mark each ITA record once per room load (bit 0x40; cheats.cpp uses 0xA5 which has 0x40 clear).
    if (mark_byte) {
        if ((*mark_byte & 0x40) != 0) return;
        *mark_byte |= 0x40;
    }
    ensureLoaded();

    // 1. Explicit override from items.txt for (room_id, area_no).
    for (int i = 0; i < g_ovr_count; i++) {
        if (g_ovr[i].kind == 0 && g_ovr[i].room == (unsigned short)room_id
            && g_ovr[i].index == (unsigned short)area_no) {
            *item_id = g_ovr[i].item_id;
            *item_num = clampDrop(g_ovr[i].item_id, g_ovr[i].item_num);
            if (eff_type) *eff_type = 6; // auto-select item effect beam color
            return;
        }
    }

    unsigned short cur = *item_id;
    unsigned long long seed = re4_randomizer_config_seed();

    // 2. Crate-snake (0x1000) replacement inside breakable containers (waiting_type == 2).
    if (cur == 0x1000 && re4_randomizer_config_int("items_replace_snakes", 1) != 0) {
        unsigned long long h = mix64(seed * 0x9E3779B1ULL ^ ((unsigned long long)room_id << 16)
                                   ^ (unsigned long long)area_no ^ 0x51A4EULL);
        pickWorldLoot(h, room_id, waiting_type, item_id, item_num);
        if (eff_type) *eff_type = 6;
        return;
    }

    // 3. Protect hanging/shoot-down/special-trigger items (ctrl_flag 0x10/0x40/0x80) and
    //    free-standing items in rooms whose scripts dereference SceAtItemModelPtr().
    if (waiting_type == 0) {
        if ((ctrl_flag & 0xD0) != 0) return;
        if (hasItemModelPtrScript(room_id)) return;
    }

    // 4. Ordinary world supplies, safe gems, and dynamic crate/barrel drops (0x1001..0x1005).
    //    Never touches key items, files, maps, weapons, weapon parts, or script-checked treasures.
    if (isRandomizableSupply(cur)
        || (waiting_type == 0 && pcWorldRoom(room_id) && pcFixedTreasure(room_id, area_no, cur)
            && re4_randomizer_config_int("items_pc_loot", 0) == 1)) {
        unsigned long long h = mix64(seed * 0x9E3779B1ULL ^ ((unsigned long long)room_id << 16)
                                   ^ (unsigned long long)area_no ^ 0x17A01ULL);
        pickWorldLoot(h, room_id, waiting_type, item_id, item_num);
        if (eff_type) *eff_type = 6;
    }
}

// 1 = create the generated item (including item id 0), -1 = deliberately no drop,
// 0 = use vanilla RandomItemSet (feature off or an excluded enemy).
extern "C" int re4_randomizer_enemy_drop(int room_id, int em_id, int em_type, int emset_no,
    unsigned short* out_id, unsigned short* out_num)
{
    if (!out_id || !out_num) return 0;
    if (re4_randomizer_config_int("items", 0) == 0) return 0;
    const bool ordinary = re4_randomizer_config_int("items_enemy_drops", 1) != 0;
    if (!ordinary && (!re4_randomizer_config_int("items_enemy_keys", 0)
                      || !re4_randomizer_config_int("items_key_items", 0))) return 0;
    if (!enemyDropAllowed(em_id, em_type)) return 0;
    ensureLoaded();

    // 1. Explicit enemy-drop override from items.txt (verified live non-scripted ESL slot).
    for (int i = 0; i < g_ovr_count; i++) {
        if (g_ovr[i].kind == 1 && g_ovr[i].room == (unsigned short)room_id
            && g_ovr[i].index == (unsigned short)emset_no) {
            *out_id = g_ovr[i].item_id;
            *out_num = clampDrop(g_ovr[i].item_id, g_ovr[i].item_num);
            return 1;
        }
    }

    if (!ordinary) return 0;
    // 2. Deterministic PC-style enemy drop chance (configurable %, default 65%).
    int pct = re4_randomizer_config_int("items_enemy_drop_pct", 65);
    if (pct <= 0) return -1;
    unsigned long long seed = re4_randomizer_config_seed();
    unsigned long long h = mix64(seed * 0x9E3779B1ULL ^ ((unsigned long long)room_id << 20)
                               ^ ((unsigned long long)(unsigned int)emset_no << 8) ^ 0xD20FULL);
    if ((int)(h % 100ULL) >= pct) return -1;
    pickFromPools(mix64(h ^ 0x9A71ULL), true, out_id, out_num);
    return 1;
}

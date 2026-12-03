/* Shared True Randomizer runtime configuration (<data>/randomizer/config.txt).
 *
 * Plain "key=value" lines written by the Android launcher before play. Zero heap
 * allocations: all keys/values live inside a fixed 16 KB buffer so this never
 * touches the game's custom operator new or game heaps.
 *
 * Used across all True Randomizer stages:
 *   - Stage 1: enemies flags / seed metadata
 *   - Stage 2: merchant stock/price/tune-up & starting briefcase loadout
 *   - Stage 3: item & enemy-drop sidecar flags
 *   - Stage 4: door & backward-ESL reload flags
 */

#include "re4_runtime.h"

#include <ctype.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>

extern "C" const char* re4_data_dir(void);

namespace {

const int kMaxConfigBytes = 16384;
const int kMaxEntries = 256;

struct Entry {
    const char* key;
    const char* val;
};

char g_buf[kMaxConfigBytes + 1];
Entry g_entries[kMaxEntries];
int g_count = 0;
int g_loaded = 0;
long g_last_mtime = -1;
long g_last_mtime_nsec = -1;
long g_last_size = -1;

char* trim(char* s)
{
    while (*s && isspace((unsigned char)*s)) s++;
    size_t n = strlen(s);
    while (n > 0 && isspace((unsigned char)s[n - 1])) {
        s[--n] = '\0';
    }
    return s;
}

void parseBuffer(void)
{
    g_count = 0;
    char* p = g_buf;
    while (*p && g_count < kMaxEntries) {
        char* line = p;
        char* nl = strchr(p, '\n');
        if (nl) {
            *nl = '\0';
            p = nl + 1;
        } else {
            p += strlen(p);
        }
        line = trim(line);
        if (line[0] == '\0' || line[0] == '#') continue;
        char* eq = strchr(line, '=');
        if (!eq) continue;
        *eq = '\0';
        char* k = trim(line);
        char* v = trim(eq + 1);
        if (k[0] == '\0') continue;
        g_entries[g_count].key = k;
        g_entries[g_count].val = v;
        g_count++;
    }
}

void ensureLoaded(int force)
{
    const char* base = re4_data_dir();
    if (!base || base[0] == '\0') {
        g_count = 0;
        g_loaded = 1;
        return;
    }
    char path[512];
    int n = snprintf(path, sizeof(path), "%s/randomizer/config.txt", base);
    if (n <= 0 || n >= (int)sizeof(path)) {
        g_count = 0;
        g_loaded = 1;
        return;
    }
    struct stat st;
    if (stat(path, &st) != 0 || st.st_size <= 0) {
        g_count = 0;
        g_loaded = 1;
        g_last_mtime = -1;
        g_last_mtime_nsec = -1;
        g_last_size = -1;
        return;
    }
    if (!force && g_loaded && (long)st.st_mtime == g_last_mtime
        && (long)st.st_mtim.tv_nsec == g_last_mtime_nsec && (long)st.st_size == g_last_size) {
        return;
    }
    FILE* f = fopen(path, "rb");
    if (!f) {
        g_count = 0;
        g_loaded = 1;
        return;
    }
    size_t want = (size_t)st.st_size;
    if (want > (size_t)kMaxConfigBytes) want = (size_t)kMaxConfigBytes;
    size_t got = fread(g_buf, 1, want, f);
    fclose(f);
    g_buf[got] = '\0';
    g_last_mtime = (long)st.st_mtime;
    g_last_mtime_nsec = (long)st.st_mtim.tv_nsec;
    g_last_size = (long)st.st_size;
    g_loaded = 1;
    parseBuffer();
    re4_log("randomizer: loaded %s (%d entries)", path, g_count);
}

const char* findValue(const char* key)
{
    if (!key || key[0] == '\0') return 0;
    ensureLoaded(0);
    for (int i = 0; i < g_count; i++) {
        if (strcmp(g_entries[i].key, key) == 0) {
            return g_entries[i].val;
        }
    }
    return 0;
}

}  // namespace

extern "C" void re4_randomizer_config_reload(void)
{
    ensureLoaded(1);
}

extern "C" int re4_randomizer_config_int(const char* key, int fallback)
{
    const char* v = findValue(key);
    if (!v || v[0] == '\0') return fallback;
    char* end = 0;
    long parsed = strtol(v, &end, 0);
    if (end == v) return fallback;
    return (int)parsed;
}

extern "C" int re4_randomizer_config_int_idx(const char* prefix, int idx, int fallback)
{
    if (!prefix) return fallback;
    char key[96];
    int n = snprintf(key, sizeof(key), "%s%d", prefix, idx);
    if (n <= 0 || n >= (int)sizeof(key)) return fallback;
    return re4_randomizer_config_int(key, fallback);
}

extern "C" unsigned long long re4_randomizer_config_seed(void)
{
    const char* v = findValue("seed");
    if (!v || v[0] == '\0') return 1ULL;
    char* end = 0;
    unsigned long long parsed = strtoull(v, &end, 0);
    if (end == v || parsed == 0ULL) return 1ULL;
    return parsed;
}

namespace {

int merchantCategory(int item_id, int salt)
{
    if (salt == 2) return 3;
    // 0xFE is the vest's shop-stock sentinel; 0x37 is the item id passed by buyupPrice.
    if (item_id == 0x7D || item_id == 0x7E || item_id == 0x7F
        || item_id == 0xFE || item_id == 0x37) return 1;
    if (item_id == 0x01 || item_id == 0x02 || item_id == 0x05 || item_id == 0x06
        || item_id == 0x0E || item_id == 0x19 || item_id == 0x1C
        || item_id == 0xA9 || item_id == 0x54 || item_id == 0x55) return 2;
    return 0;
}

int merchantRandomPrice(int item_id, int salt, int lo, int hi)
{
    unsigned long long seed = re4_randomizer_config_seed();
    unsigned long long x = seed * 0x9E3779B1ULL
                         ^ ((unsigned long long)(unsigned int)item_id * 0x85EBCA6BULL)
                         ^ ((unsigned long long)(unsigned int)salt * 0xC2B2AE35ULL);
    x ^= x >> 33;
    x *= 0xFF51AFD7ED558CCDULL;
    x ^= x >> 33;
    int units = (hi - lo) / 100 + 1;
    return lo + 100 * (int)(x % (unsigned long long)units);
}

}  // namespace

extern "C" int re4_randomizer_merchant_scale(int base_price, int item_id, int salt)
{
    if (base_price <= 0) return base_price;
    if (re4_randomizer_config_int("merchant", 0) == 0) return base_price;
    int category = merchantCategory(item_id, salt);
    if (category == 0 && re4_randomizer_config_int("merchant_price_weapons", 1) == 0) return base_price;
    if (category == 1 && re4_randomizer_config_int("merchant_price_cases", 1) == 0) return base_price;
    if (category == 2 && re4_randomizer_config_int("merchant_price_items", 1) == 0) return base_price;
    if (category == 3 && re4_randomizer_config_int("merchant_price_upgrades", 1) == 0) return base_price;

    static const int kLow[4] = {1000, 1000, 100, 1000};
    static const int kHighNormal[4] = {75000, 80000, 15000, 20000};
    static const int kHighLow[4] = {40000, 40000, 8000, 20000};
    static const int kHighChaotic[4] = {160000, 160000, 50000, 80000};
    const char* key = category == 0 ? "merchant_weapon_price_mode"
                    : category == 1 ? "merchant_case_price_mode"
                    : category == 2 ? "merchant_item_price_mode"
                    : "merchant_upgrade_price_mode";
    int mode = re4_randomizer_config_int(key, -1);
    if (mode < 0) {
        // Backward compatibility for a config generated before category parity.
        int lo = re4_randomizer_config_int(salt == 2 ? "merchant_tune_min" : "merchant_price_min", 55);
        int hi = re4_randomizer_config_int(salt == 2 ? "merchant_tune_max" : "merchant_price_max", 175);
        if (lo < 10) lo = 10;
        if (hi < lo) hi = lo;
        if (hi > 400) hi = 400;
        long long scaled = (long long)merchantRandomPrice(item_id, salt, lo, hi) * base_price / 100LL;
        scaled = ((scaled + 50LL) / 100LL) * 100LL;
        if (scaled < 100LL) scaled = 100LL;
        return (int)scaled;
    }
    if (category == 3 && mode == 3) return 25000;
    if (category == 3 && mode == 4) return 50000;
    if (mode < 0) mode = 1;
    if (mode > 2) mode = 2;
    int lo = kLow[category];
    int hi = mode == 0 ? kHighLow[category] : mode == 1 ? kHighNormal[category] : kHighChaotic[category];
    return merchantRandomPrice(item_id, salt, lo, hi);
}

extern "C" int re4_randomizer_merchant_resale(int base_resale, int item_id, int base_purchase)
{
    if (base_resale <= 0 || base_purchase <= 0) return base_resale;
    if (re4_randomizer_config_int("merchant", 0) == 0) return base_resale;
    int purchase = re4_randomizer_merchant_scale(base_purchase, item_id, 1);
    long long resale = (long long)base_resale * purchase / base_purchase;
    resale = ((resale + 50LL) / 100LL) * 100LL;
    if (resale < 0LL) resale = 0LL;
    if (resale > 9999900LL) resale = 9999900LL;
    return (int)resale;
}

extern "C" int re4_randomizer_merchant_stock_map(int item_id)
{
    // Java writes an explicit bijection merchant_rep_<old id>=<new id> for the item
    // categories it is willing to shuffle. An id with no key keeps its vanilla identity,
    // so an unlisted shop item is never silently replaced.
    if (item_id <= 0 || item_id > 0x7FFF) return 0;
    return re4_randomizer_config_int_idx("merchant_rep_", item_id, 0);
}

extern "C" int re4_randomizer_config_str(const char* key, char* out, int out_size)
{
    if (!out || out_size <= 0) return 0;
    const char* v = findValue(key);
    if (!v) {
        out[0] = '\0';
        return 0;
    }
    int n = snprintf(out, (size_t)out_size, "%s", v);
    return (n >= 0) ? 1 : 0;
}

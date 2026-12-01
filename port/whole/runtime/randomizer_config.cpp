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
        g_last_size = -1;
        return;
    }
    if (!force && g_loaded && (long)st.st_mtime == g_last_mtime && (long)st.st_size == g_last_size) {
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

extern "C" int re4_randomizer_merchant_scale(int base_price, int item_id, int salt)
{
    if (base_price <= 0) return base_price;
    if (re4_randomizer_config_int("merchant", 0) == 0) return base_price;
    // Respect PC-parity per-category price toggles (all default to 1).
    if (salt == 2) {
        if (re4_randomizer_config_int("merchant_price_upgrades", 1) == 0) return base_price;
    } else {
        // 0xFE is the vest's shop-stock sentinel; 0x37 is the item id passed by buyupPrice.
        if (item_id == 0x7D || item_id == 0x7E || item_id == 0x7F
            || item_id == 0xFE || item_id == 0x37) {
            if (re4_randomizer_config_int("merchant_price_cases", 1) == 0) return base_price;
        } else if (item_id == 0x01 || item_id == 0x02 || item_id == 0x05 || item_id == 0x06
                   || item_id == 0x0E || item_id == 0x19 || item_id == 0x1C
                   || item_id == 0xA9 || item_id == 0x54 || item_id == 0x55) {
            if (re4_randomizer_config_int("merchant_price_items", 1) == 0) return base_price;
        } else {
            if (re4_randomizer_config_int("merchant_price_weapons", 1) == 0) return base_price;
        }
    }
    int lo = re4_randomizer_config_int(salt == 2 ? "merchant_tune_min" : "merchant_price_min", 55);
    int hi = re4_randomizer_config_int(salt == 2 ? "merchant_tune_max" : "merchant_price_max", 175);
    // Keep buy price >= 55% so sellPrice always exceeds vanilla 50% buyupPrice (no buy-sell exploit).
    int minClamp = (salt == 1) ? 55 : 10;
    if (lo < minClamp) lo = minClamp;
    if (hi < lo) hi = lo;
    if (hi > 400) hi = 400;
    unsigned long long seed = re4_randomizer_config_seed();
    unsigned long long x = seed * 0x9E3779B1ULL ^ ((unsigned long long)(unsigned int)item_id * 0x85EBCA6BULL)
                         ^ ((unsigned long long)(unsigned int)salt * 0xC2B2AE35ULL);
    x ^= x >> 33;
    x *= 0xFF51AFD7ED558CCDULL;
    x ^= x >> 33;
    int span = hi - lo + 1;
    int pct = lo + (int)(x % (unsigned long long)span);
    long long scaled = ((long long)base_price * (long long)pct) / 100LL;
    scaled = ((scaled + 50LL) / 100LL) * 100LL;
    if (scaled < 100LL) scaled = 100LL;
    if (scaled > 9999900LL) scaled = 9999900LL;
    return (int)scaled;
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

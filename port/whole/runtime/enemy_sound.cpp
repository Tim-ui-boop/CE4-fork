/* Experimental per-enemy-list/room sound plans and their final allocation guard.
 *
 * The launcher still writes the global no-sound fallback. A valid seed-matched sound-plan.txt
 * overrides it only for introduced rows. Missing/stale/malformed plans therefore keep the proven
 * global mute behavior. No files are written here. */
#include "re4_runtime.h"

#include <ctype.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include <sstream>
#include <string>
#include <vector>

namespace {

struct SoundRow {
    int list;
    int room;
    int bank;
    std::string module;
    bool allow;
};

struct SoundPlan {
    std::vector<SoundRow> rows;
};

int currentList = -1;
int currentRoom = -1;

std::string trim(const std::string& value)
{
    size_t first = 0;
    while (first < value.size() && isspace((unsigned char) value[first])) first++;
    size_t last = value.size();
    while (last > first && isspace((unsigned char) value[last - 1])) last--;
    return value.substr(first, last - first);
}

bool readText(const char* name, std::string& out)
{
    char path[1400];
    snprintf(path, sizeof(path), "%s/randomizer/enemies/%s", re4_data_dir(), name);
    FILE* f = fopen(path, "rb");
    if (!f) return false;
    if (fseek(f, 0, SEEK_END) != 0) {
        fclose(f);
        return false;
    }
    long size = ftell(f);
    if (size < 0 || size > 1024 * 1024 || fseek(f, 0, SEEK_SET) != 0) {
        fclose(f);
        return false;
    }
    out.resize((size_t) size);
    size_t got = size > 0 ? fread(&out[0], 1, (size_t) size, f) : 0;
    fclose(f);
    return got == (size_t) size;
}

int hexValue(const std::string& value)
{
    if (value.empty()) return -1;
    int result = 0;
    for (char c : value) {
        int digit;
        if (c >= '0' && c <= '9') digit = c - '0';
        else if (c >= 'a' && c <= 'f') digit = c - 'a' + 10;
        else return -1;
        result = result * 16 + digit;
    }
    return result;
}

int listNumber(const std::string& value)
{
    if (value.size() != 8 || value.compare(0, 6, "emleon") != 0) return -1;
    int number = hexValue(value.substr(6));
    return number >= 0 && number <= 7 ? number : -1;
}

int roomNumber(const std::string& value)
{
    if (value.size() != 4 || value[0] != 'r') return -1;
    return hexValue(value.substr(1));
}

int bankNumber(const std::string& value)
{
    if (value.size() != 4 || value.compare(0, 2, "0x") != 0) return -1;
    return hexValue(value.substr(2));
}

bool moduleName(const std::string& value)
{
    return value.size() == 4 && value.compare(0, 2, "em") == 0 && hexValue(value.substr(2)) >= 0;
}

bool loadPlan(SoundPlan& plan)
{
    if (!re4_randomizer_enemy_active()) return false;
    std::string active, text;
    if (!readText("active", active) || !readText("sound-plan.txt", text)) return false;
    active = trim(active);
    if (active.empty()) return false;
    for (char c : active) {
        if (!isdigit((unsigned char) c)) return false;
    }

    bool version = false, seed = false;
    std::istringstream input(text);
    std::string line;
    while (std::getline(input, line)) {
        if (!line.empty() && line.back() == '\r') line.pop_back();
        line = trim(line);
        if (line.empty()) continue;
        std::istringstream fields(line);
        std::vector<std::string> part;
        std::string value;
        while (fields >> value) part.push_back(value);
        if (part.size() == 2 && part[0] == "version" && !version && part[1] == "1") {
            if (seed || !plan.rows.empty()) return false;
            version = true;
            continue;
        }
        if (part.size() == 2 && part[0] == "seed" && !seed) {
            if (!version || part[1] != active) return false;
            seed = true;
            continue;
        }
        if (!version || !seed || part.size() != 5) return false;
        SoundRow row;
        row.list = listNumber(part[0]);
        row.room = roomNumber(part[1]);
        row.bank = bankNumber(part[2]);
        row.module = part[3];
        if (row.list < 0 || row.room < 0 || row.bank < 0 || !moduleName(row.module)
            || (part[4] != "allow" && part[4] != "mute")) {
            return false;
        }
        row.allow = part[4] == "allow";
        for (const SoundRow& old : plan.rows) {
            if (old.list == row.list && old.room == row.room) {
                if (old.module == row.module) return false;
                if (old.bank == row.bank && old.allow != row.allow) return false;
            }
        }
        plan.rows.push_back(row);
    }
    return version && seed;
}

bool fitsOne(unsigned long long next, unsigned long long limit, unsigned int size)
{
    if (next > limit) return false;
    const unsigned long long aligned = ((unsigned long long) size + 31ULL) & ~31ULL;
    return aligned <= limit - next;
}

void noteRejected(int list, int room, int bank, bool mram, bool aram)
{
    static unsigned long long seen[16];
    const unsigned long long key = ((unsigned long long) list << 32)
        | ((unsigned long long) room << 8) | (unsigned int) bank;
    for (unsigned long long value : seen) {
        if (value == key) return;
    }
    for (unsigned long long& value : seen) {
        if (value == 0) {
            value = key;
            break;
        }
    }
    re4_log("randomizer: emleon%02d r%03x bank 0x%02x: sound bank skipped (%s%s%s budget)",
            list, room, bank, mram ? "MRAM" : "", mram && aram ? "+" : "", aram ? "ARAM" : "");
}

}  // namespace

/* readEmData selects stand-in archives by physical filename, but the deal uses logical ids. */
extern "C" const char* re4_randomizer_enemy_sound_module(const char* module)
{
    static const char* const aliases[][2] = {
        {"em46", "em16"}, {"em56", "em16"}, {"em66", "em16"},
        {"em4c", "em1c"}, {"em5c", "em1c"}, {"em6c", "em1c"},
        {"em4d", "em1d"}, {"em5d", "em1d"}, {"em6d", "em1d"},
        {"em4f", "em1f"}, {"em5f", "em1f"}, {"em6f", "em1f"},
        {"em50", "em20"}, {"em60", "em20"}, {"em70", "em20"},
    };
    if (module) {
        for (const auto& alias : aliases) {
            if (strcmp(module, alias[0]) == 0) return alias[1];
        }
    }
    return module;
}

/* Returns zero only for an experiment-allowed bank that would exceed a live allocation boundary. */
extern "C" int re4_randomizer_enemy_sound_decision(const char* module, int list, int room,
    int globalMute)
{
    if (!module || list < 0 || list > 7) return globalMute != 0;
    SoundPlan plan;
    if (!loadPlan(plan)) return globalMute != 0;
    for (const SoundRow& row : plan.rows) {
        if (row.list == list && row.room == room && row.module == module) return row.allow ? 0 : 1;
    }
    return 0;  // unlisted modules are vanilla in this enemy-list/room state
}

/* StageSet publishes the active story list/room after its sidecar has been validated. */
extern "C" void re4_randomizer_enemy_sound_context(int list, int room)
{
    currentList = list;
    currentRoom = room;
}

/* Platform DVD reads cannot include game headers; use the context published by StageSet. */
extern "C" int re4_randomizer_enemy_sound_decision_current(const char* module, int globalMute)
{
    return re4_randomizer_enemy_sound_decision(module, currentList, currentRoom, globalMute);
}

/* Returns zero only for an experiment-allowed bank that would exceed a live allocation boundary. */
extern "C" int re4_randomizer_enemy_sound_fits(int list, int room, int bank,
    unsigned long long mramNext, unsigned long long mramLimit,
    unsigned int aramNext, unsigned int aramLimit,
    unsigned int mramSize, unsigned int aramSize)
{
    SoundPlan plan;
    if (!loadPlan(plan)) return 1;
    bool allowed = false;
    for (const SoundRow& row : plan.rows) {
        if (row.list == list && row.room == room && row.bank == bank && row.allow) {
            allowed = true;
            break;
        }
    }
    if (!allowed) return 1;
    const bool mram = fitsOne(mramNext, mramLimit, mramSize);
    const bool aram = fitsOne(aramNext, aramLimit, aramSize);
    if (!mram || !aram) {
        noteRejected(list, room, bank, !mram, !aram);
        return 0;
    }
    return 1;
}

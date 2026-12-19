// Exercises the actual item hook with a controlled configuration and independent PC ticket fixtures.
#include <cstdio>
#include <cstdarg>
#include <map>
#include <string>

#include "re4_runtime.h"

static std::map<std::string, int> config;
static unsigned long long currentSeed = 1;
static const char* fixture = nullptr;
extern "C" const char* re4_data_dir(void) { return fixture; }
extern "C" void re4_log(const char*, ...) {}
extern "C" int re4_randomizer_config_int(const char* key, int fallback)
{
    std::map<std::string, int>::const_iterator found = config.find(key);
    return found == config.end() ? fallback : found->second;
}
extern "C" int re4_randomizer_config_int_idx(const char* prefix, int idx, int fallback)
{
    std::string key = std::string(prefix) + std::to_string(idx);
    return re4_randomizer_config_int(key.c_str(), fallback);
}
extern "C" unsigned long long re4_randomizer_config_seed(void) { return currentSeed; }

static int failures = 0;
static void expect(bool condition, const char* message)
{
    if (!condition) {
        if (failures < 20) std::fprintf(stderr, "FAIL: %s\n", message);
        ++failures;
    }
}
static unsigned long long hash64(unsigned long long value)
{
    value ^= value >> 33;
    value *= 0xFF51AFD7ED558CCDULL;
    value ^= value >> 33;
    value *= 0xC4CEB9FE1A85EC53ULL;
    return value ^ (value >> 33);
}
static unsigned long long worldHash(unsigned long long seed)
{
    return hash64(seed * 0x9E3779B1ULL ^ (0x103ULL << 16) ^ 0x82ULL ^ 0x17A01ULL);
}
static unsigned ticket(unsigned long long seed, unsigned ratio = 6)
{
    return (unsigned)(worldHash(seed) % (75ULL + 5ULL * ratio));
}
static bool contains(const unsigned short* ids, unsigned count, unsigned short id)
{
    for (unsigned i = 0; i < count; ++i) if (ids[i] == id) return true;
    return false;
}
static void world(int room, int area, int wait, int ctrl, int player, int extra,
    unsigned short* id, unsigned short* count)
{
    unsigned char mark = 0, effect = 0;
    re4_randomizer_item_override(room, player, extra, area, wait, ctrl, &mark, id, count, &effect);
}
int main(int argc, char** argv)
{
    // Build B method 255: consumables 0-11, ammo 12-47, C 48-54,
    // B 55-70, A 71-74, then small-money fallback for ratio value 6.
    const unsigned short supplies[] = {0x12, 0x06, 0x06, 0x06, 0x19, 0x0E, 0x01,
                                       0x02, 0x0E, 0x01, 0x02, 0x08, 0x09, 0x0A};
    const unsigned short treasureC[] = {0x57, 0x56, 0xA1};
    const unsigned short treasureB[] = {0x5F,0x60,0x61,0xB9,0xBA,0xBB,0xC7,0xC8,0xC9,0xD2,0xD3,0xD4};
    const unsigned short treasureA[] = {
        0x58,0x59,0x5A,0x5B,0x5C,0x5D,0x5E,0x70,0x71,0x77,
        0x90,0x93,0x96,0x98,0x9A,0x9B,0x9C,0xB8,0xC6,0xD1};
    std::map<unsigned short,int> treasureHits;

    config["items"] = 1;
    config["items_pc_loot"] = 1;
    config["items_pc_ratio"] = 6;
    config["items_pc_money"] = 1;
    config["items_pc_ammo_4"] = 3;
    config["items_max_ammo_4"] = 40;
    config["items_peseta_max"] = 10000;
    unsigned seen[5] = {};
    for (unsigned long long seed = 1; seed <= 12000; ++seed) {
        currentSeed = seed;
        unsigned short id = 0x04, count = 1;
        world(0x103, 0x82, 0, 0, 0, 0, &id, &count);
        unsigned t = ticket(seed);
        if (t <= 11) {
            ++seen[0];
            unsigned index = (unsigned)(hash64(worldHash(seed) ^ 0x50434C4F4F54ULL) % 14ULL);
            expect(id == supplies[index], "consumable ticket lost Build B's duplicated-entry weighting");
        } else if (t <= 47) {
            ++seen[1];
            expect(id == 0x04 && count >= 13 && count <= 40, "ammo ticket or PC amount range is wrong");
        } else if (t <= 54) {
            ++seen[2];
            expect(contains(treasureC, sizeof(treasureC) / sizeof(*treasureC), id), "common treasure ticket chose wrong pool");
        } else if (t <= 70) {
            ++seen[3];
            expect(contains(treasureB, sizeof(treasureB) / sizeof(*treasureB), id), "jewel ticket chose wrong pool");
        } else if (t <= 74) {
            ++seen[4];
            expect(contains(treasureA, sizeof(treasureA) / sizeof(*treasureA), id), "fixed treasure ticket chose wrong pool");
            if (id == 0x71) expect(count >= 1 && count <= 5, "gold-bar amount is outside PC range");
        } else {
            expect(id == 0x78 && count >= 10 && count <= 99, "small-money fallback or amount is wrong");
        }
        unsigned short againId = 0x04, againCount = 1;
        world(0x103, 0x82, 0, 0, 0, 0, &againId, &againCount);
        expect(id == againId && count == againCount, "same seed and setting gave a different item");
    }
    for (unsigned i = 0; i < 5; ++i) expect(seen[i] > 0, "a PC category was never tested");
    for (currentSeed = 1; currentSeed <= 16000; ++currentSeed) {
        unsigned short id = 4, count = 1;
        world(0x103, 0x82, 0, 0, 0, 0, &id, &count);
        ++treasureHits[id];
    }
    for (auto id : treasureA) expect(treasureHits[id] > 0, "missing rare treasure");
    for (auto id : treasureB) expect(treasureHits[id] > 0, "missing jewel");
    for (auto id : treasureC) expect(treasureHits[id] > 0, "missing common treasure");
    if (!failures) std::puts("Build B treasure coverage: 20 rare, 12 jewels, 3 common");



    // Magnum entries are weighted 27:3 against a starting handgun at default bonus.
    config["items_pc_ammo_0"] = 27;
    config["items_max_ammo_0"] = 15;
    unsigned magnumHits = 0, handgunHits = 0;
    for (unsigned long long seed = 1; seed <= 6000; ++seed) {
        if (ticket(seed) < 12 || ticket(seed) > 47) continue;
        currentSeed = seed;
        unsigned short id = 0x04, count = 1;
        world(0x103, 0x82, 0, 0, 0, 0, &id, &count);
        unsigned roll = (unsigned)(hash64(worldHash(seed) ^ 0x50434C4F4F54ULL) % 30ULL);
        if (roll < 3) {
            ++handgunHits;
            expect(id == 0x04 && count >= 13 && count <= 40, "handgun weight or amount is wrong");
        } else {
            ++magnumHits;
            expect(id == 0x00 && count >= 5 && count <= 15, "magnum weight or amount is wrong");
        }
    }
    expect(magnumHits > handgunHits * 7 && handgunHits > 0, "ammo weighting did not favor magnums");
    config["items_pc_ammo_0"] = 0;

    // Special ammo maxima follow GameCube weapon identities despite legacy UI labels.
    config["items_pc_ammo_4"] = 0;
    config["items_max_ammo_26"] = 80;  // legacy Chicago setting
    config["items_max_ammo_106"] = 15; // legacy Handcannon setting
    for (unsigned short ammo : {static_cast<unsigned short>(0x1A), static_cast<unsigned short>(0x6A)}) {
        config[std::string("items_pc_ammo_") + std::to_string(ammo)] = 1;
        for (unsigned long long seed = 1; seed <= 500; ++seed) {
            if (ticket(seed) < 12 || ticket(seed) > 47) continue;
            currentSeed = seed;
            unsigned short id = 0x04, count = 1;
            world(0x103, 0x82, 0, 0, 0, 0, &id, &count);
            expect(id == ammo && (ammo == 0x1A ? (count >= 5 && count <= 15)
                                               : (count >= 26 && count <= 80)),
                   "special-weapon ammo uses the wrong maximum");
        }
        config[std::string("items_pc_ammo_") + std::to_string(ammo)] = 0;
    }

    // Build B method 258 inserts one small-money entry if no weapon contributes ammo.
    // That nonempty fallback wins even the overlapping tickets 45-47.
    config["items_pc_ammo_4"] = 0;
    for (unsigned long long seed = 1; seed <= 3000; ++seed) {
        currentSeed = seed;
        unsigned short id = 0x04, count = 1;
        world(0x103, 0x82, 0, 0, 0, 0, &id, &count);
        unsigned t = ticket(seed);
        if (t >= 12 && t <= 47) expect(id == 0x78, "empty weapon-ammo pool did not use PC money entry");
    }

    // Story keys, script-owned rooms, special-trigger items, Ashley and extra modes remain untouched.
    const int cases[][7] = {
        {0x103, 0, 0, 0, 0, 0x3B, 1}, {0x101, 0, 0, 0, 0, 0x04, 1},
        {0x103, 0, 0x10, 0, 0, 0x04, 1}, {0x103, 0, 0x40, 0, 0, 0x04, 1},
        {0x103, 0, 0, 1, 0, 0x04, 1}, {0x103, 0, 0, 0, 1, 0x04, 1},
        {0x103, 0, 0, 0, 0, 0x89, 1}, {0x103, 0, 0, 0, 0, 0x8A, 1},
        {0x103, 0, 0, 0, 0, 0xA2, 1}, {0x305, 0, 0, 0, 0, 0xA1, 1},
        {0x306, 0, 0, 0, 0, 0xA1, 1}
    };
    currentSeed = 42;
    for (const auto& c : cases) {
        unsigned short id = (unsigned short)c[5], count = (unsigned short)c[6];
        world(c[0], 0x82, c[1], c[2], c[3], c[4], &id, &count);
        expect(id == c[5] && count == c[6], "protected pickup was modified");
    }

    // Only actual, individually inspected USA-disc Emerald locations are eligible.
    const int eligible[][2] = {{0x301, 0x88}, {0x318, 0x81}, {0x31A, 0x83}};
    config["items_pc_loot"] = 1;
    for (const auto& spot : eligible) {
        bool changed = false;
        for (unsigned long long seed = 1; seed <= 200; ++seed) {
            currentSeed = seed;
            unsigned short id = 0xA1, count = 1;
            world(spot[0], spot[1], 0, 0, 0, 0, &id, &count);
            if (id != 0xA1) changed = true;
            id = 0xA1; count = 1;
            world(spot[0], spot[1] + 1, 0, 0, 0, 0, &id, &count);
            expect(id == 0xA1, "unreviewed fixed treasure area was modified");
            id = 0xA1; count = 1;
            world(spot[0], spot[1], 0, 0x10, 0, 0, &id, &count);
            expect(id == 0xA1, "special-triggered fixed treasure was modified");
        }
        expect(changed, "reviewed fixed treasure never entered PC loot selection");
        config["items_pc_loot"] = 0;
        unsigned short id = 0xA1, count = 1;
        world(spot[0], spot[1], 0, 0, 0, 0, &id, &count);
        expect(id == 0xA1, "PC-off changed a previously protected fixed treasure");
        config["items_pc_loot"] = 1;
    }
    const int protectedBoxes[][2] = {{0x305, 0x86}, {0x306, 0x80}};
    for (const auto& spot : protectedBoxes) {
        unsigned short id = 0xA1, count = 1;
        world(spot[0], spot[1], 0, 0, 0, 0, &id, &count);
        expect(id == 0xA1, "script-controlled treasure box was modified");
    }

    // The smallest supported money limit must also bound the gold-bar outcome.
    config["items_peseta_max"] = 500;
    for (unsigned long long seed = 1; seed <= 12000; ++seed) {
        currentSeed = seed;
        unsigned short id = 0x04, count = 1;
        world(0x103, 0x82, 0, 0, 0, 0, &id, &count);
        if (id == 0x71) expect(count * 1000 <= 500, "gold-bar money exceeded the configured cap");
        if (id == 0x78) expect(count * 10 <= 500, "small money exceeded the configured cap");
    }
    config["items_peseta_max"] = 10000;

    // Build B 258 filters Magnum after constructing the ammo pool. With only
    // Magnum left, tickets 45-47 fall through to common treasure (method 255).
    config["items_pc_ammo_0"] = 27;
    for (int handgun : {0, 3}) {
        config["items_pc_ammo_4"] = handgun;
        for (currentSeed = 1; currentSeed <= 2000; ++currentSeed) {
            unsigned t = ticket(currentSeed);
            if (t < 12 || t > 47) continue;
            unsigned short id = 4, count = 1;
            world(0x103, 0x82, 1, 0, 0, 0, &id, &count);
            if (handgun) expect(id == 4, "held ammo did not exclude Magnum");
            else if (t >= 45) expect(contains(treasureC, 3, id), "empty held pool overlap");
            else expect(id == 0x78, "empty held pool money");
        }
    }
    config["items_pc_ammo_0"] = 0;
    config["items_pc_ammo_4"] = 0;
    // Snake replacement remains separate from regular held supplies.
    for (unsigned long long seed = 1; seed <= 500; ++seed) {
        currentSeed = seed;
        for (unsigned short original : {static_cast<unsigned short>(0x1000)}) {
            unsigned short oldId = original, oldCount = 1, newId = original, newCount = 1;
            config["items_pc_loot"] = 0;
            world(0x103, 0x82, 1, 0, 0, 0, &oldId, &oldCount);
            config["items_pc_loot"] = 1;
            world(0x103, 0x82, 1, 0, 0, 0, &newId, &newCount);
            expect(oldId == newId && oldCount == newCount, "PC mode changed legacy snake replacement");
        }
    }

    // Missing mode key and explicit OFF have identical legacy output.
    for (unsigned long long seed = 1; seed <= 200; ++seed) {
        currentSeed = seed;
        unsigned short oldId = 0x04, oldCount = 1, offId = 0x04, offCount = 1;
        config.erase("items_pc_loot");
        world(0x103, 0x82, 0, 0, 0, 0, &oldId, &oldCount);
        config["items_pc_loot"] = 0;
        world(0x103, 0x82, 0, 0, 0, 0, &offId, &offCount);
        expect(oldId == offId && oldCount == offCount, "explicit OFF differs from old sidecars");
    }

    // The existing crate-snake replacement stays separate from PC regular loot,
    // including inside the two scripted chest rooms.
    config["items_pc_ammo_4"] = 3;
    config["items_replace_snakes"] = 1;
    for (unsigned long long seed = 1; seed <= 300; ++seed) {
        currentSeed = seed;
        for (int room : {0x305, 0x306}) {
            unsigned short snake = 0x1000, snakeCount = 1;
            config["items_replace_snakes"] = 1;
            config["items_pc_loot"] = 1;
            world(room, 0x82, 2, 0, 0, 0, &snake, &snakeCount);
            expect(snake != 0x1000 && snakeCount > 0, "crate snakes were not replaced");

            unsigned short offId = 0x1000, offCount = 1, onId = 0x1000, onCount = 1;
            config["items_replace_snakes"] = 0;
            config["items_pc_loot"] = 0;
            world(room, 0x82, 2, 0, 0, 0, &offId, &offCount);
            config["items_pc_loot"] = 1;
            world(room, 0x82, 2, 0, 0, 0, &onId, &onCount);
            expect(offId == 0x1000 && onId == 0x1000 && onCount == 1,
                   "PC world loot changed a scripted chest with snake replacement off");
        }
    }

    // The opt-in setting must not change ordinary enemy drops.
    config["items_enemy_drops"] = 1;
    config["items_enemy_drop_pct"] = 100;
    for (unsigned long long seed = 1; seed <= 200; ++seed) {
        currentSeed = seed;
        unsigned short beforeId = 0, beforeCount = 0, afterId = 0, afterCount = 0;
        config["items_pc_loot"] = 0;
        int before = re4_randomizer_enemy_drop(0x103, 0x10, 0, 3, &beforeId, &beforeCount);
        config["items_pc_loot"] = 1;
        int after = re4_randomizer_enemy_drop(0x103, 0x10, 0, 3, &afterId, &afterCount);
        expect(before == after && beforeId == afterId && beforeCount == afterCount, "PC loot changed enemy drops");
    }
    if (argc >= 2) {
        const bool exchanged = argc == 3 && std::string(argv[2]) == "swap";
        fixture = argv[1];
        config["items_key_items"] = 1;
        auto ashley = [](int room, int slot, unsigned short id, int ctrl, int player=1, int extra=0) {
            unsigned short count = 1;
            unsigned char mark = 0, effect = 0;
            re4_randomizer_item_override(room, player, extra, slot, 0, ctrl, &mark, &id, &count, &effect);
            return id;
        };
        const std::string mode = argc == 3 ? argv[2] : "";
        int target = mode == "drawer" ? 0x80 : mode == "far" ? 0x8B : 0x82;
        expect(ashley(0x20D,target,0x56,0)==0x56, "occupied tablet destination");
        expect(ashley(0x20D,target,0x57,0)==0x1D, "Ashley tablet destination");
        expect(ashley(0x20E,0x89,0x1D,0)==0x57, "Ashley tablet source");
        expect(ashley(0x20D,0x85,15,2)==15, "crest display");
        expect(ashley(0x20E,0x80,15,2)==(exchanged ? 0x39 : 15), "crest event");
        expect(ashley(0x20E,0x85,0x39,4)==(exchanged ? 15 : 0x39), "Serpent chest");
        expect(ashley(0x20E,0x80,15,4)==15, "incorrect statue flags");
        expect(ashley(0x20E,0x85,0x39,4,0)==0x39, "Leon statue exclusion");
        expect(ashley(0x20E,0x80,15,2,1,1)==15, "extra statue exclusion");
        expect(ashley(0x20E,0x85,15,4)==15, "repeated statue setup");
        expect(ashley(0x20D,target,0x57,0,0)==0x57, "Leon tablet exclusion");
        expect(ashley(0x20D,target,0x57,0,1,1)==0x57, "extra mode exclusion");
        config["items_key_items"] = 0;
        expect(ashley(0x20D,target,0x57,0)==0x57, "disabled tablet");
        config["items_enemy_drop_pct"] = 0;
        unsigned short reward = 0, amount = 0;
        auto drop = [&](int room, int slot, int type) {
            return re4_randomizer_enemy_drop(room, 0x1E, type, slot, &reward, &amount);
        };
        expect(drop(0x305, 0xBC, 14) == 1 && reward == 0x83 && amount == 1,
               "Storage Card must override zero random drop chance");
        expect(drop(0x305, 0xBD, 14) == -1, "wrong enemy received Storage Card");
        expect(drop(0x306, 0xBC, 14) == -1, "wrong room received Storage Card");
        expect(drop(0x305, 0xBC, 6) == 0, "protected type accepted override");
        config["items_enemy_drops"] = 0;
        expect(drop(0x305, 0xBC, 14) == 0, "disabled enemy drops accepted override");
        config["items_enemy_keys"] = 1;
        config["items_key_items"] = 1;
        expect(drop(0x305, 0xBC, 14) == 1 && reward == 0x83 && amount == 1,
               "explicit key lost when ordinary rolls disabled");
        expect(drop(0x305, 0xBD, 14) == 0, "ordinary rolls unexpectedly enabled");
        config["items_enemy_drops"] = 1;
        config["items"] = 0;
        expect(drop(0x305, 0xBC, 14) == 0, "disabled items accepted override");
    }
    if (failures) {
        std::fprintf(stderr, "%d PC loot checks failed\n", failures);
        return 1;
    }
    std::puts("PC regular loot hook: ticket, fallback, protection and enemy-drop checks passed");
    return 0;
}

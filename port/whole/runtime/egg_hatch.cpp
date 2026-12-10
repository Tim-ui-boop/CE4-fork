/* Egg Surprise (True Randomizer, patch 0291): a thrown white egg that breaks on the
 * ground rolls 50/50 - either 1-3 enemies hatch at the splat spot, or one standard
 * loot drop appears there. Vanilla behaviour everywhere else.
 *
 * Enemy choice is loaded-first: candidates are the not-currently-live entries of
 * the room's own enemy list for the current stage/room (the same records the
 * room-start spawner uses), excluding the ids the game treats as partner/parasite
 * back-spawns, Ashley (3/5), player stand-ins (0x2E-0x31 own the player archives),
 * scripted-only and object kinds, plus the egg-layer bird (0x24, already covered by
 * the 0x1000 crate-snake rule). Loaded entries hatch by reviving them through
 * EmSetFromList2 with the death check off (the room-script respawn path): a plain
 * EmSetEvent copy of an already-created entry is refused by the game once the
 * original has been created or killed, which is why hatches used to die for good
 * once the room's originals were all dead. Only when the room has no loaded
 * candidate do we pull a fresh type from the small safe pool below (which
 * includes, by explicit request, Krauser human 0x39 type 0/1, Krauser mutated
 * 0x39 type 2 and Verdugo 0x2C). At most one fresh (not-yet-loaded) module is
 * pulled per egg, because the game keeps only four enemy modules loaded at once
 * (EmReadModule[4]); pulling a second fresh kind would evict the first spawn's
 * archive mid-room. A hatch that cannot place any enemy falls back to loot, so
 * an egg never fizzles to nothing.
 *
 * Spawning uses the game's own spawners (EmSetFromList2 for revived list entries,
 * EmSetEvent for fresh pulls - as the crow/chicken egg layer ITA 0x1000 and room
 * scripts do), with the entry's room fields normalised to the current stage/room.
 * Loot uses SceAtCreateItemAt, the enemy death-drop routine. Guards mirror
 * randomizer_items.cpp: never in Ashley's segment, never in extra modes, never
 * when the feature is off. Gold/brown eggs (0x09/0x0A) and eggs eaten from the
 * case never reach here - only a thrown white egg breaks.
 */

#include "types.h"
#include "global.h"
#include "em.h"
#include "em_set.h"
#include "player.h"
#include "vec.h"
#include "item.h"
#include "sce_at.h"
#include "rnd.h"

#include <math.h>
#include <string.h>

extern "C" int re4_randomizer_config_int(const char* key, int fallback);
extern "C" void re4_log(const char* fmt, ...);

namespace {

struct HatchPick {
    unsigned char id;
    unsigned char type;
    unsigned short hp;
    int listNo; // live ESL index for room picks (-1 for fresh-pool picks)
};

/* Standard drop pool: the same safe supply/treasure set as randomizer_items.cpp's
 * kEnemyDropPool (strictly non-item_save so uncollected drops despawn normally). */
const struct {
    unsigned short id;
    unsigned short num;
} kEggLootPool[] = {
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

/* Fresh-pull pool, used only when the room has no loaded candidate. Health values
 * are each enemy's normal story health (dealer base HP, EnemyShuffle POOL):
 * basic families stage-scaled by difficulty inside the game as usual; elites and
 * the two requested bosses keep their scripted boss health. */
const HatchPick kFreshPool[] = {
    {0x12, 0, 700},   // Village Ganado
    {0x13, 0, 700},   // Village Ganado (axe variant)
    {0x1B, 7, 1000},  // Castle Zealot
    {0x1D, 14, 1000}, // Island Soldier
    {0x22, 0, 600},   // Colmillos dog
    {0x12, 3, 1200},  // Dr. Salvador
    {0x16, 11, 1200}, // Bella Sister
    {0x1B, 10, 1200}, // Garrador
    {0x36, 0, 1000},  // Regenerator
    {0x36, 2, 1000},  // Iron Maiden
    {0x3C, 0, 1000},  // Armadura
    {0x20, 22, 3000}, // Super Salvador
    {0x2B, 0, 4000},  // El Gigante
    {0x39, 0, 3000},  // Krauser (human, ruins stalker)
    {0x39, 1, 3000},  // Krauser (human, second battle)
    {0x39, 2, 3000},  // Krauser (mutated arm)
    {0x2C, 0, 3000},  // Verdugo
};

const int kMaxAlive = 24; // never hatch into a crowded fight

bool hatchEligibleId(int id)
{
    if (id < 0x10 || id > 0x3F) return false;
    if (id == 0x24) return false; // crow/chicken egg layer: crate snakes, not an egg hatch
    /* Player stand-in costume archives own 0x2E..0x31 (Ada/HUNK/Krauser/Wesker
     * player modules): swappable player data, never an enemy spawn target. */
    if (id >= 0x2E && id <= 0x31) return false;
    /* Back-spawned kinds (partner 0xF, parasite 0x25) are created at the back of
     * the enemy pool by the room spawner; an egg hatch must not strand them. */
    if (id == 0xF || id == 0x25) return false;
    return true;
}

bool stageRoomNow()
{
    return pG->pl_type != 1
        && !SysFlagChk(pG, SYS_OMAKE_ADA_GAME)
        && !SysFlagChk(pG, SYS_OMAKE_ETC_GAME);
}

int aliveEnemyCount()
{
    int n = 0;
    for (u32 i = 0; i < EmMgr.getArrayNum(); i++) {
        cEm* e = EmMgr.at(i);
        if (e->isAlive() && e->id >= 0x10 && e->id <= 0x3F) n++;
    }
    return n;
}

/* Revive one room-list enemy (EmSetFromList2 with chkDead off, the room-script
 * respawn path) at the splat spot: the list entry moves to the spot and faces
 * the player, then the spawn runs. */
bool placeEgg(Vec* pos, const HatchPick& pick, float angY)
{
    EM_LIST d;
    memset(&d, 0, sizeof(d));
    d.be_flag = 1; // alive flag (EmSetEvent sets be_flag = 7 itself)
    d.id = pick.id;
    d.type = pick.type;
    d.set = 0;
    d.flag = 1; // the 0x1000 egg-layer precedent: plain flag words
    d.hp = pick.hp;
    d.Character = 0;
    d.pos[0] = (s16)(pos->x / 10.0f);
    d.pos[1] = (s16)(pos->y / 10.0f);
    d.pos[2] = (s16)(pos->z / 10.0f);
    d.rot[1] = (s16)(angY * 57.295776f) * 0x8000 / 360;
    d.room = (u16)((pG->stage_no << 8) | pG->room_no);
    d.Guard_r = 1;
    cEm* em = EmSetEvent(&d);
    if (em == 0 || em == errEm) {
        re4_log("EggSurprise: spawn failed id=0x%02x type=%d", (unsigned) pick.id, (int) pick.type);
        return false;
    }
    return true;
}

bool reviveEgg(Vec* pos, const HatchPick& pick, float angY)
{
    EM_LIST* d = &pG->Em_list[pick.listNo];
    d->pos[0] = (s16)(pos->x / 10.0f);
    d->pos[1] = (s16)(pos->y / 10.0f);
    d->pos[2] = (s16)(pos->z / 10.0f);
    d->rot[1] = (s16)(angY * 57.295776f) * 0x8000 / 360;
    d->be_flag &= ~2; // room scripts go through EmSetFromList2, which refuses set entries
    cEm* em = EmSetFromList2(pick.listNo, 0);
    if (em == 0 || em == errEm) {
        re4_log("EggSurprise: revive failed list=%d id=0x%02x type=%d",
                pick.listNo, (unsigned) pick.id, (int) pick.type);
        return false;
    }
    EmListSetAlive(pick.listNo, 1);
    return true;
}

bool hatchAt(Vec* pos, const HatchPick& pick, float angY)
{
    return pick.listNo >= 0 ? reviveEgg(pos, pick, angY) : placeEgg(pos, pick, angY);
}

void dropEggLoot(Vec* pos)
{
    const int n = (int)(sizeof(kEggLootPool) / sizeof(kEggLootPool[0]));
    int i = (int)(Rnd() % n);
    SceAtCreateItemAt(pos, (ITEM_ID)kEggLootPool[i].id, kEggLootPool[i].num, -1, -1, 0, -1);
}

void eggHatch(Vec* pos)
{
    if (!stageRoomNow()) return;
    if (re4_randomizer_config_int("egg_surprise", 0) == 0) return;

    /* Egg tie length: the first Rnd() call after a throw feeds the splat sound
     * variation (SndCall 6); the hatch roll is the next pair, kept deterministic
     * inside the game's single-stream RNG. Rnd() % 100 is the game's own idiom
     * (RandomItemCk rolls r = Rnd() % 100). */
    int roll = (int)(Rnd() % 100);
    if (roll >= 50) {
        dropEggLoot(pos);
        return;
    }

    int want = 1 + (int)(Rnd() % 3);
    if (aliveEnemyCount() + want > kMaxAlive) want = kMaxAlive - aliveEnemyCount();
    if (want <= 0) {
        dropEggLoot(pos);
        return;
    }

    /* Loaded candidates: the not-currently-live entries of this room's
     * enemy list for the current stage/room. Scraped from the live list, so
     * enemy-randomizer rooms hatch their dealt enemies. Entries already created
     * by the room start (be_flag bit1 set) or killed earlier are revived where
     * they lie - the only spawn the game still accepts for them. */
    HatchPick cands[32];
    int ncand = 0;
    s16 wantRoom = (s16)((pG->stage_no << 8) | pG->room_no);
    for (int i = 0; i < 256 && ncand < 32; i++) {
        EM_LIST* e = &pG->Em_list[i];
        if (e->id == 0 || (e->room & 0xFF00) != (wantRoom & 0xFF00) || (e->room & 0xFF) != (wantRoom & 0xFF)) continue;
        if (!hatchEligibleId(e->id)) continue;
        /* Entries with a live enemy already created from them are not candidates:
         * EmSetFromList2 refuses those anyway, and reviving a live one would
         * teleport it. Fresh spawns carry emset_no 0xFF and never match. */
        bool taken = false;
        for (u32 w = 0; w < EmMgr.getArrayNum(); w++) {
            cEm* em = EmMgr.at(w);
            if (em->isAlive() && em->emset_no == (u8) i) { taken = true; break; }
        }
        if (taken) continue;
        cands[ncand].id = e->id;
        cands[ncand].type = e->type;
        cands[ncand].hp = e->hp ? e->hp : 1000;
        cands[ncand].listNo = i;
        ncand++;
    }

    /* Facing the player, like the room spawner faces its placements (rot * kr). */
    float dx = pPL ? pPL->pos.x - pos->x : 0.0f;
    float dz = pPL ? pPL->pos.z - pos->z : 0.0f;
    float angY = (dx == 0.0f && dz == 0.0f) ? 0.0f : atan2f(dx, dz);

    int placed = 0;
    bool freshModulePulled = false;
    for (int k = 0; k < want; k++) {
        /* Small deterministic radial offset so 2-3 hatches do not stack. */
        Vec spot = *pos;
        if (k > 0) {
            float a = angY + (k == 1 ? 2.1f : -2.1f);
            spot.x += sinf(a) * 120.0f;
            spot.z += cosf(a) * 120.0f;
        }
        if (ncand > 0) {
            for (int tries = 0; tries < 4 && placed < k + 1; tries++) {
                int at = (int)(Rnd() % ncand);
                if (hatchAt(&spot, cands[at], angY)) placed++;
            }
            continue;
        }
        if (!freshModulePulled) {
            int at = (int)(Rnd() % (int)(sizeof(kFreshPool) / sizeof(kFreshPool[0])));
            if (placeEgg(&spot, kFreshPool[at], angY)) {
                placed++;
                freshModulePulled = true;
            }
        }
        /* A second fresh kind would evict the first spawn's module archive;
         * further slots in this egg repeat the loaded kind if one exists. */
        else if (ncand > 0) {
            int at = (int)(Rnd() % ncand);
            if (hatchAt(&spot, cands[at], angY)) placed++;
        }
    }

    /* A hatch that placed nothing becomes loot - an egg never just fizzles. */
    if (placed == 0) dropEggLoot(pos);
}

}  // namespace

/* Called by patch 0291 from cObjEgg::explode() after the vanilla splat (effect,
 * sound and the 0x19 hit check all run first, exactly as released). White eggs
 * only: the caller passes the thrown item's weapon_no-derived type, and only the
 * white egg (weapon_no 0x19, obj type 3) hatches. */
extern "C" void re4_egg_hatch(Vec* pos, int eggType)
{
    if (eggType != 3) return; // 3 = white egg (pl_grenade itemThrow type 3..5)
    eggHatch(pos);
}

/* Egg Surprise (True Randomizer, patch 0291): a thrown white egg that breaks on the
 * ground rolls 40% enemies / 40% loot / 20% lit dynamite - either 1-3 enemies hatch
 * at the splat spot, one short-lived loot drop appears there, or a lit dynamite
 * (cEmWep BombThrow, a randomized 1-2 second fuse measured against the live
 * frame rate, Timer3-marked 9000-unit blast - see the emwep/em_sub hunks of
 * patch 0291) drops a little way in front of the player. While the feature is on,
 * the grenade/egg throw motion also plays at double speed (re4_egg_throw_begin /
 * _end below), so eggs and grenades can be thrown twice as fast. Vanilla
 * behaviour everywhere else.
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
 * once the room's originals were all dead. Only kinds whose module is already
 * loaded (or that fit a free one of the four EmReadModule slots) are ever picked:
 * the game loads at most four enemy kinds at once, and spawning a fifth silently
 * fails - blind picking used to waste most hatch rolls that way. Only when the
 * room has no loaded candidate do we pull a fresh type from the small safe pool
 * below (which includes, by explicit request, Krauser human 0x39 type 0/1,
 * Krauser mutated 0x39 type 2 and Verdugo 0x2C). At most one fresh
 * (not-yet-loaded) module is pulled per egg, because the game keeps only four
 * enemy modules loaded at once (EmReadModule[4]); pulling a second fresh kind
 * would evict the first spawn's archive mid-room. A hatch that cannot place any
 * enemy falls back to loot, so an egg never fizzles to nothing.
 *
 * Spawning uses the game's own spawners (EmSetFromList2 for revived list entries,
 * EmSetEvent for fresh pulls - as the crow/chicken egg layer ITA 0x1000 and room
 * scripts do), with the entry's room fields normalised to the current stage/room.
 * Loot uses SceAtCreateItemAt, the enemy death-drop routine, then is converted to
 * the game's short-lived drop expiry (disappear_timer 6 = 3 seconds) and its
 * persistent room-save record is cleared, so unpicked egg loot cannot pile up in
 * vanilla item-save slots. Guards mirror
 * randomizer_items.cpp: never in Ashley's segment, never in extra modes, never
 * when the feature is off. Gold/brown eggs (0x09/0x0A) and eggs eaten from the
 * case never reach here - only a thrown white egg breaks.
 */

#include "types.h"
#include "global.h"
#include "em.h"
#include "em_set.h"
#include "emwep.h"
#include "player.h"
#include "vec.h"
#include "item.h"
#include "sce_at.h"
#include "atari.h"
#include "snd.h"
#include "rnd.h"
#include "read.h"

#include <math.h>
#include <string.h>

#include "re4_runtime.h"  // Room Capture (patch 0292): read-only journal hooks
#include <time.h>

extern "C" int re4_randomizer_config_int(const char* key, int fallback);
extern "C" void re4_log(const char* fmt, ...);
extern "C" void re4_add_frame_hook(void (*hook)(unsigned)); /* port/whole/runtime/pad.cpp */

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
    /* Already hatched by an earlier slot of this same egg (or the room's own
     * spawner got there first): taken, not failed - retry another pick silently. */
    for (u32 w = 0; w < EmMgr.getArrayNum(); w++) {
        cEm* em = EmMgr.at(w);
        if (em->isAlive() && em->emset_no == (u8) pick.listNo) return true;
    }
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
    int no = SceAtCreateItemAt(pos, (ITEM_ID)kEggLootPool[i].id, kEggLootPool[i].num, -1, -1, 0, -1);
    if (no < 0) return;

    /* Egg loot must not become a persistent room item. SceAtCreateItemAt gives
     * save-backed ids a room save record (and only non-save ids the normal
     * 61-half-second expiry); convert this drop to a 3-second expiry instead:
     * timer 6 counts in half-seconds, and the disappear effect starts at 6,
     * so the record is removed before room transitions / slot exhaustion.
     * Clearing the save record frees the vanilla save slot this loot claimed. */
    SCE_AT_DATA* at = SceAtPtr(no);
    if (at == 0 || at->id != SCEAT_ID_ITEM) return;
    SCE_AT_DATA_ITEM& it = ((SCE_AT_ITEM*) at)->item;
    if ((it.ctrl_flag & 8) && it.save_no >= 0 && it.save_no < 0x100) {
        memset(&pG->item_save[it.save_no], 0, sizeof(ITEM_SAVE_WORK));
        it.save_no = -1;
    }
    it.ctrl_flag &= ~8;
    it.ctrl_flag |= 0x20;
    it.disappear_timer = 6; /* six half-seconds = 3 seconds in the item tick */
}

/* The game keeps four enemy modules loaded (EmReadModule[4]); a spawn whose kind
 * is neither loaded nor fittable into a free slot fails silently. Egg picks are
 * filtered through this so rolls are never wasted on unspawnable kinds. */
bool moduleLoaded(int id)
{
    for (int i = 0; i < 4; i++) {
        if (EmReadModule[i].pData != 0 && EmReadModule[i].id == (u16) id) return true;
    }
    return false;
}

bool moduleSlotFree()
{
    for (int i = 0; i < 4; i++) {
        if (EmReadModule[i].pData == 0) return true;
    }
    return false;
}

bool hatchableId(int id)
{
    return moduleLoaded(id) || moduleSlotFree();
}

/* Live game frames-per-second, measured once a second from Frame_cnt against
 * the monotonic clock (the port's 60 FPS mode runs two game frames per display
 * frame, so any hardcoded frame count is wrong in one mode or the other - the
 * 9-30 frame fuse measured 0.3-0.5 s on the phone with 60 FPS on). The frame
 * hook updates it; until the first full second is measured the game's native
 * 30 fps is assumed. */
long long eggNowNs()
{
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (long long) ts.tv_sec * 1000000000LL + ts.tv_nsec;
}

int gEggFps = 30;
long long gEggFpsT0 = 0;
u32 gEggFpsC0 = 0;

void eggFpsHook(unsigned)
{
    long long now = eggNowNs();
    u32 cnt = pG ? pG->Frame_cnt : 0;
    if (gEggFpsT0 == 0) {
        gEggFpsT0 = now;
        gEggFpsC0 = cnt;
        return;
    }
    long long dt = now - gEggFpsT0;
    if (dt >= 1000000000LL) {
        float fps = (float) (cnt - gEggFpsC0) * 1.0e9f / (float) dt;
        int rounded = (int) (fps + 0.5f);
        if (rounded >= 15 && rounded <= 240) gEggFps = rounded;
        gEggFpsT0 = now;
        gEggFpsC0 = cnt;
    }
}

bool gEggFpsHooked = false;

void ensureEggFpsHook()
{
    if (!gEggFpsHooked) {
        gEggFpsHooked = true;
        re4_add_frame_hook(eggFpsHook);
    }
}

/* Frames for a random 1.0-2.0 second fuse at the measured frame rate. */
int eggFuseFrames()
{
    int lo = gEggFps;            /* 1.0 s */
    int hi = gEggFps * 2;        /* 2.0 s */
    if (hi <= lo) return lo > 0 ? lo : 30;
    return lo + (int) (Rnd() % (hi - lo + 1));
}

/* The lit-dynamite outcome: the Ganado dynamite model (archive entries 0xA2/0xA3
 * of module 0x12, the pair em10MakeWeapon type 9 uses) as a cEmWep, thrown with
 * the game's own BombThrow at a randomized 1-2 second fuse (converted from the
 * measured live frame rate, so it is 1-2 seconds at both 30 and 60 fps) and
 * marked in Timer3 so patch 0291's emwep hunk blasts it
 * at 9000 (and em_sub's wider reach lets the player feel it). It spawns a
 * little way in front of the player (along the aim, player -> splat) and a
 * little above the floor, and falls visibly to the ground. The module is
 * loaded on demand (a free slot is required; with all four slots full this
 * outcome falls back to loot). A failed spawn falls back to loot like a failed
 * hatch. */
bool placeEggDynamite(Vec* pos)
{
    ensureEggFpsHook();
    /* Module 0x12 on demand: already loaded, or fit it into a free slot. With
     * all four slots taken the game's own loader returns NULL - fall back. */
    if (!moduleLoaded(0x12) && !moduleSlotFree()) {
        re4_log("EggSurprise: dynamite skipped, no free enemy module slot");
        re4_capture_egg_dynamite(0, 0, 0, pos->x, pos->y, pos->z);
        return false;
    }
    void* arcData = EmReadSearch(0x12, 0, 0);
    if (arcData == 0) {
        re4_log("EggSurprise: dynamite skipped, Ganado module 0x12 could not load");
        re4_capture_egg_dynamite(0, 0, 0, pos->x, pos->y, pos->z);
        return false;
    }
    PlArc* arc = (PlArc*) arcData;

    /* A little way in front of the player, along the aim (player -> splat: the
     * direction the egg was thrown, always current at hatch time, unlike the
     * player matrix which the throw may not have refreshed yet), and a little
     * above the floor, so it visibly falls. Falls back to the splat spot when
     * there is no usable aim direction. */
    Vec spawn = *pos;
    if (pPL != 0) {
        float dx = pos->x - pPL->pos.x;
        float dz = pos->z - pPL->pos.z;
        float fl = dx * dx + dz * dz;
        if (fl > 10000.0f) {
            fl = 1.0f / sqrtf(fl);
            dx *= fl;
            dz *= fl;
            spawn.x = pPL->pos.x + dx * 800.0f;
            spawn.z = pPL->pos.z + dz * 800.0f;
            spawn.y = pPL->pos.y;
        }
    }
    f32 floorY = SatMgr.getFloor(&spawn, 0, 0.0f, 100000.0f, 0);
    if (floorY > -100000.0f && floorY < spawn.y + 600.0f) spawn.y = floorY + 500.0f;

    Vec rot = {0.0f, 0.0f, 0.0f};
    cEmWep* wep = SetWeapon(PL_ARC_PTR(arc, 0xA2), PL_ARC_PTR(arc, 0xA3), &spawn, &rot, 0);
    if (wep == 0) {
        re4_log("EggSurprise: dynamite spawn failed");
        re4_capture_egg_dynamite(0, 0, 0, pos->x, pos->y, pos->z);
        return false;
    }
    FREE_EMWEP* w = EMWEP_WK(wep);
    /* The bomb-throw ticking and explosion sounds key off pEm_old (the thrower):
     * the player stands in for the Ganado who would have thrown it. Without a
     * thrower BombThrow stays silent - the "unlit" dynamite from the logs. */
    w->pEm_old = pPL;
    /* A small pop so it tumbles the last little way to the floor. */
    Vec spd = {0.0f, 25.0f, 0.0f};
    int fuse = eggFuseFrames(); /* 1-2 seconds at the measured frame rate */
    wep->setBombThrow(&spd, fuse);
    w->Timer3 = 0xE66; /* patch 0291's big-blast mark */
    w->pEm_old = pPL;  /* setBombThrow keeps an owner only if one was parented; restore */

    /* Lit-fuse presentation, exactly as a dynamite Ganado's ignition does it
     * (em10_R1_BombIgnition / EM10_BOMB_FIRE_EFFECT): the fuse flame and smoke
     * effects plus the ignition sound. be_flag bit1 (visible) is what the
     * per-frame effAlways/seAlways emitters check. */
    wep->setEffAlways(0x10, 0x2D);
    Vec ofs = {0.0f, 40.0f, 60.0f};
    wep->setEffAlways2(0x10, 0x2F, 0, &ofs, 3);
    wep->be_flag |= 2;
    SndCall(8, 0x94, &wep->pos, 0x12, 0, wep);
    re4_log("EggSurprise: dynamite lit (fuse %d @ %d fps) at (%.0f %.0f %.0f)", fuse, gEggFps,
            (double) spawn.x, (double) spawn.y, (double) spawn.z);
    re4_capture_egg_dynamite(1, fuse, gEggFps, spawn.x, spawn.y, spawn.z);
    return true;
}

void eggHatch(Vec* pos)
{
    if (!stageRoomNow()) return;
    if (re4_randomizer_config_int("egg_surprise", 0) == 0) return;

    /* Egg tie length: the first Rnd() call after a throw feeds the splat sound
     * variation (SndCall 6); the outcome roll is the next pair, kept deterministic
     * inside the game's single-stream RNG. Rnd() % 100 is the game's own idiom
     * (RandomItemCk rolls r = Rnd() % 100). 40 enemies / 40 loot / 20 dynamite. */
    int roll = (int)(Rnd() % 100);
    if (roll >= 80) {
        const bool lit = placeEggDynamite(pos);
        re4_capture_egg(lit ? "dynamite" : "loot (dynamite skipped)", roll, 0, 0, pos->x,
            pos->y, pos->z);
        if (!lit) dropEggLoot(pos);
        return;
    }
    if (roll >= 40) {
        re4_capture_egg("loot", roll, 0, 0, pos->x, pos->y, pos->z);
        dropEggLoot(pos);
        return;
    }

    int want = 1 + (int)(Rnd() % 3);
    if (aliveEnemyCount() + want > kMaxAlive) want = kMaxAlive - aliveEnemyCount();
    if (want <= 0) {
        re4_capture_egg("loot (enemy cap)", roll, want, 0, pos->x, pos->y, pos->z);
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
        /* Only kinds the game can actually spawn right now: already loaded, or
         * a free module slot remains (the four-slot limit - the "Id = 15" and
         * fresh-pool failures in the logs were exactly this). */
        if (!hatchableId(e->id)) continue;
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
            /* Fresh pulls only from kinds that can load now (already loaded, or
             * a free module slot): a blind pick against four full slots fails
             * silently, as the logs showed for ids 0x36/0x13/0x39. */
            HatchPick pool[sizeof(kFreshPool) / sizeof(kFreshPool[0])];
            int npool = 0;
            for (unsigned pi = 0; pi < sizeof(kFreshPool) / sizeof(kFreshPool[0]); pi++) {
                if (hatchableId(kFreshPool[pi].id)) pool[npool++] = kFreshPool[pi];
            }
            if (npool > 0) {
                int at = (int)(Rnd() % npool);
                if (placeEgg(&spot, pool[at], angY)) {
                    placed++;
                    freshModulePulled = true;
                }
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
    re4_capture_egg(placed == 0 ? "loot (hatch failed)" : "enemies", roll, want, placed, pos->x,
        pos->y, pos->z);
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

/* While Egg Surprise is on, the grenade/egg throw motion (wep19) plays at double
 * speed, so eggs and grenades can be thrown twice as fast: the release at motion
 * frame 5 and the next-ready frames (15/25/30) all come twice as soon. Called by
 * patch 0291 around PlGrenadeMove; the rapid-fire cheat's beginner/end idiom
 * (runtime/rapid_fire.cpp), nested safely - a doubled player is never re-doubled
 * and the speed before is restored exactly. Off (or another character): untouched. */
namespace {
cPlayer* gEggThrowPlayer = 0;
f32 gEggThrowSpeed = 1.0f;
} // namespace

extern "C" void re4_egg_throw_begin(cPlayer* pl)
{
    if (!pl || gEggThrowPlayer || re4_randomizer_config_int("egg_surprise", 0) == 0) return;
    gEggThrowPlayer = pl;
    gEggThrowSpeed = pl->Motion.Seq_speed;
    pl->Motion.Seq_speed = gEggThrowSpeed * 2.0f;
}

extern "C" void re4_egg_throw_end(cPlayer* pl)
{
    if (pl && gEggThrowPlayer == pl) pl->Motion.Seq_speed = gEggThrowSpeed;
    gEggThrowPlayer = 0;
}

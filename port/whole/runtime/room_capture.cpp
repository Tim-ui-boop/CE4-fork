/* Room Capture recorder (patch 0292): a read-only journal for one deliberate playthrough.
 *
 * The launcher writes capture=1 into randomizer/config.txt; with anything else every hook
 * returns immediately. The journal lives at <data>/randomizer-capture.txt (the app's error
 * report carries the log folder; captures also survive app restarts because the file is
 * appended, never truncated, and carries a sequence number per line).
 *
 * Everything below only reads game state through the same structures the state trace uses
 * (global.h, em.h, sce_at.h, merchant.h, item.h, read.h). No game function is called and
 * no game field is written: enabling capture cannot change what the game does, it can only
 * add lines to this file. If the file cannot be opened, capture turns itself off silently.
 *
 * The frame poll (re4_capture_frame) watches, per room visit:
 *   - room entry/exit (room id, part, JumpPoint, previous room, em list, player type),
 *   - the full loaded ESL table of the room that just entered (id/type/set/flag/hp/pos),
 *   - enemy works coming alive / going away (slot, id/type, list entry, set, hp, position)
 *     -- the same transitions enemyLog already prints, but into this durable journal,
 *   - item areas being taken (taken/found flag flips) and the case changing (pickups,
 *     merchant buys landing in the case, key items appearing),
 *   - peseta changes.
 * The patch hooks add the events a poll cannot see: script spawns, count gates, door
 * triggers with their vanilla destination, enemy drops, and merchant transactions.
 */
#include "re4_runtime.h"
#include "re4_room_capture.h"

#include <fcntl.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include <unistd.h>

#include "global.h"
#include "em.h"
#include "sce_at.h"
#include "item.h"
#include "merchant.h"
#include "read.h"
#include "room_data.h"
#include "flag_rsf.h"

/* patch 0279: Ashley's companion module has its own slot (read.cpp). */
extern MODULE_DAT AshleyReadModule;

extern "C" const char* re4_data_dir(void);
extern "C" int re4_randomizer_config_int(const char* key, int fallback);
extern "C" unsigned long long re4_randomizer_config_seed(void);
extern "C" void re4_add_frame_hook(void (*hook)(unsigned));
extern "C" int re4_valid_port_ptr(const void* p);
extern "C" const char* getEmListNameSafe(int no);
extern "C" int re4_story_char_stand_in(void);  // runtime/cheats.cpp (Ada/HUNK/Krauser/Wesker)
extern "C" int re4_story_char_costume(void);   // runtime/cheats.cpp (Leon costume, else -1)

extern GLOBAL_WK* pG;
extern cPlayer* pPL;
extern cEmMgr EmMgr;

namespace {

const char* kFileName = "randomizer-capture.txt";
const off_t kFileLimit = 64 << 20;  // a whole playthrough fits; rotation keeps .1 and .2
const int kLineMax = 1024;

int g_fd = -1;
off_t g_size;
unsigned long long g_seq;
int g_on = -1;  // -1: unknown yet; 0/1 once config.txt was read
int g_failed;

bool livePtr(const void* p)
{
    unsigned long a = (unsigned long) p;
    if (a < 0x80000000ul) {
        return false;
    }
    return a < RE4_MEM1_END || re4_valid_port_ptr(p) != 0;
}

int curRoom()
{
    return livePtr(pG) ? (int) pG->room_id : 0;
}

void stamp(char* out, int size)
{
    struct timespec now;
    clock_gettime(CLOCK_REALTIME, &now);
    struct tm t;
    time_t sec = now.tv_sec;
    localtime_r(&sec, &t);
    snprintf(out, size, "%04d-%02d-%02d %02d:%02d:%02d.%03ld", t.tm_year + 1900, t.tm_mon + 1,
             t.tm_mday, t.tm_hour, t.tm_min, t.tm_sec, now.tv_nsec / 1000000L);
}

void openJournal()
{
    if (g_fd >= 0 || g_failed) {
        return;
    }
    const char* base = re4_data_dir();
    if (!base || !*base) {
        g_failed = 1;
        return;
    }
    char path[1024];
    int n = snprintf(path, sizeof(path), "%s/%s", base, kFileName);
    if (n <= 0 || n >= (int) sizeof(path)) {
        g_failed = 1;
        return;
    }
    g_fd = open(path, O_WRONLY | O_CREAT | O_APPEND | O_CLOEXEC, 0644);
    if (g_fd < 0) {
        g_failed = 1;
        return;
    }
    struct stat st;
    g_size = fstat(g_fd, &st) == 0 ? st.st_size : 0;
}

void rotateIfNeeded(int next)
{
    if (g_fd < 0 || g_size + next <= kFileLimit) {
        return;
    }
    const char* base = re4_data_dir();
    if (!base || !*base) {
        return;
    }
    char p0[1024], p1[1024], p2[1024];
    snprintf(p0, sizeof(p0), "%s/%s", base, kFileName);
    snprintf(p1, sizeof(p1), "%s/%s.1", base, kFileName);
    snprintf(p2, sizeof(p2), "%s/%s.2", base, kFileName);
    close(g_fd);
    g_fd = -1;
    rename(p1, p2);
    rename(p0, p1);
    g_fd = open(p0, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0644);
    g_size = 0;
    if (g_fd < 0) {
        g_failed = 1;
    }
}

void writeText(const char* text, int len)
{
    if (g_fd < 0) {
        return;
    }
    rotateIfNeeded(len);
    if (g_fd < 0) {
        return;
    }
    ssize_t w = write(g_fd, text, (size_t) len);
    if (w == len) {
        g_size += len;
    }
}

void emit(const char* fmt, va_list ap)
{
    char body[kLineMax];
    int n = vsnprintf(body, sizeof(body), fmt, ap);
    if (n < 0) {
        return;
    }
    if (n >= (int) sizeof(body)) {
        n = (int) sizeof(body) - 1;
    }
    char when[32];
    stamp(when, sizeof(when));
    char line[kLineMax + 64];
    int m = snprintf(line, sizeof(line), "%s #%llu ", when, ++g_seq);
    memcpy(line + m, body, (size_t) n);
    m += n;
    line[m++] = '\n';
    writeText(line, m);
}

void emitf(const char* fmt, ...) __attribute__((format(printf, 1, 2)));
void emitf(const char* fmt, ...)
{
    va_list ap;
    va_start(ap, fmt);
    emit(fmt, ap);
    va_end(ap);
}

// The launcher's config.txt is small and is the authority for the active deal: copy every
// key=value line, so a later reader sees all options, including ones added after this
// recorder was written.
void dumpConfigFile()
{
    const char* base = re4_data_dir();
    if (!base || !*base) {
        return;
    }
    char path[1024];
    int n = snprintf(path, sizeof(path), "%s/randomizer/config.txt", base);
    if (n <= 0 || n >= (int) sizeof(path)) {
        return;
    }
    int fd = open(path, O_RDONLY | O_CLOEXEC);
    if (fd < 0) {
        emitf("CFG missing randomizer/config.txt");
        return;
    }
    static char buf[32768];
    ssize_t got = read(fd, buf, sizeof(buf) - 1);
    close(fd);
    if (got <= 0) {
        emitf("CFG empty randomizer/config.txt");
        return;
    }
    buf[got] = 0;
    int lines = 0;
    char* p = buf;
    while (*p != 0 && lines < 512) {
        char* nl = strchr(p, '\n');
        if (nl) {
            *nl = 0;
        }
        size_t len = strlen(p);
        if (len > 0 && p[len - 1] == '\r') {
            p[len - 1] = 0;
        }
        if (p[0] != 0 && p[0] != '#') {
            emitf("CFG %s", p);
            lines++;
        }
        if (!nl) {
            break;
        }
        p = nl + 1;
    }
    if (got == (ssize_t) (sizeof(buf) - 1)) {
        emitf("CFG (config.txt longer than 32 KB, tail not copied)");
    }
}

// Which sidecar files exist beside the journal, and the active enemy-marker seed.
void dumpSidecars()
{
    const char* base = re4_data_dir();
    if (!base || !*base) {
        return;
    }
    static const char* const kFiles[] = {
        "randomizer/config.txt", "randomizer/items.txt", "randomizer/doors.txt",
        "randomizer/seedlog.txt", "randomizer/enemies/active", "randomizer/capture.txt",
    };
    for (int i = 0; i < (int) (sizeof(kFiles) / sizeof(kFiles[0])); i++) {
        char path[1024];
        int n = snprintf(path, sizeof(path), "%s/%s", base, kFiles[i]);
        if (n <= 0 || n >= (int) sizeof(path)) {
            continue;
        }
        struct stat st;
        if (stat(path, &st) != 0) {
            emitf("SIDE %s missing", kFiles[i]);
            continue;
        }
        emitf("SIDE %s size %lld mtime %lld", kFiles[i], (long long) st.st_size,
             (long long) st.st_mtime);
    }
    char path[1024];
    int n = snprintf(path, sizeof(path), "%s/randomizer/enemies/active", base);
    if (n <= 0 || n >= (int) sizeof(path)) {
        return;
    }
    int fd = open(path, O_RDONLY | O_CLOEXEC);
    if (fd >= 0) {
        char active[64];
        ssize_t got = read(fd, active, sizeof(active) - 1);
        close(fd);
        if (got > 0) {
            active[got] = 0;
            for (ssize_t i = 0; i < got; i++) {
                if (active[i] == '\n' || active[i] == '\r') {
                    active[i] = 0;
                    break;
                }
            }
            emitf("SIDE enemies/active seed %s", active);
        }
    }
}

// The header: written once per process (in practice once per app run) so a later reader
// can tell a vanilla baseline from a randomized verification run and which seed/settings
// produced it. The full config.txt and the sidecar list follow, then the active deal's
// own lines carry the rest.
bool g_headerDone;

void writeHeaderOnce()
{
    if (g_headerDone) {
        return;
    }
    g_headerDone = true;
    emitf("CAPTURE begin seed=%llu enemies=%d items=%d doors=%d merchant=%d briefcase=%d "
         "weapons=%d egg=%d enemies_active=%d bouncy=%d enemy_sound_experiment=%d",
         re4_randomizer_config_seed(), re4_randomizer_config_int("enemies", 0),
         re4_randomizer_config_int("items", 0), re4_randomizer_config_int("doors", 0),
         re4_randomizer_config_int("merchant", 0), re4_randomizer_config_int("briefcase", 0),
         re4_randomizer_config_int("weapons", 0), re4_randomizer_config_int("egg_surprise", 0),
         re4_randomizer_enemy_active(), re4_randomizer_config_int("bouncy_grenades", 0),
         re4_randomizer_config_int("enemy_sound_experiment", 0));
    dumpConfigFile();
    dumpSidecars();
}

bool enabled()
{
    if (g_on < 0) {
        g_on = re4_randomizer_config_int("capture", 0) != 0 ? 1 : 0;
        if (g_on) {
            openJournal();
            if (g_fd >= 0) {
                re4_add_frame_hook(re4_capture_frame);
                writeHeaderOnce();
            } else {
                g_on = 0;  // nowhere to write: stay silent, play on
            }
        }
    }
    return g_on != 0;
}

// -- frame-poll state ---------------------------------------------------------------

struct SeenEnemy {
    bool alive;
    u8 id;
    u8 type;
    unsigned emset_no;
    u8 set;
    int hp;
    unsigned bornFrame;
    float x, y, z;
};

const unsigned kSlots = 512;
SeenEnemy g_enemies[kSlots];
const cEm* g_seenArray;
u32 g_seenCount;
u16 g_seenRoom;
bool g_seenInit;

u16 g_room;
u8 g_rno0;
u8 g_part;
u16 g_prevRoom;
unsigned g_roomFrame;

struct SeenItem {
    u16 id;
    u16 num;
    u16 flags;
};

int g_peseta = -1;
unsigned g_lastFrame;

void roomEnter(GLOBAL_WK* g)
{
    const u16 room = g->room_id;
    emitf("ROOM enter r%03x prev r%03x stage %u room_no %u part %u jumppoint %u emlist %d %s "
         "pl_type %u game_cnt %u game_mode %u peseta %d frame %u",
         (unsigned) room, (unsigned) g->room_id_prev, (unsigned) (room >> 8),
         (unsigned) (room & 0xFF), (unsigned) g->Part, (unsigned) g->JumpPoint,
         (int) g->em_list_no, getEmListNameSafe(g->em_list_no), (unsigned) g->pl_type,
         (unsigned) g->game_cnt, (unsigned) g->game_mode, (int) g->peseta, g_roomFrame);
    emitf("PLAYER r%03x pl_type %u stand_in %d leon_costume %d weapon_no 0x%02x",
         (unsigned) room, (unsigned) g->pl_type, re4_story_char_stand_in(),
         re4_story_char_costume(), (unsigned) g->weapon_no);
    // The room's own rows of the loaded enemy list, exactly as the game will read them.
    for (int no = 0; no < 256; no++) {
        const EM_LIST& e = g->Em_list[no];
        if (e.room != room || e.id == 0) {
            continue;
        }
        emitf("ESL r%03x no %u be 0x%02x id 0x%02x type %u set 0x%02x flag 0x%08x hp %u "
             "char 0x%02x pos (%d %d %d) rot (%d %d %d) guard %d",
             (unsigned) room, (unsigned) no, (unsigned) e.be_flag, (unsigned) e.id,
             (unsigned) e.type, (unsigned) e.set, (unsigned) e.flag, (unsigned) e.hp,
             (unsigned) e.Character, (int) e.pos[0], (int) e.pos[1], (int) e.pos[2],
             (int) e.rot[0], (int) e.rot[1], (int) e.rot[2], (int) e.Guard_r);
    }
    // Room save flags (first words), the snapshot the scripts branch on.
    if (livePtr(RoomData.getRoomSavePtr(room))) {
        const u32* flg = (const u32*) (RoomData.getRoomSavePtr(room) + 4);
        emitf("RSF r%03x [0]=0x%08x [1]=0x%08x [2]=0x%08x [3]=0x%08x", (unsigned) room,
             (unsigned) flg[0], (unsigned) flg[1], (unsigned) flg[2], (unsigned) flg[3]);
    }
    // Item areas present at room start (the ones the player can take).
    {
        SCE_AT_DATA* w = sceAtSetOtStart();
        int guard = 0;
        while (w != 0 && guard++ < 4096) {
            if (w->id == SCEAT_ID_ITEM) {
                const SCE_AT_DATA_ITEM& it = ((SCE_AT_ITEM*) w)->item;
                if (it.item_id != 0xFFFF && it.item_id != 0x1000) {
                    emitf("ITA r%03x area 0x%02x on %u item 0x%04x num %u ctrl 0x%02x flg %u/%u "
                         "waiting %u/%u player_type %u at (%.0f %.0f %.0f)", (unsigned) room,
                         (unsigned) w->no, (unsigned) (w->be_flg & 1), (unsigned) it.item_id,
                         (unsigned) it.item_num, (unsigned) it.ctrl_flag,
                         (unsigned) it.item_flg, (unsigned) it.auto_item_flg,
                         (unsigned) w->waiting_type, (unsigned) w->waiting_no,
                         (unsigned) it.player_type, (double) it.item_pos.x,
                         (double) it.item_pos.y, (double) it.item_pos.z);
                }
            }
            w = sceAtGetOtAddr(w);
        }
    }
    // What is loaded in the four enemy module slots at entry.
    for (int i = 0; i < 4; i++) {
        if (EmReadModule[i].pData != 0) {
            emitf("MODULE r%03x slot %d id 0x%02x size %u", (unsigned) room, i,
                 (unsigned) EmReadModule[i].id, (unsigned) EmReadModule[i].DataSize);
        }
    }
    if (AshleyReadModule.pData != 0) {
        emitf("MODULE r%03x ashley id 0x%02x size %u", (unsigned) room,
             (unsigned) AshleyReadModule.id, (unsigned) AshleyReadModule.DataSize);
    }
    memset(g_enemies, 0, sizeof(g_enemies));
    g_seenInit = false;
    g_peseta = (int) g->peseta;
}

void roomExit(GLOBAL_WK* g)
{
    emitf("ROOM exit r%03x next r%02x%02x part %u jumppoint %u frame %u",
         (unsigned) g->room_id, (unsigned) g->Stage_next, (unsigned) g->Room_next,
         (unsigned) g->Part_next, (unsigned) g->JumpPoint, g_roomFrame);
}

void enemiesPoll(unsigned n, GLOBAL_WK* g)
{
    const cEm* arr = EmMgr.pArray;
    u32 count = EmMgr.nArray, stride = EmMgr.size;
    if (!livePtr(arr) || stride == 0 || count > kSlots) {
        return;
    }
    if (!g_seenInit || arr != g_seenArray || count != g_seenCount || g->room_id != g_seenRoom) {
        memset(g_enemies, 0, sizeof(g_enemies));
        g_seenArray = arr;
        g_seenCount = count;
        g_seenRoom = g->room_id;
        g_seenInit = true;
    }
    for (u32 i = 0; i < count; i++) {
        const cEm* e = (const cEm*) ((const u8*) arr + i * stride);
        SeenEnemy& s = g_enemies[i];
        bool alive = (e->be_flag & 1) && e->id != 0;
        if (s.alive && (!alive || e->id != s.id || e->type != s.type)) {
            emitf("EM-DEAD r%03x slot %u id 0x%02x type %u list %u set 0x%02x hp %d "
                 "at (%.0f %.0f %.0f) lived %u frames",
                 (unsigned) g->room_id, (unsigned) i, (unsigned) s.id, (unsigned) s.type,
                 s.emset_no, (unsigned) s.set, s.hp, (double) s.x, (double) s.y, (double) s.z,
                 n - s.bornFrame);
            s.alive = false;
        }
        if (!alive) {
            continue;
        }
        if (!s.alive) {
            emitf("EM-ALIVE r%03x slot %u id 0x%02x type %u list %u set 0x%02x flag 0x%08x "
                 "hp %d shown %u at (%.0f %.0f %.0f)",
                 (unsigned) g->room_id, (unsigned) i, (unsigned) e->id, (unsigned) e->type,
                 (unsigned) e->emset_no, (unsigned) e->set, (unsigned) e->flag, (int) e->hp,
                 (unsigned) ((e->be_flag >> 1) & 1), (double) e->pos.x, (double) e->pos.y,
                 (double) e->pos.z);
            memset(&s, 0, sizeof(s));
            s.alive = true;
            s.bornFrame = n;
        }
        s.id = e->id;
        s.type = e->type;
        s.emset_no = e->emset_no;
        s.set = e->set;
        s.hp = e->hp;
        s.x = e->pos.x;
        s.y = e->pos.y;
        s.z = e->pos.z;
    }
}

void pesetaPoll(GLOBAL_WK* g)
{
    int now = (int) g->peseta;
    if (g_peseta >= 0 && now != g_peseta) {
        emitf("PESETA r%03x %d -> %d", (unsigned) g->room_id, g_peseta, now);
    }
    g_peseta = now;
}

}  // namespace

extern "C" const char* getEmListNameSafe(int no)
{
    // The game's own table (stage.cpp emlist_name[11]).
    static const char* names[11] = {"etc/emleon00.esl", "etc/emleon01.esl", "etc/emleon02.esl",
        "etc/emleon03.esl", "etc/emleon04.esl", "etc/emleon05.esl", "etc/emleon06.esl",
        "etc/emleon07.esl", "etc/omake00.esl", "etc/omake01.esl", "etc/omake02.esl"};
    return no >= 0 && no < 11 ? names[no] : "?";
}

extern "C" int re4_capture_on(void)
{
    return enabled() ? 1 : 0;
}

extern "C" void re4_capture_note(const char* fmt, ...)
{
    if (!enabled()) {
        return;
    }
    va_list ap;
    va_start(ap, fmt);
    emit(fmt, ap);
    va_end(ap);
}

extern "C" void re4_capture_line(const char* fmt, ...)
{
    re4_capture_note(fmt);
}

extern "C" void re4_capture_frame(unsigned n)
{
    if (!enabled()) {
        return;
    }
    GLOBAL_WK* g = pG;
    if (!livePtr(g)) {
        return;
    }
    g_lastFrame = n;
    const u16 room = g->room_id;
    if (room != g_room) {
        if (g_room != 0) {
            roomExit(g);
        }
        g_room = room;
        g_rno0 = g->Rno0;
        g_part = g->Part;
        g_prevRoom = g->room_id_prev;
        g_roomFrame = n;
        if (room != 0) {
            roomEnter(g);
        }
        return;
    }
    if (room == 0) {
        return;
    }
    if (g->Rno0 == 3) {
        enemiesPoll(n, g);
        pesetaPoll(g);
    }
}

extern "C" void re4_capture_spawn_list2(int no, int flag, int ok)
{
    if (!enabled()) {
        return;
    }
    emitf("EM-SPAWN2 list %d flag %d %s", no, flag, ok ? "ok" : "FAILED");
}

extern "C" void re4_capture_list_read(int list_no, const char* name)
{
    if (!enabled()) {
        return;
    }
    emitf("ESL-LOAD list %d %s", list_no, name ? name : "?");
}

extern "C" void re4_capture_list_alive(int no, int on_off)
{
    if (!enabled()) {
        return;
    }
    emitf("EM-LISTALIVE list %d %s", no, on_off ? "on" : "off");
}

extern "C" void re4_capture_die(int emset_no, int em_id)
{
    if (!enabled()) {
        return;
    }
    emitf("EM-DIE list %d id 0x%02x", emset_no, em_id);
}

extern "C" void re4_capture_count_alive(int lo, int hi, int matched, int counted)
{
    if (!enabled()) {
        return;
    }
    emitf("COUNT r%03x lo 0x%02x hi %d matched %d counted %d", (unsigned) (livePtr(pG) ? pG->room_id : 0),
         lo, hi, matched, counted);
}

extern "C" void re4_capture_destroy(int lo, int hi, int matched_count)
{
    if (!enabled()) {
        return;
    }
    emitf("DESTROY r%03x lo 0x%02x hi %d matched %d", (unsigned) (livePtr(pG) ? pG->room_id : 0), lo,
         hi, matched_count);
}

extern "C" void re4_capture_item_setup(int room, int area_no, int item_id, int item_num,
    int waiting_type, int waiting_no, int ctrl_flag, int be_flg, float x, float y, float z,
    int taken, int found)
{
    if (!enabled()) {
        return;
    }
    emitf("ITEM-SET r%03x area 0x%02x item 0x%04x num %d waiting %d/%d ctrl 0x%02x on %d "
         "at (%.0f %.0f %.0f) taken %d found %d",
         (unsigned) room, (unsigned) area_no, (unsigned) item_id, item_num, waiting_type,
         waiting_no, (unsigned) ctrl_flag, be_flg, (double) x, (double) y, (double) z, taken, found);
}

extern "C" void re4_capture_drop(int room, int em_id, int em_type, int emset_no, int item_id,
    int item_num, float x, float y, float z, int source)
{
    if (!enabled()) {
        return;
    }
    emitf("DROP r%03x em 0x%02x/%u list %d item 0x%04x num %d at (%.0f %.0f %.0f) source %d",
         (unsigned) room, (unsigned) em_id, (unsigned) em_type, emset_no, (unsigned) item_id,
         item_num, (double) x, (double) y, (double) z, source);
}

extern "C" void re4_capture_item_final(int room, int area_no, int before_id, int before_num,
    int after_id, int after_num, int eff_type, int waiting_type, int waiting_no, int mark)
{
    if (!enabled()) {
        return;
    }
    emitf("ITEM-FIN r%03x area 0x%02x wait %d/%d 0x%04x x%d -> 0x%04x x%d%s eff 0x%02x mark 0x%02x",
         (unsigned) room, (unsigned) area_no, waiting_type, waiting_no, (unsigned) before_id,
         before_num, (unsigned) after_id, after_num,
         (before_id != after_id || before_num != after_num) ? " [changed]" : "", (unsigned) eff_type,
         (unsigned) mark);
}

extern "C" void re4_capture_door(int room, int area_no, int key_id, int key_locked,
    int ashley_blocked, int van_stage, int van_room, int van_part, int to_stage, int to_room,
    int to_part, float x, float y, float z, float ang)
{
    if (!enabled()) {
        return;
    }
    const int changed = van_stage != to_stage || van_room != to_room || van_part != to_part;
    emitf("DOOR r%03x area 0x%02x key %d locked %d ashley_blocked %d vanilla s%d r%02x p%d "
         "actual s%d r%02x p%d%s at (%.1f %.1f %.1f) ang %.5f",
         (unsigned) room, (unsigned) area_no, key_id, key_locked, ashley_blocked, van_stage,
         (unsigned) van_room, van_part, to_stage, (unsigned) to_room, to_part,
         changed ? " [override]" : "", (double) x, (double) y, (double) z, (double) ang);
}

extern "C" void re4_capture_egg(const char* outcome, int roll, int want, int placed, float x,
    float y, float z)
{
    if (!enabled()) {
        return;
    }
    emitf("EGG hatch r%03x roll %d outcome %s want %d placed %d at (%.0f %.0f %.0f)",
         (unsigned) curRoom(), roll, outcome ? outcome : "?", want, placed, (double) x,
         (double) y, (double) z);
}

extern "C" void re4_capture_egg_dynamite(int ok, int fuse, int fps, float x, float y, float z)
{
    if (!enabled()) {
        return;
    }
    emitf("EGG dynamite r%03x ok %d fuse %d frames @ %d fps at (%.0f %.0f %.0f)",
         (unsigned) curRoom(), ok, fuse, fps, (double) x, (double) y, (double) z);
}

extern "C" void re4_capture_grenade_init(int type, int bouncy, int timer, float x, float y,
    float z)
{
    if (!enabled()) {
        return;
    }
    emitf("GRENADE throw r%03x type %d bouncy %d timer %d at (%.0f %.0f %.0f)",
         (unsigned) curRoom(), type, bouncy, timer, (double) x, (double) y, (double) z);
}

extern "C" void re4_capture_grenade_impact(int type, double speed, float x, float y, float z)
{
    if (!enabled()) {
        return;
    }
    emitf("GRENADE impact r%03x type %d speed %.1f at (%.0f %.0f %.0f)",
         (unsigned) curRoom(), type, speed, (double) x, (double) y, (double) z);
}

extern "C" void re4_capture_grenade_fuse(int type)
{
    if (!enabled()) {
        return;
    }
    emitf("GRENADE fuse r%03x type %d", (unsigned) curRoom(), type);
}

extern "C" void re4_capture_merchant_init(int room, int stage)
{
    if (!enabled()) {
        return;
    }
    emitf("MERCHANT-INIT r%03x stage %d peseta %d", (unsigned) room, stage,
         livePtr(pG) ? (int) pG->peseta : -1);
}

extern "C" void re4_capture_merchant_stock(int id, int num, int is_new)
{
    if (!enabled()) {
        return;
    }
    emitf("STOCK id 0x%04x num %d new %d", (unsigned) id, num, is_new);
}

extern "C" void re4_capture_merchant_level(int id, int lv0, int lv1, int lv2, int lv3)
{
    if (!enabled()) {
        return;
    }
    emitf("TUNE-OFFER id 0x%04x lv %d/%d/%d/%d", (unsigned) id, lv0, lv1, lv2, lv3);
}

extern "C" void re4_capture_buy(int item_id, int num, int price, int peseta_before,
    int peseta_after)
{
    if (!enabled()) {
        return;
    }
    emitf("BUY item 0x%04x num %d price %d peseta %d -> %d", (unsigned) item_id, num, price,
         peseta_before, peseta_after);
}

extern "C" void re4_capture_sell(int item_id, int num, int price, int peseta_before,
    int peseta_after)
{
    if (!enabled()) {
        return;
    }
    emitf("SELL item 0x%04x num %d price %d peseta %d -> %d", (unsigned) item_id, num, price,
         peseta_before, peseta_after);
}

extern "C" void re4_capture_tune(int item_id, int fire, int mag, int speed, int ex, int cost,
    int peseta_before, int peseta_after)
{
    if (!enabled()) {
        return;
    }
    emitf("TUNE item 0x%04x lv %d/%d/%d/%d cost %d peseta %d -> %d", (unsigned) item_id, fire, mag,
         speed, ex, cost, peseta_before, peseta_after);
}

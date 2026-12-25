/* True Randomizer Stage 4: Door & Room runtime sidecar.
 *
 * Reads <data>/randomizer/doors.txt (generated & reachability-proven by DoorShuffle.java)
 * and overrides door destination payloads cleanly inside sceAtFunc_door() without repacking
 * .das archives. The anchor shuffle rows (11 one-way door records + the 4 SceAtExecRoomJump
 * script jumps with area ff) also answer SceAtExecRoomJump (patch 0320) and the chapter-end
 * door payload read in SceChapterEnd (patch 0320), so a shuffled anchor lands everywhere it
 * used to go (door record, chapter screen save, chapter-end door, script jump).
 *
 * Line format:
 *   <src_room_hex> <area_no_hex> <dst_stage_hex> <dst_room_hex> <part_dec> <x> <y> <z> <ang_y>
 * area ff marks a script-jump anchor; regular door rows use the door area number (<= 0x21).
 *
 * Zero heap allocations; all overrides live in a fixed static array.
 */

#include "re4_runtime.h"

#include <stdio.h>
#include <string.h>
#include <sys/stat.h>

extern "C" const char* re4_data_dir(void);

namespace {

struct DoorOverride {
    unsigned short src_room;
    unsigned char area_no;
    unsigned char dst_stage;
    unsigned char dst_room;
    unsigned char part;
    float x, y, z, ang_y;
};

const int kMaxDoors = 256;
const unsigned char kJumpArea = 0xFF;
DoorOverride g_doors[kMaxDoors];
int g_door_count = 0;
int g_loaded = 0;
long g_last_mtime = -1;
long g_last_mtime_nsec = -1;
long g_last_size = -1;

void ensureLoaded(void)
{
    const char* base = re4_data_dir();
    if (!base || base[0] == '\0') {
        g_door_count = 0;
        g_loaded = 1;
        return;
    }
    char path[512];
    int n = snprintf(path, sizeof(path), "%s/randomizer/doors.txt", base);
    if (n <= 0 || n >= (int)sizeof(path)) {
        g_door_count = 0;
        g_loaded = 1;
        return;
    }
    struct stat st;
    if (stat(path, &st) != 0 || st.st_size <= 0) {
        g_door_count = 0;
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
        g_door_count = 0;
        g_loaded = 1;
        return;
    }
    g_door_count = 0;
    char line[192];
    while (fgets(line, sizeof(line), f) && g_door_count < kMaxDoors) {
        if (line[0] == '#' || line[0] == '\n' || line[0] == '\r') continue;
        unsigned int sr = 0, ar = 0, ds = 0, dr = 0;
        int pt = 0;
        float x = 0, y = 0, z = 0, ang = 0;
        if (sscanf(line, "%x %x %x %x %d %f %f %f %f", &sr, &ar, &ds, &dr, &pt, &x, &y, &z, &ang) == 9) {
            DoorOverride& o = g_doors[g_door_count++];
            o.src_room = (unsigned short)sr;
            o.area_no = (unsigned char)ar;
            o.dst_stage = (unsigned char)ds;
            o.dst_room = (unsigned char)dr;
            o.part = (unsigned char)pt;
            o.x = x;
            o.y = y;
            o.z = z;
            o.ang_y = ang;
        }
    }
    fclose(f);
    g_last_mtime = (long)st.st_mtime;
    g_last_mtime_nsec = (long)st.st_mtim.tv_nsec;
    g_last_size = (long)st.st_size;
    g_loaded = 1;
    re4_log("randomizer: loaded %s (%d door overrides)", path, g_door_count);
}

}  // namespace

extern "C" int re4_randomizer_door_override(int room_id, int area_no, unsigned char* stage,
    unsigned char* room, unsigned char* part, float* x, float* y, float* z, float* ang_y)
{
    if (re4_randomizer_config_int("doors", 0) == 0) return 0;
    ensureLoaded();
    for (int i = 0; i < g_door_count; i++) {
        if (g_doors[i].src_room == (unsigned short)room_id
            && g_doors[i].area_no == (unsigned char)area_no) {
            if (stage) *stage = g_doors[i].dst_stage;
            if (room) *room = g_doors[i].dst_room;
            if (part) *part = g_doors[i].part;
            if (x) *x = g_doors[i].x;
            if (y) *y = g_doors[i].y;
            if (z) *z = g_doors[i].z;
            if (ang_y) *ang_y = g_doors[i].ang_y;
            re4_log("randomizer: door r%03x[0x%02x] -> r%x%02x (part %d)",
                room_id, area_no, (unsigned)g_doors[i].dst_stage,
                (unsigned)g_doors[i].dst_room, (int)g_doors[i].part);
            return 1;
        }
    }
    return 0;
}

/* Anchor shuffle script-jump override (patch 0320, in SceAtExecRoomJump): a doors.txt row with
 * area ff for the source room replaces the jump's landing (room, part, point, angle). 1 when
 * overridden; vanilla jumps (no row) return 0. */
extern "C" int re4_randomizer_jump_override(int room_id, int target_room, unsigned char* stage,
    unsigned char* room, unsigned char* part, float* x, float* y, float* z, float* ang_y)
{
    if (re4_randomizer_config_int("doors", 0) == 0) return 0;
    ensureLoaded();
    for (int i = 0; i < g_door_count; i++) {
        if (g_doors[i].area_no == kJumpArea && g_doors[i].src_room == (unsigned short)room_id) {
            if (stage) *stage = g_doors[i].dst_stage;
            if (room) *room = g_doors[i].dst_room;
            if (part) *part = g_doors[i].part;
            if (x) *x = g_doors[i].x;
            if (y) *y = g_doors[i].y;
            if (z) *z = g_doors[i].z;
            if (ang_y) *ang_y = g_doors[i].ang_y;
            re4_log("randomizer: jump r%03x (vanilla r%03x) -> r%x%02x (part %d)",
                room_id, target_room, (unsigned)g_doors[i].dst_stage,
                (unsigned)g_doors[i].dst_room, (int)g_doors[i].part);
            return 1;
        }
    }
    return 0;
}

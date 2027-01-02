#!/usr/bin/env python3
"""Build CE4-fork/port/whole/patches/0320-anchor-shuffle.patch from the prepared tree.

The patch chain (whole_prepare.py) applies patches in numeric order to the generated tree.
This script reads the already-prepared src/game/sce_at.cpp and src/game/sce_com.cpp, applies
the anchor-shuffle edits in memory and emits the diff as patch 0320.
"""
import difflib
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
TREE = pathlib.Path(sys.argv[1])  # the prepared tree (whole_prepare output /tree)
PATCH = ROOT / "CE4-fork/port/whole/patches/0320-anchor-shuffle.patch"

AT = "src/game/sce_at.cpp"
COM = "src/game/sce_com.cpp"

DECL_DOOR = ('extern "C" int re4_randomizer_door_override(int room_id, int area_no, '
             'unsigned char* stage, unsigned char* room, unsigned char* part, float* x, '
             'float* y, float* z, float* ang_y);')

JUMP_OLD = """void SceAtExecRoomJump(u16 room, Vec* pos, Vec* rot, int a)
{
    SCE_AT_DATA w;

    /* PORT (patch 0101): the original fills only the destination: key_id, key_flg, key_se,
       open_se, fade_eff and the rest came from the stack. On the GameCube that was harmless; in
       the port key_id 1 or 2 made sceAtFunc_door start the locked-door task with &w, which ran
       after this frame had gone (SIGSEGV in sceInLock, the elevator of r332, SCV40 tester
       22.10.2026). An unlocked door with the default fade and door sound now. */
    memset(&w, 0, sizeof(w));
    w.country.reset();
    w.door.next_stage_no = room >> 8;
    w.door.next_room_no = room;
    w.door.next_pos.x = pos->x;
    w.door.next_pos.y = pos->y;
    w.door.next_pos.z = pos->z;
    w.door.next_ang_y = rot->y;
    w.door.next_part_no = a;
    w.door.pExitFunc = 0;
    sceAtFunc_door(&w, 0);
}"""

JUMP_NEW = """void SceAtExecRoomJump(u16 room, Vec* pos, Vec* rot, int a)
{
    SCE_AT_DATA w;
    unsigned char jump_stage = room >> 8;
    unsigned char jump_room = (unsigned char) room;
    unsigned char jump_part = (unsigned char) a;
    float jump_x = pos->x;
    float jump_y = pos->y;
    float jump_z = pos->z;
    float jump_ang = rot->y;

    /* PORT (patch 0320): anchor shuffle. A scripted room jump from an anchor source (r221,
       r225 lift, r30a/r316 lift, r30b crane) lands on the destination the deal gave that anchor
       (doors.txt row with area ff); when no row exists the vanilla call runs unchanged. */
    re4_randomizer_jump_override(pG->room_id, room, &jump_stage, &jump_room, &jump_part,
        &jump_x, &jump_y, &jump_z, &jump_ang);

    /* PORT (patch 0101): the original fills only the destination: key_id, key_flg, key_se,
       open_se, fade_eff and the rest came from the stack. On the GameCube that was harmless; in
       the port key_id 1 or 2 made sceAtFunc_door start the locked-door task with &w, which ran
       after this frame had gone (SIGSEGV in sceInLock, the elevator of r332, SCV40 tester
       22.10.2026). An unlocked door with the default fade and door sound now. */
    memset(&w, 0, sizeof(w));
    w.country.reset();
    w.door.next_stage_no = jump_stage;
    w.door.next_room_no = jump_room;
    w.door.next_pos.x = jump_x;
    w.door.next_pos.y = jump_y;
    w.door.next_pos.z = jump_z;
    w.door.next_ang_y = jump_ang;
    w.door.next_part_no = jump_part;
    w.door.pExitFunc = 0;
    sceAtFunc_door(&w, 0);
}"""

CHAP_OLD = """        if (SceAtPtr(SceSys.m_chapter_door)->id == 1) {
            pPL->pos.x = SceAtPtr(SceSys.m_chapter_door)->door.next_pos.x;
            pPL->pos.y = SceAtPtr(SceSys.m_chapter_door)->door.next_pos.y;
            pPL->pos.z = SceAtPtr(SceSys.m_chapter_door)->door.next_pos.z;
            pPL->ang.y = SceAtPtr(SceSys.m_chapter_door)->door.next_ang_y;  // the pG load of room_id_prev waits for the store
            (pG->room_id_prev = pG->room_id);
            pG->Part_old = pG->Part;
            pG->stage_no = SceAtPtr(SceSys.m_chapter_door)->door.next_stage_no;
            pG->room_no = SceAtPtr(SceSys.m_chapter_door)->door.next_room_no;
            pG->Part = SceAtPtr(SceSys.m_chapter_door)->door.next_part_no;
            pG->JumpPoint = 0;
            pG->r_continue_cnt = 0;
        } else {"""

CHAP_NEW = """        if (SceAtPtr(SceSys.m_chapter_door)->id == 1) {
            /* PORT (patch 0320): anchor shuffle. The chapter-end door payload goes through the
               doors.txt door override (runtime/randomizer_doors.cpp) so the chapter save and the
               player position record the dealt landing, not the vanilla one. */
            unsigned char chap_stage = SceAtPtr(SceSys.m_chapter_door)->door.next_stage_no;
            unsigned char chap_room = SceAtPtr(SceSys.m_chapter_door)->door.next_room_no;
            unsigned char chap_part = SceAtPtr(SceSys.m_chapter_door)->door.next_part_no;
            float chap_x = SceAtPtr(SceSys.m_chapter_door)->door.next_pos.x;
            float chap_y = SceAtPtr(SceSys.m_chapter_door)->door.next_pos.y;
            float chap_z = SceAtPtr(SceSys.m_chapter_door)->door.next_pos.z;
            float chap_ang = SceAtPtr(SceSys.m_chapter_door)->door.next_ang_y;
            re4_randomizer_door_override(pG->room_id, SceSys.m_chapter_door, &chap_stage,
                &chap_room, &chap_part, &chap_x, &chap_y, &chap_z, &chap_ang);
            pPL->pos.x = chap_x;
            pPL->pos.y = chap_y;
            pPL->pos.z = chap_z;
            pPL->ang.y = chap_ang;  // the pG load of room_id_prev waits for the store
            (pG->room_id_prev = pG->room_id);
            pG->Part_old = pG->Part;
            pG->stage_no = chap_stage;
            pG->room_no = chap_room;
            pG->Part = chap_part;
            pG->JumpPoint = 0;
            pG->r_continue_cnt = 0;
        } else {"""


def want(rel):
    src = (TREE / rel).read_text()
    return src


def main():
    at = want(AT)
    com = want(COM)
    assert DECL_DOOR in at, "sce_at decl"
    at_new = at.replace(DECL_DOOR, DECL_DOOR + '\nextern "C" int re4_randomizer_jump_override(int room_id, int target_room, unsigned char* stage, unsigned char* room, unsigned char* part, float* x, float* y, float* z, float* ang_y);', 1)
    assert JUMP_OLD in at_new, "SceAtExecRoomJump body"
    at_new = at_new.replace(JUMP_OLD, JUMP_NEW, 1)

    cap = 'extern "C" void re4_capture_destroy(int lo, int hi, int matched_count);'
    assert cap in com, "capture decl"
    com_new = com.replace(cap, cap + "\n" + DECL_DOOR, 1)
    assert CHAP_OLD in com_new, "SceChapterEnd block"
    com_new = com_new.replace(CHAP_OLD, CHAP_NEW, 1)

    parts = [
        "# Anchor shuffle (patch 0320): the 15 fixed one-way transitions (11 US disc door records\n"
        "# and the SceAtExecRoomJump script jumps) land on permuted destinations dealt by\n"
        "# DoorShuffle (doors.txt anchor rows, area ff = script jump). The source room and its\n"
        "# chapter-end trigger (SceSetChapterEnd) never move; the chapter number shown stays the\n"
        "# source's own.\n"
        "# - SceAtExecRoomJump: query the runtime jump override before building the door record.\n"
        "# - SceChapterEnd: the direct door payload read (chapter save / player position) goes\n"
        "#   through the same door override as sceAtFunc_door.\n",
    ]
    for rel, old, new in ((AT, at, at_new), (COM, com, com_new)):
        diff = difflib.unified_diff(old.splitlines(keepends=True), new.splitlines(keepends=True),
                                    fromfile="a/" + rel, tofile="b/" + rel, n=3)
        text = "".join(diff)
        parts.append(text)
    PATCH.write_text("\n".join(parts))
    print("wrote", PATCH, PATCH.stat().st_size, "bytes")


if __name__ == "__main__":
    main()

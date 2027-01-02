"""Rebuild port/whole/patches/0239-door-stage.patch so game.cpp gains no line before the prepare step's
recorded byte views (the Rno0 word writes at ~750 and ~1071 sit inside a +-40-line window)."""
import difflib
import pathlib

REPO = pathlib.Path("CE4-fork")
PATCH = REPO / "port/whole/patches/0239-door-stage.patch"

GAME = "src/game/game.cpp"
SCEAT = "src/game/sce_at.cpp"

edits = {
    GAME: [
        # file-scope declaration (extern "C" is not allowed inside a function body), placed after the
        # byte views' Rno0 lines and before the function that logs
        ("void gameDoordemo()\n{",
         'extern "C" void re4_log(const char* fmt, ...);   /* port (patch 0239): runtime/log.cpp, tag re4 */\n'
         "void gameDoordemo()\n{"),
        # gameDoordemo: honour the stage the door named. Everything here sits AFTER the byte views.
        ("""    pG->pl_pos = pG->NextPos;
    pG->pl_ang_y = pG->NextY;
    pG->room_id = pG->RoomNo_next;""",
         """    pG->pl_pos = pG->NextPos;
    pG->pl_ang_y = pG->NextY;
    /* port (patch 0239): a door may name a room in another stage (the offline randomizer shuffles doors and
       keys across stages). room_id already carries the stage byte (stage << 8 | room), but the archive name
       read.cpp builds comes from stage_no (read.cpp:158), which an ordinary door never updates: the stage
       only moves through the chapter sequence (sce_com.cpp SceChapterEnd). Applying Stage_next here is a
       no-op for vanilla doors (they name their own stage) and makes a cross-stage door land in the right
       stage; this step ends with Rno0 = 1, so gameStageInit runs next and does the disc change and StageSet
       as always. Stage_next == 0 means "no destination stage" (boot, save load, continue). */
    if (pG->Stage_next != 0 && pG->Stage_next != pG->stage_no) {
        re4_log("doordemo: stage %d -> %d, room %03x -> %03x, part %d",
                (int) pG->stage_no, (int) pG->Stage_next, (unsigned) pG->room_id,
                (unsigned) pG->RoomNo_next, (int) pG->Part_next);
        pG->stage_no = pG->Stage_next;
    }
    pG->room_id = pG->RoomNo_next;"""),
        # GameLoad: no new line (the byte views above this point must not move)
        ("""    SysFlagOff(pG, SYS_START_EVT_SKIP);
    pG->RoomNo_next = pG->room_id;""",
         """    SysFlagOff(pG, SYS_START_EVT_SKIP);
    pG->RoomNo_next = pG->room_id; pG->Stage_next = pG->stage_no;  /* port (patch 0239): a save load names no stage */"""),
        # GameContinue: same, appended on the existing line
        ("""    pG->NextY = pG->pl_ang_y;
    pG->RoomNo_next = pG->room_id;""",
         """    pG->NextY = pG->pl_ang_y;
    pG->RoomNo_next = pG->room_id; pG->Stage_next = pG->stage_no;  /* port (patch 0239): a continue names no stage */"""),
    ],
    SCEAT: [
        ('#include "main_mem.h"',
         '#include "main_mem.h"\n/* port (patch 0239): runtime/log.cpp, the port\'s own log (tag re4) */\n'
         'extern "C" void re4_log(const char* fmt, ...);'),
        ("""    pG->Stage_next = w->door.next_stage_no;
    pG->Room_next = w->door.next_room_no;""",
         """    /* port (patch 0239): one line per door jump, the only place the raw record is still in hand */
    re4_log("door: r%03x area %d -> st%d/r%03x part %d key_id %d key_flg %d fade %d", (unsigned) pG->room_id,
            (int) w->no, (int) w->door.next_stage_no, (int) w->door.next_room_no, (int) w->door.next_part_no,
            (int) w->door.key_id, (int) w->door.key_flg, (int) w->door.fade_eff);
    pG->Stage_next = w->door.next_stage_no;
    pG->Room_next = w->door.next_room_no;"""),
    ],
}

header = """# Port patch (branch feature/offline-randomizer): cross-stage doors, and a log line per door jump.
# A door record (SCE_AT_DATA_DOOR, include/sce_at.h) names a destination stage/room/part. The vanilla door
# handler (src/game/sce_at.cpp sceAtFunc_door) stores all three, but gameDoordemo (src/game/game.cpp) only
# applies room and part: the stage only moves through the chapter sequence (sce_com.cpp SceChapterEnd). The
# offline randomizer shuffles doors and keys across stages, so the stage byte has to be honoured as well.
# gameDoordemo already ends with Rno0 = 1, which runs gameStageInit (disc change, StageSet) for every room
# change, so a cross-stage door gets the same set-up a chapter jump gets. Stage_next == 0 means "no door
# stage" (boot, save load, continue) and is ignored, which keeps vanilla behaviour identical.
# The door log line is the debug hook: one line per jump with the raw record, so a bad seed can be read out
# of logcat (tag re4, runtime/log.cpp) instead of guessed.
# No line is added to game.cpp before the word accesses port/whole/byte_views.json records (the Rno0 writes):
# whole_prepare.py only looks +-40 lines around them, and an earlier version of this patch pushed one past it.
"""

parts = []
for rel, pairs in edits.items():
    src = REPO / rel
    original = src.read_text()
    text = original
    for old, new in pairs:
        if text.count(old) != 1:
            raise SystemExit("%s: pattern occurs %d times: %r" % (rel, text.count(old), old[:50]))
        text = text.replace(old, new)
    parts.append("".join(difflib.unified_diff(original.splitlines(True), text.splitlines(True),
                                             fromfile="a/" + rel, tofile="b/" + rel, n=3)))
PATCH.write_text(header + "".join(parts))
print("wrote %s (%d bytes)" % (PATCH, PATCH.stat().st_size))

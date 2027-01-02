import difflib, os, pathlib, sys

BASE = pathlib.Path(os.environ["HARNESS_SCRATCH"]) / "ce4-luis-base/tree"
OUT = pathlib.Path("CE4-fork/port/whole/patches/0294-luis-player.patch")

LEON_SETMOTION = """    PLA_MOT(this, 0x5F, 0x32);
    PLA_MOT(this, 0x60, 0x33);
    PLA_MOT(this, 0x61, 0x34);
    PLA_MOT(this, 0x62, 0x35);
    PLA_MOT(this, 0x63, 0x36);
    PLA_MOT(this, 0x64, 0x37);
    PLA_MOT(this, 0x65, 0x38);
    PLA_MOT(this, 0x66, 0x39);
    PLA_MOT(this, 0x6B, 0x3A);
    PLA_MOT(this, 0x6C, 0x3B);
    PLA_MOT(this, 0x67, 0x3C);
    PLA_MOT(this, 0x68, 0x3D);
    PLA_MOT(this, 0x69, 0x3E);
    m_MotTbl[0x6A] = PL_ARC_PTR(pG->pPlayer, 0x3F);"""

LUIS_IMPL = """
/* PORT (patch 0294): Luis (pl_type 6, the cheat menu's story character): Leon's player class
   with Luis's cabin model and his own footwork motions, from his partner archive (em/pl14.drs,
   read by the runtime, re4_luis_arc). Where he has no motion of his own the player's stays
   Leon's (the weapon archives' knife / back step, the player archive's ladder, crouch and
   damaged sets): pG->pPlayer is Leon's archive at pl_type 6 (read.cpp). Without his archive
   (the debug start, or unreadable) he is Leon throughout. The handgun motions are his in
   wep/pl_handgun.cpp; every other weapon keeps its own. */
extern "C" void* re4_luis_arc();  // runtime/cheats.cpp

static bool luisArcOn()
{
    return re4_luis_arc() != 0;
}

#define LUIS_MOT(pl, idx, no) ((pl)->m_MotTbl[idx] = PL_ARC_PTR((PlArc*) re4_luis_arc(), no))

// As cPlLeon, with Luis's setModel / setMotion and his hair cloth.
cPlLuis::cPlLuis()
{
    PlArc* arc;

    init0();
    setModel();
    weaponRelease();
    weaponLoad(pG->weapon_no, pG->weapon_type);
    weaponInit();
    init1();
    setMotion();
    arc = pG->pPlayer;
    EspDataLoad((u32) PL_ARC_PTR(arc, 0x1A), EFF_PL00, 0);
    if (luisArcOn()) {
        EspDataLoad((u32) PL_ARC_PTR((PlArc*) re4_luis_arc(), 0xD), EFF_PL04, 0);
    }
    startUp();
    pFsdTbl = pl_fs_tbl;
}

// Luis's model set from the partner archive (cSubLuis::modelSet: body 4/5, hair 6/7, face
// 8/7, the parts 9, 10 and 11 with the body texture), or Leon's when there is no archive.
void cPlLuis::setModel()
{
    cModelInfo* info;
    PlArc* luis = (PlArc*) re4_luis_arc();

    if (luis == 0) {
        info = (cModelInfo*) modelInit(PL_ARC_PTR(pG->pPlayer, 4), PL_ARC_PTR(pG->pPlayer, 5));
        if (!VALID_PTR(info)) {
            pLog->err(0, 0, "cPlLuis::setModel() failed.");
            return;
        }
        info = ModInfoMgr.create(PL_ARC_PTR(pG->pPlayer, 0xA), PL_ARC_PTR(pG->pPlayer, 5));
        if (!VALID_PTR(info)) {
            pLog->err(0, 0, "cPlLuis::setModel() failed.");
            return;
        }
        addModel(info);
        info = ModInfoMgr.create(PL_ARC_PTR(pG->pPlayer, 0xD), PL_ARC_PTR(pG->pPlayer, 5));
        if (!VALID_PTR(info)) {
            pLog->err(0, 0, "cPlLuis::setModel() failed.");
            return;
        }
        addModel(info);
        Body->m_pKnife = info;
        Body->setKnife(false);
        info = ModInfoMgr.create(PL_ARC_PTR(pG->pPlayer, 8), PL_ARC_PTR(pG->pPlayer, 7));
        if (!VALID_PTR(info)) {
            pLog->err(0, 0, "cPlLuis::setModel() failed.");
            return;
        }
        addModel(info);
        Body->m_pFace = info;
        Body->pHeadData = PL_ARC_PTR(pG->pPlayer, 8);
        info = ModInfoMgr.create(PL_ARC_PTR(pG->pPlayer, 6), PL_ARC_PTR(pG->pPlayer, 7));
        if (!VALID_PTR(info)) {
            pLog->err(0, 0, "cPlLuis::setModel() failed.");
            return;
        }
        addModel(info);
        Body->m_pHead = info;
        info = ModInfoMgr.create(PL_ARC_PTR(pG->pPlayer, 9), PL_ARC_PTR(pG->pPlayer, 7));
        if (!VALID_PTR(info)) {
            pLog->err(0, 0, "cPlLuis::setModel() failed.");
            return;
        }
        addModel(info);
        info->be_flag |= 0x40;
        Body->m_pHair = info;
        if (pG->pl_costume >= 1 && pG->pl_costume <= 3) {
            info = ModInfoMgr.create(PL_ARC_PTR(pG->pPlayer, 0x10), PL_ARC_PTR(pG->pPlayer, 5));
            if (!VALID_PTR(info)) {
                pLog->err(0, 0, "cPlLuis::setModel() failed.");
                return;
            }
            addModel(info);
        }
        if (ScfFlagChk(pG, SCF_R317_LEON_WOUND)) {
            setWound();
        }
        setTevScaleGroup(1);
        setFace(0);
        setRightHand(0);
        setLeftHand(1);
        return;
    }
    info = (cModelInfo*) modelInit(PL_ARC_PTR(luis, 4), PL_ARC_PTR(luis, 5));
    if (!VALID_PTR(info)) {
        pLog->err(0, 0, "cPlLuis::setModel() failed.");
        return;
    }
    info = ModInfoMgr.create(PL_ARC_PTR(luis, 6), PL_ARC_PTR(luis, 7));
    if (!VALID_PTR(info)) {
        pLog->err(0, 0, "cPlLuis::setModel() failed.");
        return;
    }
    addModel(info);
    Body->m_pHead = info;
    info = ModInfoMgr.create(PL_ARC_PTR(luis, 8), PL_ARC_PTR(luis, 7));
    if (!VALID_PTR(info)) {
        pLog->err(0, 0, "cPlLuis::setModel() failed.");
        return;
    }
    addModel(info);
    Body->m_pFace = info;
    Body->pHeadData = PL_ARC_PTR(luis, 8);
    info = ModInfoMgr.create(PL_ARC_PTR(luis, 9), PL_ARC_PTR(luis, 5));
    if (!VALID_PTR(info)) {
        pLog->err(0, 0, "cPlLuis::setModel() failed.");
        return;
    }
    addModel(info);
    info->be_flag |= 0x40;
    Body->m_pHair = info;
    info = ModInfoMgr.create(PL_ARC_PTR(luis, 10), PL_ARC_PTR(luis, 5));
    if (!VALID_PTR(info)) {
        pLog->err(0, 0, "cPlLuis::setModel() failed.");
        return;
    }
    addModel(info);
    info = ModInfoMgr.create(PL_ARC_PTR(luis, 11), PL_ARC_PTR(luis, 5));
    if (!VALID_PTR(info)) {
        pLog->err(0, 0, "cPlLuis::setModel() failed.");
        return;
    }
    addModel(info);
    Body->m_pKnife = info;
    Body->setKnife(false);
    setTevScaleGroup(1);
    setFace(0);
    setRightHand(0);
    setLeftHand(1);
}

// Leon's damaged / ladder / crouch set (0x5F..0x6C) first, then Luis's own footwork over the
// weapon table's slots (partner entries: idle 0x10, walk 0x16, run 0x1A, turn 180 0x1C,
// turn left 0x12, turn right 0x14). The back step (0x08..0x0A) and the knife slots stay the
// weapon archive's: he has none of his own.
void cPlLuis::setMotion()
{
""" + LEON_SETMOTION + """
    if (!luisArcOn()) {
        return;
    }
    LUIS_MOT(this, 0x00, 0x10);
    LUIS_MOT(this, 0x01, 0x10);
    LUIS_MOT(this, 0x02, 0x16);
    LUIS_MOT(this, 0x03, 0x16);
    LUIS_MOT(this, 0x06, 0x1A);
    LUIS_MOT(this, 0x07, 0x1A);
    LUIS_MOT(this, 0x0B, 0x1C);
    LUIS_MOT(this, 0x0C, 0x1C);
    LUIS_MOT(this, 0x0D, 0x12);
    LUIS_MOT(this, 0x0E, 0x12);
    LUIS_MOT(this, 0x0F, 0x14);
    LUIS_MOT(this, 0x10, 0x14);
}

// The cabin body carries its hands (cSubLuis adds no hand models; his gun hangs on the right
// hand part): with his archive there are no hand models to swap. Leon's hands otherwise.
void cPlLuis::setRightHand(int type)
{
    void* data;
    cModelInfo* info;

    if (luisArcOn()) {
        return;
    }
    if (Body->m_pHandR) {
        deleteModelInfo(Body->m_pHandR);
        Body->m_pHandR = 0;
        Body->pRightData = 0;
    }
    switch (type) {
    case 0:
        data = PL_ARC_PTR(pG->pPlayer, 0x12);
        break;
    case 1:
        data = Body->pWepHand;
        break;
    default:
        data = (void*) type;
        break;
    }
    if ((info = ModInfoMgr.create((void*) data, PL_ARC_PTR(pG->pPlayer, 0x11))) != 0) {
        addModel(info);
        Body->m_pHandR = info;
        Body->pRightData = (void*) data;
    }
    if (!info) {
        HALT();
    }
}

void cPlLuis::setLeftHand(u32 type)
{
    cModelInfo* info;
    void* data;

    if (luisArcOn()) {
        return;
    }
    if (Body->m_pHandL) {
        deleteModelInfo(Body->m_pHandL);
        Body->m_pHandL = 0;
        Body->pLeftData = 0;
    }
    if (type == 0x63) {
        type = Body->oldLhandNo;
    }
    switch (type) {
    case 0:
        data = PL_ARC_PTR(pG->pPlayer, 0x14);
        break;
    case 1:
        data = PL_ARC_PTR(pG->pPlayer, 0x15);
        break;
    case 2:
        data = PL_ARC_PTR(pG->pPlayer, 0x16);
        break;
    case 3:
        data = PL_ARC_PTR(pG->pPlayer, 0x17);
        break;
    case 4:
        data = PL_ARC_PTR(pG->pPlayer, 0x18);
        break;
    case 5:
        data = PL_ARC_PTR(pG->pPlayer, 0x19);
        break;
    default:
        data = (void*) type;
        break;
    }
    Body->oldLhandNo = Body->nowLhandNo;
    Body->nowLhandNo = type;
    info = ModInfoMgr.create(data, PL_ARC_PTR(pG->pPlayer, 0x11));
    if (info == 0) {
        pLog->err(0, 0, "cPlLuis::setLeftHand() ModInfoMgr.create() failed");
    } else {
        addModel(info);
        Body->m_pHandL = info;
        Body->pLeftData = data;
    }
}

// Face morph on the head shape, Leon's (his face model is the same 8/7 pair).
void cPlLuis::setFace(int type)
{
    void* data = 0;
    void* shape = Body->m_pFace;

    if (shape == 0) {
        return;
    }
    switch (type) {
    case 0:
    default:
        ShapeEnd(shape);
        break;
    case 1:
        data = PL_ARC_PTR(pG->pPlayer, 0x62);
        break;
    case 2:
        data = PL_ARC_PTR(pG->pPlayer, 0x63);
        break;
    }
    if (type != 0) {
        ShapeSet(Body->m_pFace, 0, data, 2);
    }
}

void cPlLuis::setHead(int type)
{
    cModelInfo* info;

    if (luisArcOn() || type != 0) {
        return;
    }
    if (Body->m_pFace == 0) {
        return;
    }
    deleteModelInfo(Body->m_pFace);
    Body->m_pFace = 0;
    deleteModelInfo(Body->m_pHead);
    Body->m_pHead = 0;
    deleteModelInfo(Body->m_pHair);
    Body->m_pHair = 0;
    info = ModInfoMgr.create(PL_ARC_PTR(pG->pPlayer, 0xB), PL_ARC_PTR(pG->pPlayer, 7));
    if (info) {
        addModel(info);
    }
}

void cPlLuis::setHead(void* bin, void* tpl)
{
    cModelInfo* info;

    if (luisArcOn()) {
        return;
    }
    if (Body->m_pFace == 0) {
        return;
    }
    deleteModelInfo(Body->m_pFace);
    Body->m_pFace = 0;
    deleteModelInfo(Body->m_pHead);
    Body->m_pHead = 0;
    deleteModelInfo(Body->m_pHair);
    Body->m_pHair = 0;
    info = ModInfoMgr.create(bin, tpl);
    if (info) {
        addModel(info);
    }
}

// The wounded-arm overlay is Leon's model on Leon's arm; Luis has none.
void cPlLuis::setWound()
{
    cModelInfo* info;

    if (luisArcOn()) {
        return;
    }
    info = ModInfoMgr.create(PL_ARC_PTR(pG->pPlayer, 0xE), PL_ARC_PTR(pG->pPlayer, 0xF));
    if (!VALID_PTR(info)) {
        pLog->err(0, 0, "cPlLuis::setModel() failed.");
    } else {
        addModel(info);
    }
}

void cPlLuis::initCloth()
{
    if (luisArcOn()) {
        PlClothSetLuis(this, &luisHair);
    } else if (pG->pl_costume != 2) {
        PlClothSetLeon(this, &leonHair, &leonJacket, &leonHolster);
    }
}

void cPlLuis::moveCloth()
{
    if (luisArcOn()) {
        PlClothMoveLuis(this, &luisHair);
    } else if (pG->pl_costume != 2) {
        PlClothMoveLeon(this, &leonHair, &leonJacket, &leonHolster);
    }
}

// Just cPlayer::move (the cloth runs through the moveCloth virtual).
void cPlLuis::move()
{
    cPlayer::move();
}

// Partner command key (Key 0x200) while Ashley follows, as cPlLeon::checkXbutton.
int cPlLuis::checkXbutton()
{
    if (m_CmdTimer) {
        m_CmdTimer--;
    }
    if (pSUB == 0) {
        return 0;
    }
    if (pSUB->id != 3) {
        return 0;
    }
    StaFlagOn(pG, STA_SUBCHAR_CTRL);
    if (m_CmdTimer != 0) {
        return 0;
    }
    if (SubCharCheckCtrl() == 0) {
        return 0;
    }
    if (!(Key.trg & 0x200)) {
        return 0;
    }
    if (SubCharGetStatus() & 0x40000000) {
        SndCall(1, 0x37, &pList->world, 0, 0, 0);
        SubCharCtrl(1, 0);
    } else {
        SndCall(1, 0x36, &pList->world, 0, 0, 0);
        SubCharCtrl(0, 0);
    }
    m_CmdTimer = 8;
    StaFlagOn(pG, STA_PL_FIRE);
    return 1;
}
"""

EDITS = {
    "include/player.h": [
        ("""    virtual void moveCloth()
    {
        if (pG->pl_costume != 2) {
            PlClothMoveLeon(this, &leonHair, &leonJacket, &leonHolster);
        }
    }
};
""",
         """    virtual void moveCloth()
    {
        if (pG->pl_costume != 2) {
            PlClothMoveLeon(this, &leonHair, &leonJacket, &leonHolster);
        }
    }
};

/* PORT (patch 0294): Luis, the cabin partner as the story's player (pl_type 6). His class is
   in game/pl_leon.cpp with Leon's; his model and motions come from his partner archive. */
class cPlLuis : public cPlayer {
public:
    cPlLuis();
    virtual ~cPlLuis() {}
    virtual void move();
    virtual int checkXbutton();
    virtual void setModel();
    virtual void setMotion();
    virtual void setRightHand(int type);
    virtual void setLeftHand(u32 type);
    virtual void setFace(int type);
    virtual void setHead(int type);
    virtual void setHead(void* bin, void* tpl);
    virtual void setWound();
    virtual void initCloth();
    virtual void moveCloth();
};
"""),
    ],
    "src/game/em.cpp": [
        ("""        case 2:
        case 3:
        case 4:
        case 5:
            PlInitFunc(pEm);""",
         """        case 6:
            /* PORT (patch 0294): Luis, built in (game/pl_leon.cpp) */
            pEm = new (pEm) cPlLuis;
            break;
        case 2:
        case 3:
        case 4:
        case 5:
            PlInitFunc(pEm);"""),
    ],
    "src/game/read.cpp": [
        ("""    case 5:
        file = 0xC7;
        dll = 0xC8;
        break;
    }
    name = (char*) FileTbl[file].name;""",
         """    case 5:
        file = 0xC7;
        dll = 0xC8;
        break;
    case 6:
        /* PORT (patch 0294): Luis plays on Leon's archive (file 6; his own partner archive is
           the runtime's, re4_luis_arc, and feeds only his model and motions) */
        file = 6;
        dll = 0;
        break;
    }
    name = (char*) FileTbl[file].name;"""),
    ],
    "src/game/player.cpp": [
        ("""    switch (pG->pl_type) {
    case 0:
    case 1:
        pG->weapon_no = 2;""",
         """    switch (pG->pl_type) {
    case 0:
    case 1:
    case 6:  // PORT (patch 0294): Luis, with Leon's handgun
        pG->weapon_no = 2;"""),
    ],
    "src/game/pl_leon.cpp": [
        ("""    m_CmdTimer = 8;
    StaFlagOn(pG, STA_PL_FIRE);
    return 1;
}
""",
         """    m_CmdTimer = 8;
    StaFlagOn(pG, STA_PL_FIRE);
    return 1;
}
""" + LUIS_IMPL),
    ],
    "src/wep/pl_handgun.cpp": [
        ("""extern "C" int re4_story_char_reload_level(int lv);""",
         """extern "C" int re4_story_char_reload_level(int lv);

/* PORT (patch 0294): Luis's handgun motions where he has them (his partner archive entries:
   draw 0x1E, aim idle 0x25/0x1F/0x26 for down/level/up, fire 0x3D/0x3E/0x3F, holster 0x22,
   reload 0x40). At pl_type 6 with his archive read they stand for the weapon archive's;
   every other weapon keeps its own motions of the weapon file. */
extern "C" void* re4_luis_arc();
static void* luisWepMot(u32 luisNo, void* wepMot)
{
    PlArc* arc = (PlArc*) re4_luis_arc();

    return (pG->pl_type == 6 && arc) ? PL_ARC_PTR(arc, luisNo) : wepMot;
}"""),
        ("""    mot0 = WEP_ARC_PTR(0x22);
    mot1 = WEP_ARC_PTR(0x23);""",
         """    mot0 = luisWepMot(0x1E, WEP_ARC_PTR(0x22));  /* PORT (patch 0294) */
    mot1 = luisWepMot(0x1E, WEP_ARC_PTR(0x23));  /* PORT (patch 0294) */"""),
        ("""    mot3.set(pl, PL_ARC_PTR(arc, 0x26), PL_ARC_PTR(arc, 0x27), PL_ARC_PTR(arc, 0x28), 0, 3, 0, 4, 0);""",
         """    /* PORT (patch 0294): Luis's aim idle for his handguns */
    mot3.set(pl, luisWepMot(0x25, PL_ARC_PTR(arc, 0x26)), luisWepMot(0x1F, PL_ARC_PTR(arc, 0x27)), luisWepMot(0x26, PL_ARC_PTR(arc, 0x28)), 0, 3, 0, 4, 0);"""),
        ("""    mot3.set(pl, PL_ARC_PTR(arc, 0x29), PL_ARC_PTR(arc, 0x2A), PL_ARC_PTR(arc, 0x2B), 0, 0, 0, 4, 0);""",
         """    /* PORT (patch 0294): Luis's fire motions for his handguns */
    mot3.set(pl, luisWepMot(0x3D, PL_ARC_PTR(arc, 0x29)), luisWepMot(0x3E, PL_ARC_PTR(arc, 0x2A)), luisWepMot(0x3F, PL_ARC_PTR(arc, 0x2B)), 0, 0, 0, 4, 0);"""),
        ("""        MotionSetCore(pl, &pl->Motion, WEP_ARC_PTR(0x24), WEP_ARC_PTR(0x25), hokan, 5, frame);""",
         """        /* PORT (patch 0294): Luis's lower motion for his handguns */
        MotionSetCore(pl, &pl->Motion, luisWepMot(0x22, WEP_ARC_PTR(0x24)), luisWepMot(0x22, WEP_ARC_PTR(0x25)), hokan, 5, frame);"""),
        ("""            mot = WEP_ARC_PTR(0x2D);""",
         """            mot = luisWepMot(0x40, WEP_ARC_PTR(0x2D));  /* PORT (patch 0294) */"""),
        ("""            mot = WEP_ARC_PTR(0x2E);""",
         """            mot = luisWepMot(0x40, WEP_ARC_PTR(0x2E));  /* PORT (patch 0294) */"""),
        ("""            mot = WEP_ARC_PTR(0x2F);""",
         """            mot = luisWepMot(0x40, WEP_ARC_PTR(0x2F));  /* PORT (patch 0294) */"""),
        ("""        mot3.set(pl, PL_ARC_PTR(arc, 0x26), PL_ARC_PTR(arc, 0x27), PL_ARC_PTR(arc, 0x28), 0, 9, 0, 4, 0);""",
         """        /* PORT (patch 0294): Luis's aim idle back after the reload */
        mot3.set(pl, luisWepMot(0x25, PL_ARC_PTR(arc, 0x26)), luisWepMot(0x1F, PL_ARC_PTR(arc, 0x27)), luisWepMot(0x26, PL_ARC_PTR(arc, 0x28)), 0, 9, 0, 4, 0);"""),
    ],
}

HEADER = """# Playable Luis (patch 0294): the cabin partner as the story's player character (pl_type 6),
# through the character replacement cheat (patch 0195, runtime/cheats.cpp: the menu's
# "Player character" row gains Luis beside Leon, the room that loads next builds him).
# - em.cpp cEmMgr::construct: pl_type 6 places cPlLuis (game/pl_leon.cpp, with Leon's).
# - pl_leon.cpp cPlLuis: Leon's player construction (init, weapons, case, camera, doors all
#   the player's own) with Luis's model set from his partner archive and his own footwork
#   motions in the weapon table's slots (idle 0x10, walk 0x16, run 0x1A, turns 0x12/0x14,
#   turn-180 0x1C). Where he has none of his own the player's stays Leon's: the back step
#   and the knife transitions (weapon archives), the ladder / crouch / damaged sets and the
#   neck motions (Leon's player archive, which pl_type 6 loads as pG->pPlayer). His cabin
#   body carries its hands, so no hand models are swapped with his archive; his hair is his
#   cloth (PlClothSetLuis). Without his archive he is Leon throughout.
# - read.cpp ReadPlayerData: pl_type 6 reads Leon's archive (file 6) as the fallback above;
#   player.cpp PlayerInit: his starting handgun is Leon's.
# - wep/pl_handgun.cpp: at pl_type 6 his handgun draw, aim idle (the three-way elevation
#   blend), fire, holster and reload are Luis's own motions (partner entries 0x1E, 0x25/
#   0x1F/0x26, 0x3D/0x3E/0x3F, 0x22, 0x40) in place of the weapon file's; every other weapon
#   keeps its own. The reload's timing (the weapon object's refill frame) stays the level's.
# His archive (em/pl14.drs) is read by the runtime on the game thread at the room start
# (re4_luis_arc, cheats.cpp), as Leon's is for the events. Saves keep Leon (patch 0195);
# cutscenes still show Leon (patch 0195's event bodies). At every other pl_type, and at
# pl_type 6 without his archive, the game is unchanged. A port feature; the GameCube
# matching sources stay untouched.
"""

out = [HEADER]
for rel, edits in EDITS.items():
    base = (BASE / rel).read_text(encoding="utf-8", errors="surrogateescape")
    text = base
    for old, new in edits:
        n = text.count(old)
        if n != 1:
            sys.exit(f"{rel}: anchor found {n} times (expected 1): {old[:80]!r}")
        text = text.replace(old, new)
    diff = difflib.unified_diff(base.splitlines(keepends=True), text.splitlines(keepends=True),
                                f"a/{rel}", f"b/{rel}", n=3)
    out.extend(diff)

OUT.write_text("".join(out), encoding="utf-8")
print("wrote", OUT)

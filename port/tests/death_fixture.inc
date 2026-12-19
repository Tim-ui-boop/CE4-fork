// Engine doubles for the prepared EmSetDropItem and SceAtCreateItemAt bodies.
using s8 = signed char;
using s16 = short;
using u32 = unsigned int;
using ITEM_ID = int;
struct Vec { float x,y,z; } vecZero{};
struct cModel { int be_flag; };
using cObj = cModel;
struct cEm {
    int Item_id=0, Item_num=1, be_flag=0, Item_flg=0, Auto_item_flg=0, itemFlag=0;
    int id=0x1E, type=14, emset_no=0xBC;
    Vec pos{120,230,340}, ang{};
};
struct SCE_AT_DATA {
    int no, parts_no, be_flg, hit_type, id, target_type, trg_type, priority, act_type, area;
    cModel* pParent;
    struct {
        int ctrl_flag, disappear_timer, item_num, item_id, item_flg, auto_item_flg, eff_type, save_no;
        cModel* pModel;
        Vec item_pos;
    } item;
} pickup{};
using SCE_AT_ITEM = SCE_AT_DATA;
struct Game { int room_id=0x305; struct { int pos[3]; } item_save[1]; } game{}, *pG=&game;
struct Scene { int ot[16]; } scene{}, *pS=&scene;
struct Log { void err(...) { ++failures; } } logger, *pLog=&logger;
int saved[9], created, vanilla;
#define SAVE_ITEM_ROOM(i) saved[0]
#define SAVE_ITEM_TYPE(i) saved[1]
#define SAVE_ITEM_ATNO(i) saved[2]
#define SAVE_ITEM_ID(i) saved[3]
#define SAVE_ITEM_NUM(i) saved[4]
#define SAVE_ITEM_EFF(i) saved[5]
#define SAVE_ITEM_POS(i,n) saved[6+n]
#define MEM_CALLOC(a,b,c) (pickup = SCE_AT_DATA{}, &pickup)
#define re4_capture_on() false
#define re4_capture_drop(...) ((void)0)
int sceAtPullAtNo(int* n) { *n=42; return 1; }
int sceAtCheckSaveItem(int id) { return id==0x83; }
int sceAtPullItemSaveWork() { return 0; }
int sceAtCheckItemEffectCol(int) { return 1; }
void SceAtItemAutoArea(...) {}
int ItemGetBinTplAddr(...) { return 0; }
cObj* setItemObj(...) { return nullptr; }
void SceAtSetItemModel(...) {}
void sceAtCheckItemModelParent(...) {}
void sceAtItemEffSet(...) {}
void AddPrim(int*, u32*) { ++created; }
int SceAtItemFlgCk(...) { return 0; }
void SceAtItemFlgOn(...) {}
int SceAtCheckSystemItemSet(int item,int* id,int* count,Vec*,Vec*) { *id=item; *count=1; return 1; }
bool TrolleyItemSetCk(...) { return false; }
bool BullItemSetCk(...) { return false; }
void SceAtCancelItemAt(...) {}
void RandomItemSet(cEm*) { ++vanilla; }
void EmSetDropItem(cEm*);
int main(int argc, char** argv)
{
    if (argc!=2 && argc!=8) return 2;
    fixture=argv[1]; config["items"]=1; config["items_enemy_drops"]=1; config["items_enemy_drop_pct"]=0;
    cEm enemy;
    if (argc == 8) {
        enemy.id = std::stoi(argv[2]);
        enemy.type = std::stoi(argv[3]);
        config["items"] = std::stoi(argv[4]);
        config["items_key_items"] = std::stoi(argv[5]);
        config["items_enemy_keys"] = std::stoi(argv[6]);
        config["items_enemy_drops"] = std::stoi(argv[7]);
    }
    EmSetDropItem(&enemy); EmSetDropItem(&enemy);
    expect(created==1 && pickup.item.item_id==0x83 && pickup.item.item_num==1, "single card pickup");
    expect(pickup.item.item_pos.y==330 && saved[3]==0x83 && saved[0]==0x305, "position and save output");
    cEm bound; bound.Item_id=4; EmSetDropItem(&bound);
    expect(created==2 && pickup.item.item_id==4, "bound reward has priority");
    cEm blocked; blocked.Item_id=0xFFFF; EmSetDropItem(&blocked);
    expect(created==2 && vanilla==0, "suppressed enemy created loot");
    config["items"]=0; cEm off; EmSetDropItem(&off);
    expect(vanilla==1 && created==2, "disabled fallback");
    if (!failures) std::puts("Prepared death -> pickup: card, repeat, priority, suppression, fallback OK");
    return failures != 0;
}

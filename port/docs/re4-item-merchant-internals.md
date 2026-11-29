# Resident Evil 4 (G4BE08 / CE4) — Items, Pickups, Drops & Merchant Internals

Date: 2026-11-29  
Scope: Primary-source technical reference for how items, `.ita` world pickups, enemy/container drops, the Merchant, and the attache case work in the GameCube G4BE08 decompilation (`src/`, `include/`).  
Companion docs: [re4-enemy-engine-internals.md](re4-enemy-engine-internals.md), [re4-room-door-internals.md](re4-room-door-internals.md), [pc-randomizer-deep-reference.md](pc-randomizer-deep-reference.md).

---

## 1. Item Definitions, Inventory & Static Tables

### 1.1 Core Types & `cItemMgr` (`include/item.h`, `src/game/item.cpp`)

- **`ITEM_ID`**: `typedef u16 ITEM_ID` (`include/item.h:6`).
- **Inventory slot (`cItem`, `0x0E` bytes)** (`include/item.h:9-44`):
  - `0x00 u16 id` — item ID.
  - `0x02 u16 num` — stack count / quantity.
  - `0x04 u8 flags` — bit 0 (`& 1`) = slot in use.
  - `0x05 u8 type` — inventory owner set (`0` = Leon, `1` = Ashley; selected by `cItemMgr::m_char`).
  - `0x06 union { u16 lv; u8 lv8[2]; }` — for weapons (type 1): 4 nibbles packed as `(power << 12) | (speed << 8) | (reload << 4) | bullet` (`include/item.h:34-41`); for weapon parts (type 9): `1` = attached; for files (type 10): `lv8[0] = countFiles()`.
  - `0x08 u16 bullet` — for weapons: top 3 bits (`>> 13`) = bullet attribute (`getBulletType()`), low 13 bits (`& 0x1FFF`) = loaded rounds (`BULLET(p)` in `src/game/item.cpp:58`); for weapon parts (type 9): slot index of attached weapon (`0xFFFF` = detached).
  - `0x0A s8 x`, `0x0B s8 y`, `0x0C s8 orient`, `0x0D u8 board` — attache case coordinates (`cells * 2`), orientation (`0..3` normal, `4..7` mirrored), and board (`1` = inside case, `0` = spare board).
- **`cItemMgr ItemMgr`** (`include/item.h:80-164`, `src/game/item.cpp:158, 1268-1284`):
  - Allocates `m_array_num = 0x180` (384) `cItem` slots, a matching `ITEM_ORDER* m_p_order_tbl`, and an 8-word (256-bit) `m_pAvailable` bitmask.
  - Persisted via `_ITEM_SAVE_DATA` (`0x1204` bytes: `wep_id`, `arm_no`, `ItemSaveWork item_list[0x180]` where bit 15 of `id` encodes `cItem::type == 1` and `0xFFFF` = empty, `include/item.h:62-77`, `src/game/item.cpp:2859-2968`).

### 1.2 Item Categories (`itemInfo()`, `src/game/item.cpp:1305-1628`)

All item types, default pickup counts (`defNum` when `get(id, 0)` is called), and per-slot stack limits (`maxNum`) are hardcoded in `itemInfo(ITEM_ID id, ITEM_INFO* info)`:

| `ITEM_INFO::type` | Category | `defNum` / `maxNum` | Representative IDs & Notes |
| :--- | :--- | :--- | :--- |
| **1** | Firearms / Weapons | `0` / `0` (clamped to `1`) | `0x03` Matilda, `0x21`/`0x40` Punisher, `0x23` Handgun, `0x25` Red9, `0x27` Blacktail, `0x29` Broken Butterfly, `0x2A` Killer7, `0x2C` Shotgun, `0x2D` Striker, `0x2E` Rifle, `0x2F` Semi-Auto Rifle, `0x30` TMP, `0x34` Chicago Typewriter, `0x36` Mine Thrower, `0x37` Handcannon, `0x94` Riot Gun, plus part-attached variant IDs (`item.cpp:1308-1343`). |
| **2** | Ammo | Varies per ID | `0x04` Handgun (10 / **50**), `0x00` Magnum (5 / **10**), `0x18` Shotgun (10 / **15**), `0x07` Rifle (5 / **10**), `0x20` TMP (50 / **100**), `0x6A` Chicago Typewriter (50 / **100**), `0x1A` Handcannon (10 / **10**), `0x46` Mine Darts (1 / **5**), `0x72` Arrows (5 / **20**) (`item.cpp:1355-1404`). |
| **3** | Grenades, Knife & Rocket Launchers | `1` / `1` | Frag/Incendiary/Flash grenades (`0x01`, `0x02`, `0x0E`), Knife (`0x38`), Rocket Launchers (`0x35`, `0x6D`). |
| **5** | Treasures (non-stacking) | `1` / `1` | Socketable & standalone treasures; saved in `item_save[]` if dropped (`sceAtCheckSaveItem`). |
| **6** | Healing & Consumables | `1` / `1` | `0x05` First Aid Spray; `0x08..0x0A` Eggs; `0x06`, `0x12..0x16`, `0x19`, `0x1C`, `0xA8` Herbs/Mixes; `0x95`/`0x97` Black Bass (`item.cpp:1416-1438`). |
| **7** (default) | **Key Items** | `1` / `1` | Any ID not matched by other cases (`item.cpp:1622-1626`). Listed under `key_cnt` by `makeItemList()` (`item.cpp:1745-1749`). |
| **8** | Money & Mercs Bonuses | `30` (or `5`) / `999` | `0x78` Pesetas (`num * 10`, def 300), `0x79` (`num * 100`, def 3000), `0x71` (`num * 1000`, def 5000), `0x73` Mercs Time, `0x75` Mercs Bonus (`item.cpp:1518-1541, 1865-1893`). |
| **9** | Weapon Parts / Attachments | `0` / `0` (clamped to `1`) | `0x3F` Silencer, `0x42` Red9 Stock, `0x43` TMP Stock, `0x44` Rifle Scope, `0x45` Semi-Auto Scope, `0xAA` Mine Scope, `0xC5` Infrared Scope (`item.cpp:1405-1415`). |
| **10** | Files / Documents | `1` / `1` | `0x48..0x50`, `0xAC..0xB7`, `0xF4..0xFD` (`item.cpp:1542-1576`). |
| **11** | Permanent Upgrades / Maps / Equipment | `1` / `1` | `0x54`, `0x55` Treasure Maps; `0x7C..0x7F` Attache Cases (S/M/L/XL); `0xA9` Tactical Vest; `0xFE` Jacket/Armor (`item.cpp:1577-1588`). |
| **12** | Stackable Gems / Jewels | `1` / `999` | `0x56..0x57`, `0x5F..0x61`, `0x77`, `0xA1`, `0xB9..0xBB`, `0xC7..0xC9`, `0xD2..0xD4` (`item.cpp:1439-1458`). |
| **13** | Bottle Caps | `1` / `999` | `0xDC..0xF3` (`item.cpp:1589-1616`). |
| **14** | Special (`0x0C`) | `1` / `1` | `0x0C` (Ashley's lantern / special case item, `item.cpp:1617-1621`, `puzzle.cpp:92`). |

### 1.3 Other Compiled Item Tables

- **Weapon specs & magazine capacities**: `wep_info[]` (`src/game/item.cpp:78-122`) maps weapon ID → `bullet_type`, `weapon_no`, `weapon_type`, `parts_max`, `bullet_id`, and `charge_num[7]` (`0xFFFF` = infinite).
- **Max tune levels**: `wep_level_info[]` (`src/game/item.cpp:124-133`) defines normal max levels `{power, speed, reload, capacity}`.
- **Combine rules**: `combination_info[]` (`src/game/item.cpp:135-156`) lists `{item_A, item_B, item_C}` triples (weapon+part, herbs, socketed treasures, and key-item halves `0xA4+0xA5->0xA6`, `0x3A+0x69->0x7A`).
- **Attache case shapes**: `piece_info[]` (`src/game/puzzle.cpp:34-94`, `include/puzzle.h:13-28`), terminated by `id == 0xFFFF`.
- **Shop & tune prices**: `g_item_price_tbl[]` (`src/game/merchant.cpp:590-624`, stored as `pesetas / 10`) and `level_price[]` (`src/game/merchant.cpp:19-36`, also `/ 10`).

---

## 2. World Pickups (`ITA` / `SceAtItem`)

### 2.1 Binary Format & Room Loading

- At room load, `src/game/game.cpp:459` calls `SceAtInit(GetDataExt(pG->pRoom, "AEV", 0), GetDataExt(pG->pRoom, "ITA", 0))`.
- **Header (`SceAtFileHead`, `0x10` bytes)** (`src/game/sce_at.cpp:184-190`): `magic[4]` (`"ITA"`), `u16 version` (**`0x105`** for ITA, `0x104` for AEV, `sce_at.cpp:287, 302`), `u16 num`, `pad_8[8]`, followed by `num` records of **`0x9C` bytes** (`SCE_AT_UNIT` `0x5C` + payload `0x40`, `include/sce_at.h:218-249`).
- `SceAtInit()` adds **`0x80`** to every ITA record's `no` (`w->no += 0x80`, `sce_at.cpp:310`) so ITA indices (`0x80..`) never collide with AEV indices (`0x00..0x7F`).

### 2.2 `SCE_AT_DATA_ITEM` Key Fields (`include/sce_at.h:23-46`)

- **Base header (`0x00..0x5B`)**:
  - `0x04..0x33 AREA_HIT_DATA area` — trigger volume (auto-generated cylinder of radius `it->radius` [default `1500.0f`] and height `3000.0f` unless `ctrl_flag & 2`, `sce_at.cpp:4103-4105, 4159-4169`).
  - `0x34 u8 be_flg` — bit 0 enabled, bit 1 set, bit 2 dynamically allocated (`SceAtCreateItemAt`).
  - `0x35 u8 id` — `SCEAT_ID_ITEM` (`3`).
  - `0x36 u8 no` — area index (`+ 0x80` for ITA).
  - `0x46 u8 waiting_type`, `0x47 u8 waiting_no` — `0` = placed immediately, `1` = linked to ESL enemy index `waiting_no`, `2` = linked to breakable `ETC` container index `waiting_no`.
- **Payload (`0x5C..0x9B`)**:
  - `0x5C Vec item_pos`, `0x68 cModel* pModel`, `0x6C Vec eff_offset`.
  - `0x78 u16 item_id` — `ITEM_ID` or special system ID (`0x1000..0x1005`).
  - `0x7A u16 item_flg` — global `pG->Item_flg` bit index (`0` = fall back to per-room save flag).
  - `0x7C u16 item_num` — quantity (`0` = use `itemInfo(id).defNum`).
  - `0x7E u16 auto_item_flg` — per-room save flag index for taken/found state (`0` = none).
  - `0x80 u8 eff_type` — glow color (`6` = auto-resolve via `sceAtCheckItemEffectCol`: `5` weapons/ammo, `4` healing, `2` key/treasure, `3` money/gems/default, `8` item `0x8C`, `sce_at.cpp:3367-3394`).
  - `0x82 u8 player_type` — mode bitmask (`0` = all; bit 0 = Leon, bit 1 = other characters, `sce_at.cpp:3990-3997, 4041`).
  - `0x84 u8 ctrl_flag`:
    - `0x01` handed to an enemy; `0x02` no auto trigger area; `0x04` skip line-of-sight hit check (`sce_at.cpp:3770`); `0x08` backed by `pG->item_save[save_no]`; `0x10` shoot-down hanging item (`cEmItem`, `sce_at.cpp:4115-4119`); `0x20` despawn timer active (`disappear_timer` ticks down per 30 frames, blinks at `6`, deletes at `0`, `sce_at.cpp:2964-2981`); `0x40` gravity-falling dropped item (`sce_at.cpp:2935-2963, 4120-4129`); `0x80` auto-pickup without action button (`sce_at.cpp:4073-4082`).
  - `0x85 u8 disappear_timer`, `0x86 s16 save_no`, `0x88 f32 radius`, `0x8C f32 ang_x`, `0x90 f32 ang_y`, `0x94 f32 open_ang`.

### 2.3 Save Persistence & Model Spawning

- **Collected flags** (`SceAtItemFlgOn` / `SceAtItemFlgCk`, `sce_at.cpp:2986-3049`): Uses global `pG->Item_flg[8]` (256 bits, `include/global.h:203`) if `item_flg != 0`; otherwise per-room `roomItemFlags()` in `RoomData.getRoomSavePtr(pG->room_id)`.
- **Persistent drops (`pG->item_save[256]`, `include/global.h:47-56, 212`)**:
  - `sceAtCheckSaveItem(id)` (`sce_at.cpp:3397-3406`) returns `1` for **treasures (type 5) and key items (type 7)**. Runtime drops of these types allocate an `item_save[]` slot (`item_type = 0`) so they never despawn and survive room transitions. Other runtime drops get `disappear_timer = 0x3D` (~61 seconds).
  - Special IDs (`0x1001..0x1005`) record a `type = 1` entry in `item_save[]` locking in the rolled item (`sce_at.cpp:4056-4070`). On room re-entry, `SceAtSetSaveItem()` (`sce_at.cpp:3562-3591`) restores both `type == 0` and `type == 1` records.
- **3D model lookup**: `sceAtSetItem()` (`sce_at.cpp:4109-4146`) queries the room's `ITM` pack via `ItemGetBinTplAddr(id, &bin, &tpl)` (`src/game/item_model.cpp:1-3`). If the model is absent from that room's `ITM`, `pModel` stays `NULL` (or uses `CORE_DUMMY_BIN`/`CORE_DUMMY_TPL` for shoot-down/falling items) and forces `eff_type = 1` (shining sparkle).
- **Shoot-down items** (`ctrl_flag & 0x10`): `SceAtSetShootDownItem()` (`sce_at.cpp:3719-3742`) creates `cEmItem` (`id = 0x4C`, `src/game/emitem.cpp:40-90`). When shot, `sceAtItemFindCheck()` (`sce_at.cpp:2898-2934`) updates `item_pos`, marks found, builds the pickup cylinder, and sets glow `eff_type = 2`.

---

## 3. Enemy-Held & Dynamic Drops

### 3.1 Fixed Enemy Drops (ITA → `cEm`)

- `EM_LIST` has **no** item fields. Fixed enemy drops are ITA records with `waiting_type = 1` and `waiting_no = <ESL index>`.
- Every frame, `sceAtLink_check()` (`sce_at.cpp:3466-3515`) polls `GetEmPtrFromList(w->waiting_no)`. While alive, `SceAtSetEmItem(em, w)` (`sce_at.cpp:3550-3558`) copies the item onto `cEm` via `cEm::setItem()` (`src/game/em.cpp:329-336`) and clears `w->waiting_type = 0`.
- On death, `EmSetDropItem(cEm* pEm)` (`src/game/em_sub.cpp:3029-3068`):
  - `Item_id == 0xFFFF` → no drop.
  - `Item_id != 0` → spawns via `SceAtCreateItemAt()` (handling mine cart `r21b` / bulldozer `r30f` special cases).
  - `Item_id == 0` → calls `RandomItemSet(pEm)` → `RandomItemCk(pEm->id, &id, &num, 0)` (`em_sub.cpp:3096-3111`).
- If an enemy holding a persistent drop leaves before dying, `EmReserveDropItem()` (`em_sub.cpp:3071-3093`) pre-allocates a `pG->item_save[]` entry via `SceAtReserveItemAt()` (`sce_at.cpp:3308-3348`) so key items/treasures cannot be lost.

### 3.2 Dynamic Drop System (`RandomItemCk`, `src/game/em_sub.cpp:2598-3294`)

- **Inventory scoring**:
  - `GetBulletPoint()` (`em_sub.cpp:2598-2616`): Handgun ammo (`n` in Stage 1, else `n/2 + 1`) + `Shotgun * 2` + `TMP/5 + 1` + `Typewriter/5 + 1` + `5`.
  - `GetRecoveryPoint()` (`em_sub.cpp:3013-3025`): count of Green Herb + First Aid Spray + Herb mixes + `2 *` G+Y.
- **Roll flow (`RandomItemCk`, `em_sub.cpp:3133-3294`)**:
  1. **Pesetas** (Ganados/Dogs/Regenerators): 20% chance (`Rnd() % 100 <= 19`, main game) drops `0x78` pesetas (`RandomHandgunAmmo()`, with a 1/64 jackpot).
  2. **Drop chance & streak breaker**: 60% base (`r <= 59`), OR `No_drop_cnt > 2` (50%), OR `No_drop_cnt > 5` (100%), OR `ctrl_flag & 1` (forced). Special overrides for `0x23` (always pesetas), `0x3C` (41%), `0x2D` Novistador (39% Red/Green/Blue Eye).
  3. **Low-ammo priority**: if `bullet < 30` and 50% roll, calls `GetDropBullet()` (`em_sub.cpp:3228-3232`).
  4. **Adaptive-difficulty healing (`pG->Game_level`, 1..10)**: cap `lim = 1` (default), `3` if `Game_level <= 2`, `0` if `Game_level > 7` (`em_sub.cpp:3233-3262`). Drops First Aid Spray, Green Herb, or Red Herb when `recov <= lim`.
  5. **Normal ammo roll**: if `bullet < 150`, calls `GetDropBullet()` (`em_sub.cpp:2798-3009`), which weights ammo by currently owned weapon classes (`ItemMgr.num(...)`) and falls back to Handgun ammo (`0x04`).
  6. **Forced-drop fallback (`ctrl_flag & 1`)**: drops `0x78` pesetas (`em_sub.cpp:3286-3292`).

### 3.3 Destructible Containers (Crates, Barrels, Vases)

- Breakable `ETC` models (`src/game/EtcModel.cpp`) have no drop logic of their own; `.ita` records link to them with `waiting_type = 2, waiting_no = <ETC index>`.
- When broken (`*GetEtcFlgPtr(w->waiting_no, pG->room_id) & 1`), `sceAtLink_check()` (`sce_at.cpp:3516-3533`) enables the ITA area and `SceAtCheckSystemItemSet()` (`sce_at.cpp:3826-3975`) resolves special IDs:
  - `0x1000` → spawns enemy **`0x24` (Snake)** via `EmSetEvent(&d)` (`sce_at.cpp:3833-3854`).
  - `0x1001` → `RandomItemCk(0x10, ..., ctrl_flag = 0)` (can drop nothing).
  - `0x1002` → `RandomItemCk(0x10, ..., ctrl_flag = 1)` (guaranteed drop, pesetas fallback).
  - `0x1003..0x1005` → character-dependent ammo drops.

---

## 4. Merchant & Attache Case

### 4.1 Shop Stock, Prices & Tune-Ups (`src/game/merchant.cpp`, `src/Sscrn/ss_shop.cpp`)

- **Compiled into C++ (no external shop files)**: `MERCHANT_DATA merchantData[1]` (`0x304` bytes, `include/merchant.h:25-41`) holds `STOCK_INFO[64]`, `LEVEL_INFO[32]`, `friendship`, `study_num`, `reduction_ratio`, `bonus_flag`.
- **Per-room unlocking (`MerchantRoomInit()`, `merchant.cpp:732-936`)**: Appends `stock_rXXX` and `level_rXXX` on first visit to progression rooms (plus direct calls in `r11c.cpp:240-241, 627` and `r200.cpp:212-213`). NG+ (`Merchant2ndRoundInit()`, `merchant.cpp:722-727`) adds `stock_ext_normal` plus Handcannon (`0x37`) and Typewriter (`0x34`).
- **Buy price (`Merchant::sellPrice()`, `merchant.cpp:1652-1683`)**: `g_item_price_tbl[id].price * num * 10`, scaled by `(1 - reduction_ratio / 100)`. Weapons add 1 full starting magazine's ammo cost, except `0x40` (Free Punisher) and `0x37` (Handcannon) which are **0 pesetas**, and `0x6D`/`0x34` hardcoded to **1,000,000**.
- **Free Punisher (`0x40`)**: Unlocked by `SCF_ST1_SUB_MISSION` (10+ blue medallions) and `!ITF_FN57` (`merchant.cpp:1399-1406`). `cItemMgr::construct(p, 0x40)` (`item.cpp:1645-1655`) converts it to `0x21` and sets `powerLevel = 1` if all 15 medallions (`SCF_ST1_SUB_PERFECT`) were shot. `0xC5` (Infrared Scope) is explicitly blocked from sale (`merchant.cpp:1407-1409`).
- **Sell price (`Merchant::buyupPrice()`, `merchant.cpp:1554-1634`)**: **100%** for treasures/gems (`type 5, 12`), **50%** for weapons/ammo/grenades/healing/vest (`type 1, 2, 3, 6`), **90%** for others. Selling a weapon adds loaded ammo sell value plus **50% of invested tune-ups**.
- **Tune-ups (`merchant.cpp:1270-1383`, `ss_shop.cpp:2515-2581`)**: A weapon is only tunable if it is in **both** `merchantData->stock` and `merchantData->level`. Buying Capacity or Exclusive immediately refills the magazine (`ss_shop.cpp:2557-2560`).

### 4.2 Attache Case & Unexpected Item IDs (`src/game/puzzle.cpp`)

- **Case sizes (`pzlPlayer::init()`, `puzzle.cpp:829-847`)**: S `10×6`, M `11×7`, L `12×8`, XL `15×8`; spare board `6×12`; max pieces `0x79` (121).
- **Pickup routing (`sceAtGetItem()`, `sce_at.cpp:1038-1213`)**:
  - Key items (`7`), Treasures (`5, 12`), Money (`8`) go straight to `ItemMgr.get()` — never into the grid.
  - Case items (`1, 2, 3, 6, 9, 14`) call `PutInCase()` (`puzzle.cpp:1629-1748`). If full, opens the case UI (`SubScreenOpen(SS_OPEN_PZZL, 0)`); anything left on `board == 0` is deleted by `offboardDump()` (`item.cpp:2972-2999`).
- **Early weapons & key items**: Both work cleanly in `PutInCase`/`ItemMgr.get`, and `GetDropBullet()` immediately starts dropping ammo for early weapons. However, early weapons cannot be tuned until their Merchant `StockEntry` and `LevelEntry` unlock.
- **Crash hazard**: If an item with `type` in `{1, 2, 3, 6, 9, 14}` lacks a `piece_info[]` entry, `PutInCase()` leaves `m_extra = NULL` (`puzzle.cpp:1024-1027`) and `inHandExtraPiece()` (`puzzle.cpp:1689, 1075`) dereferences `NULL`.

---

## 5. Progression, Key-Item Gates & Offline `.ita` Constraints

### 5.1 How Key Items Gate Doors & Events

- **Doors do NOT check `ItemMgr` directly**: `sceAtFunc_door()` (`sce_at.cpp:815-824`) only checks `key_id` (`1` or `2`) and bit `key_flg` in `pG->Key_flg` (`doorUnlock()`).
- **Key-use pipeline**: An AEV `SCEAT_ID_USE` (`0x11`) trigger runs `ItemMgr.available(w->use.use_id)` (`sce_at.cpp:1892-1896`). Using the item in the sub-screen calls `cItemMgr::use()` (`item.cpp:2103-2116`), sets `used_id`, and decrements `p->num` (except **`0x84` Freezer Card Key** and **`0x92` Waste Disposal Card Key**, which stay reusable until dumped by `r308.cpp:202` / `r306.cpp:205`). The room script polls `ItemMgr.check(id)` and flips `KyfFlagOn` / `RsfSet` / `ScfFlagOn`.

### 5.2 Complete Index of Key-Item Checks in Room Scripts (`src/st1..st4/`)

- **Stage 1**: `r101` (`0x3B` Insignia Key), `r104` (`0xA6` Hexagonal Emblem + halves `0xA4`/`0xA5`), `r10f` (`0x3D` Round Insignia), `r118` (`0x3C` False Eye), `r11d` (`0x8C` Old Key), `r11e` (`0x8B` Camp Key).
- **Stage 2**: `r201` (`0x1E`, `0x1F`, `0x39`, `0xC3` Castle Gate Key), `r203` (`0xA7` Prison Key), `r207` (`0x80`, `0xC4` King's/Queen's Grail), `r209` (`0xA3` Gallery Key), `r20b` (`0x7A` Moonstone + halves `0x3A`/`0x69`), `r20d` (`0x0F` Goat Ornament), `r20e` (`0x1D` Stone Tablet — Ashley `m_char == 1`), `r211` (`0x6E`, `0x6F` Ornaments), `r21a` (`0x7B` Dynamite), `r223` (`0x8D` Key to the Mine), `r225` (`0x82` Stone of Sacrifice).
- **Stage 3**: `r306` (`0x84` Freezer Card Key, `0x92` Waste Disposal Card Key), `r308` (`0x84`, plus `ItemMgr.num(0xC5)` Infrared Scope triggers the Regenerador container event at `r308.cpp:213-221`), `r30c` (`0x83` Storage Room Key), `r31c` (`0x85`, `0x86`, `0x87` Pieces of the Holy Beast — **`0x85` is script-granted via `ItemMgr.get(0x85, 1)` at `r31c.cpp:1570`**), `r327` (`0x74` Emergency Lock Card Key), `r333` (`0x88` Jet-Ski Key — **script-granted via `ItemMgr.get(0x88, 0)` at `r333.cpp:115`**).
- **Stage 4**: `r40e` (`0x0C` Las Plagas samples).

### 5.3 Offline `.ita` Patching Constraints

1. **Null `pModel` crashes on script-manipulated items**: Room scripts that call `SceAtItemModelPtr(0x80 + idx)->...` (`r101, r104, r108, r118, r201, r207, r209, r20b, r20d, r20e, r222, r307, r308, r316, r326`) will crash if the replacement `item_id` is missing from that room's `ITM` pack (`pModel == NULL`) or is `0x1000` (snake).
2. **Hardcoded `SceAtItemFlgCk(0x80 + idx)` / `SceAtItemFindFlgCk` gates**: 21 rooms (`r103, r105, r10c, r11d, r201, r206, r207, r209, r20b, r20e, r216, r21b, r223, r307, r31c, r332, r400, r406, r40a, r40b, r40d`) poll specific ITA indices to fire cutscenes, spawns, or unlocks. Keeping a valid pickupable item in those slots preserves progression.
3. **Script-granted key items**: `0x85` (`r31c.cpp:1570`) and `0x88` (`r333.cpp:115`) bypass `.ita` completely.
4. **Merchant stock, prices & tune-ups**: Live in compiled `src/game/merchant.cpp`; offline `.ita` patching cannot change them (requires a C++ hook/config patch in CE4).
5. **Ashley inventory isolation (`m_char = 1`)**: Key items needed by Ashley (`0x1D` in `r20e`) must be obtainable during her segment; Leon's items found by Ashley only transfer after `r206.cpp:215` (`ItemMgr.takeOver()`, `item.cpp:3003-3061`), and transferred case items land on `board = 0` (deleted if not moved into the case).
6. **Dynamic drops (`RandomItemCk`)**: Hardcoded in `src/game/em_sub.cpp` (though `.ita` can replace container `0x1001`/`0x1002` with concrete item IDs).

---

### CE4 Port-Specific Notes (2026-11-30 Audit)

- **Retail-disc `MerchantRoomInit()` early return (`patch 0187`)**: On retail US/EU/JP GameCube discs (`re4_disc_retail() != 0`), `MerchantRoomInit()` calls `merchantRoomInitRetail()` and returns immediately before the prototype/debug code path. Any C++ merchant stock or tune-up hook must run on the retail path as well, and must be idempotent (`stockDataAddOnce` / `levelDataAddQuiet`) because `MerchantRoomInit()` executes on every room transition.
- **Tactical Vest vs Village Treasure Map IDs**: Tactical Vest is `0xFE` (`g_item_price_tbl` `6000 * 10`); `0xA9` is the Village Treasure Map.
- **Starting Briefcase `PutInCase` board size**: `PutInCase(id, num, size)` takes `size = caseId - 0x7C` (`0..3` for S/M/L/XL); items should be inserted largest-area-first to match greedy 2D packing.
- **Once-per-room `.ita` marking & `EmSetDropItem` routing**: `sceAtSetItem()` runs at room load and re-runs when containers (`waiting_type == 2`) or enemy drops (`waiting_type == 1`) trigger; mark `SCE_AT_UNIT::pad2[0]` (e.g., bit `0x40`, distinct from `cheats.cpp`'s `0xA5`) so items never double-roll. Synthesized drops for `pEm->Item_id == 0` must run in the `RandomItemSet()` (`else`) branch of `EmSetDropItem()`, never the `Item_id != 0` ITA-linked branch (which checks and sets `Item_flg` / `Auto_item_flg`).

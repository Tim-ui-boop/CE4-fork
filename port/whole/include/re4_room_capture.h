/* patch 0292: the comprehensive Room Capture recorder (read-only).
 *
 * One durable text journal (<data>/randomizer-capture.txt, picked up by the app's error
 * report) for a deliberate full playthrough: first a vanilla baseline, later a randomized
 * verification run. It records, per room visit, the loaded ESL rows, enemy spawn/death and
 * script-driven spawns, SceCountEmAlive/SceDestroyEm gates, item-area setups and pickups
 * (including enemy drops and key-item gates), door triggers with vanilla vs actual arrival,
 * and merchant stock snapshots plus buy/sell/tune transactions. The hooks only READ game
 * state; nothing here writes game memory, rolls RNG, or calls game functions, so enabling
 * capture cannot change the game. With capture=0 (the default) every hook returns at once.
 *
 * File handling mirrors runtime/log.cpp: one line at a time, fsync-free but crash-safe
 * enough (each line is a single write()), rotated like the core log at a much larger limit
 * (64 MB -> .1, then .2) so a whole playthrough survives. Sequence numbers keep the order
 * even if the app restarts mid-run. When the file cannot be opened the game runs on and
 * capture stays silent.
 */
#ifndef RE4_ROOM_CAPTURE_H
#define RE4_ROOM_CAPTURE_H

extern "C" {
/* patch 0292: true while the launcher asked for capture (config.txt capture=1). */
int re4_capture_on(void);
/* patch 0292: opens/appends the journal (once), writes the header block. */
void re4_capture_note(const char* fmt, ...);
void re4_capture_line(const char* fmt, ...);
/* patch 0292: the per-frame room/enemy/item poll (registered with re4_add_frame_hook). */
void re4_capture_frame(unsigned n);
/* patch 0292: enemy script/lifecycle events (em_set.cpp). */
void re4_capture_spawn_list2(int no, int flag, int ok);
void re4_capture_list_read(int list_no, const char* name);
void re4_capture_list_alive(int no, int on_off);
void re4_capture_die(int emset_no, int em_id);
/* patch 0292: count gates (sce_com.cpp): which id range, how many matched, before/after. */
void re4_capture_count_alive(int lo, int hi, int matched, int counted);
void re4_capture_destroy(int lo, int hi, int matched_count);
/* patch 0292: item setup and enemy drops (sce_at.cpp / em_sub.cpp). */
void re4_capture_item_setup(int room, int area_no, int item_id, int item_num, int waiting_type,
    int waiting_no, int ctrl_flag, int be_flg, float x, float y, float z, int taken, int found);
void re4_capture_drop(int room, int em_id, int em_type, int emset_no, int item_id, int item_num,
    float x, float y, float z, int source);
/* patch 0292: door trigger (sce_at.cpp): vanilla destination vs the fields after any
 * randomizer override, plus the lock/Ashley outcomes. */
void re4_capture_door(int room, int area_no, int key_id, int key_locked, int ashley_blocked,
    int to_stage, int to_room, int to_part, float x, float y, float z, float ang);
/* patch 0292: merchant (merchant.cpp / ss_shop.cpp): room-entry stock snapshot and txs. */
void re4_capture_merchant_init(int room, int stage);
void re4_capture_merchant_stock(int id, int num, int is_new);
void re4_capture_merchant_level(int id, int lv0, int lv1, int lv2, int lv3);
void re4_capture_buy(int item_id, int num, int price, int peseta_before, int peseta_after);
void re4_capture_sell(int item_id, int num, int price, int peseta_before, int peseta_after);
void re4_capture_tune(int item_id, int fire, int mag, int speed, int ex, int cost,
    int peseta_before, int peseta_after);
}
#endif

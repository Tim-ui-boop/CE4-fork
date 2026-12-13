/* One-shot manual melee requests from the on-screen Strike/Grapple actions. */
#include <atomic>

namespace {
std::atomic<int> gMeleeQueued{0};
std::atomic<int> gStalkerQueued{0};
}

extern "C" int re4_melee_request(int kind)
{
    if (kind != 1 && kind != 2 && kind != 8) return 0;
    gMeleeQueued.store(kind, std::memory_order_release);
    return 3;  // accepted for the next game-thread update (existing cheat-action convention)
}

extern "C" int re4_melee_take(void)
{
    return gMeleeQueued.exchange(0, std::memory_order_acq_rel);
}

extern "C" int re4_stalker_request(int kind)
{
    if (kind < 3 || kind > 7) return 0;
    gStalkerQueued.store(kind, std::memory_order_release);
    return 3;
}

extern "C" int re4_stalker_take(void)
{
    return gStalkerQueued.exchange(0, std::memory_order_acq_rel);
}

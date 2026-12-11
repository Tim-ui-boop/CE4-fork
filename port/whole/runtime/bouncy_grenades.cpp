/* Bouncy Player Grenades (True Randomizer, patch 0293).
 *
 * The launcher owns the default-off switch and the 1-10 second incendiary/flash
 * fuse. The fuse is converted to game frames from the measured live game rate,
 * so one selected second lasts the same time at 30 and 60 fps. No game state is
 * touched while the feature is off; the frame-rate hook is installed only when
 * an enabled grenade actually needs a fuse.
 */
#include "global.h"

#include <time.h>

extern "C" int re4_randomizer_config_int(const char* key, int fallback);
extern "C" void re4_add_frame_hook(void (*hook)(unsigned)); /* runtime/pad.cpp */

namespace {

int gBouncyFps = 30;
long long gBouncyFpsT0 = 0;
u32 gBouncyFpsC0 = 0;
bool gBouncyFpsHooked = false;

long long bouncyNowNs()
{
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (long long) ts.tv_sec * 1000000000LL + ts.tv_nsec;
}

int bouncyFuseFramesAtFps(int seconds, int fps)
{
    if (seconds < 1) seconds = 1;
    if (seconds > 10) seconds = 10;
    if (fps < 15 || fps > 240) fps = 30;
    return seconds * fps;
}

void bouncyFpsHook(unsigned)
{
    long long now = bouncyNowNs();
    u32 count = pG ? pG->Frame_cnt : 0;
    if (gBouncyFpsT0 == 0) {
        gBouncyFpsT0 = now;
        gBouncyFpsC0 = count;
        return;
    }
    long long elapsed = now - gBouncyFpsT0;
    if (elapsed >= 1000000000LL) {
        float measured = (float) (count - gBouncyFpsC0) * 1.0e9f / (float) elapsed;
        int rounded = (int) (measured + 0.5f);
        if (rounded >= 15 && rounded <= 240) gBouncyFps = rounded;
        gBouncyFpsT0 = now;
        gBouncyFpsC0 = count;
    }
}

void ensureBouncyFpsHook()
{
    if (!gBouncyFpsHooked) {
        gBouncyFpsHooked = true;
        re4_add_frame_hook(bouncyFpsHook);
    }
}

} // namespace

extern "C" int re4_bouncy_grenades_enabled(void)
{
    return re4_randomizer_config_int("bouncy_grenades", 0) != 0 ? 1 : 0;
}

extern "C" int re4_bouncy_grenade_fuse_frames(void)
{
    if (!re4_bouncy_grenades_enabled()) return 150;
    ensureBouncyFpsHook();
    int seconds = re4_randomizer_config_int("bouncy_grenade_fuse_seconds", 5);
    return bouncyFuseFramesAtFps(seconds, gBouncyFps);
}

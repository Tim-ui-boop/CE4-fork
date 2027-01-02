# Build B: weapon capacity increments

MethodDef 347: use `python3 .harness/analysis/build_b_reference.py 347`. This is the PC algorithm, not the Android fork's intended balance. Let S be the capacity slider as used by the roll, K the weapon's `CapacityScale`, and `N(a,b)` the PC `Next` call (upper limit excluded). The first entry also rolls: it is not simply the `CapacityStart` field. Start the running total at `CapacityStart`; each row below gives an increment, not an absolute capacity.

| PC weapon group | First increment | Later increment | IL |
|---|---|---|---|
| Handgun, Matilda, Red 9, Rifle, Punisher, Blacktail | N(1+S,S²+6) | N(1+S,(S+1)×K+2) | 03C5–03F6 |
| Shotgun, Striker, Killer 7, Riot Gun, Broken Butterfly, Hand Cannon, semi-auto rifle | N(1+S,8×S+6) | N(1+S,(S+1)×K+2) | 03FB–0429 |
| Chicago TW, TMP | N(10,20×(S+1)+1) | N(1+S,(S+1)×K+3) | 042B–045B |
| Other name (including Mine Thrower) | N(1+S,S×K+11) | N(1,K×S+2) | 045D–048C |

After drawing, round the **increment** upwards to the next multiple of five for TMP, Mine Thrower and Chicago TW, or of three for Matilda. Already divisible values stay unchanged. For Striker only, multiply the increment by ten at index 6. Add to the running total. The writer converts the total with `Convert.ToByte` and writes one byte, then advances the base address by two; stop at `CapacitySteps`. Handgun, Red 9, TMP and Mine Thrower also write the same value at base+22; both rifles at base+22 and base+44. Those are PC table mirrors, not offsets to apply to the US GameCube disc.

Test distinctions: a TMP increment of 11 becomes 15, 15 stays 15; a Matilda increment of 4 becomes 6. With a previous Striker capacity of 37 and seventh increment of 4, the new total is 77, **not** 410.

### Build B cap versus CE4's 999 option

The PC tooltip says “Capacity upgrades cap at 250.” Method 347 writes the running total through `Convert.ToByte`, which is a storage-format conversion, not a 999-capacity policy. It does **not** explicitly clamp at 250; this pass has special cases (including Striker's seventh increment ×10), so do not claim the tooltip’s normal cap holds after every exclusive-like entry. Conversely, a checked conversion above 255 can throw; do not interpret PC overflow as a valid 999 result. The shipped profiles alone do not demonstrate whether those extreme totals occur.

CE4 deliberately supports numeric exclusives above the ordinary 250 range, including Striker/Matilda values up to 999, with special effects still gated by the final upgrade. That is a fork feature, not PC parity. Compare the actual PC cap branch and CE4’s exclusive-level behavior separately; do not remove the CE4 allowance merely to mimic the PC byte writer.

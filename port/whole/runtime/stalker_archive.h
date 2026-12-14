#pragma once

#include <string.h>

namespace stalker_archive {

inline unsigned word(const unsigned char* p)
{
    return (unsigned(p[0]) << 24) | (unsigned(p[1]) << 16) | (unsigned(p[2]) << 8) | p[3];
}

inline void put(unsigned char* p, unsigned v)
{
    p[0] = v >> 24;
    p[1] = v >> 16;
    p[2] = v >> 8;
    p[3] = v;
}

// Preserve engine indices but omit the enemy REL, sound bank and unselected entries.
template <typename Read>
unsigned extract(Read read, unsigned length, unsigned char* out, unsigned capacity)
{
    constexpr unsigned count = 301;
    constexpr unsigned table = (16 + count * 8 + 31) & ~31u;
    alignas(32) unsigned char header[0x400], toc[table];
    if (length < sizeof(header) || capacity < table || !read(0, sizeof(header), header) ||
        word(header + 0x20) != 0) {
        return 0;
    }
    const unsigned body = word(header + 0x2c), size = word(header + 0x24);
    if (body < sizeof(header) || (body & 31) || body > length || size > length - body ||
        size < table || !read(body, table, toc)) {
        return 0;
    }
    const unsigned end = word(toc + 4);
    if (word(toc) != count || word(toc + 8) || word(toc + 12) || end < table || end > size ||
        (end & 31)) {
        return 0;
    }
    auto offset = [&](unsigned i) { return i < count ? word(toc + 16 + 4 * i) : end; };
    unsigned prev = table;
    for (unsigned i = 0; i < count; ++i) {
        const unsigned at = offset(i);
        if ((at & 31) || at < prev || at > end) {
            return 0;
        }
        prev = at;
    }

    memset(out, 0, table);
    put(out, count);
    unsigned used = table;
    for (unsigned i = 0; i < count; ++i) {
        const unsigned no = i + 4;
        const char* tag = nullptr;
        if ((no >= 5 && no <= 7) || (no >= 9 && no <= 15) || no == 21 || no == 22) {
            tag = "BIN";
        } else if (no == 16 || no == 18 || no == 20 || (no >= 23 && no <= 25)) {
            tag = "TPL";
        } else if (no == 0x3c || no == 0x3e || no == 0x40 || no == 0x7f || no == 0x80 || no == 0x81 || no == 0x44 || no == 0x6d || no == 0x6f || no == 0x75 || no == 0x7c || no == 0x7d || no == 0x7e || no == 0x90 || no == 0x92 || no == 0x94 || no == 0x97 || no == 0x99 || no == 0x9b || no == 0xa1 || no == 0xae || no == 0x114 || (no >= 0xba && no <= 0xc0 && !(no & 1)) || no == 0xd6) {
            tag = "FCV";
        } else if (no == 0x3d || no == 0x3f || no == 0x41 || no == 0x45 || no == 0x6e || no == 0x70 || no == 0x76 || no == 0x93 || no == 0x95 || no == 0x98 || no == 0x9a || no == 0x9c || no == 0xa2 || no == 0xaf || (no >= 0xbb && no <= 0xc1 && (no & 1))) {
            tag = "SEQ";
        }
        put(out + 16 + i * 4, used);
        if (!tag) {
            continue;
        }
        const unsigned at = offset(i), n = offset(i + 1) - at;
        if (!n || n > capacity - used || memcmp(toc + 16 + (count + i) * 4, tag, 4) ||
            !read(body + at, n, out + used)) {
            return 0;
        }
        memcpy(out + 16 + (count + i) * 4, tag, 4);
        used += n;
    }
    return used;
}

// Extract cutscene clothing entries into a compact event file for format conversion.
template <typename Read>
unsigned extractOutfit(Read read, unsigned length, unsigned char* out, unsigned capacity)
{
    alignas(32) unsigned char head[0x60], rec[64], other[64];
    if (length < sizeof(head) || capacity < 0x400 || !read(0, sizeof(head), head) ||
        memcmp(head, "event/evd/r317s00.evd", 21) != 0) return 0;
    const unsigned count = word(head + 0x48), table = word(head + 0x4c);
    if (!count || count > 128 || table < sizeof(head) || table > length || count > (length - table) / 64) return 0;
    const char* names[8] = {"event/model/ev3900/ev3901.bin", "event/model/ev3900/ev3902.bin",
                            "event/model/ev3900/ev3904.bin", "event/model/ev3900/ev3901.tpl",
                            "event/model/ev3900/ev3902.tpl", "event/model/ev3900/ev3904.tpl",
                            "em/em39/em3900.bin", "em/em39/em3900.tpl"};
    memset(out, 0, 96);
    put(out, 8);
    unsigned used = 96;
    for (unsigned k = 0; k < 8; ++k) {
        bool found = false;
        for (unsigned i = 0; i < count; ++i) {
            if (!read(table + i * 64, sizeof(rec), rec)) return 0;
            if (strncmp((const char*) rec, names[k], 47) != 0) continue;
            const unsigned at = word(rec + 48);
            if (at < table + count * 64 || at >= length || (at & 31)) return 0;
            unsigned end = length;
            for (unsigned j = 0; j < count; ++j) {
                if (!read(table + j * 64, sizeof(other), other)) return 0;
                const unsigned candidate = word(other + 48);
                if (candidate > at && candidate < end) end = candidate;
            }
            const unsigned bytes = end - at;
            if (!bytes || bytes > capacity - used || !read(at, bytes, out + used)) return 0;
            if (bytes & 31) return 0;
            put(out + 16 + k * 4, used);
            memcpy(out + 48 + k * 4, k < 3 || k == 6 ? "BIN" : "TPL", 4);
            used += bytes;
            found = true;
            break;
        }
        if (!found) return 0;
    }
    return used;
}

}  // namespace stalker_archive

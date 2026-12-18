// SPDX-License-Identifier: GPL-3.0-or-later

// How often the panel may show a new picture while this device is hot.
//
// iOS's own beat is fixed for a boot (--refresh). What can change while it runs is how fast
// the display gives a surface back: the compositor has two, and starts a frame only once the
// one before is off its surface, so a display that takes pictures less often has it, and the
// GPU behind it, draw less often. The Android app sends the limit over the battery link
// (hostlink.h, 'IDHT') as Android's thermal status changes.
#pragma once
#include <cstdint>

namespace idroid::pace {

// Limits a host may ask for; 0 takes the limit off.
inline constexpr uint32_t kMinHz = 15, kMaxHz = 240;

constexpr bool valid(uint32_t hz) { return hz == 0 || (hz >= kMinHz && hz <= kMaxHz); }

// When the next picture may be shown, for one shown at `last` (0: none) under a limit of `hz`
// where the panel refreshes `panel_hz` times a second: `now` where nothing holds it back.
// A picture that comes late moves the ones after it: none is shown early to catch up.
constexpr uint64_t next(uint64_t last, uint64_t now, uint32_t hz, uint32_t panel_hz) {
  if (!hz || !last || last > now || (panel_hz && hz >= panel_hz)) return now;
  const uint64_t due = last + 1000000000ull / hz;
  return due > now ? due : now;
}

static_assert(next(1000, 2000, 0, 120) == 2000);                       // no limit
static_assert(next(0, 2000, 30, 120) == 2000);                         // the first picture
static_assert(next(1000, 2000, 60, 60) == 2000);                       // the panel is no faster
static_assert(next(1000000000, 1001000000, 50, 120) == 1020000000);    // held to the limit
static_assert(next(1000000000, 1090000000, 50, 120) == 1090000000);    // already late
static_assert(valid(0) && valid(30) && !valid(5) && !valid(1000));

}  // namespace idroid::pace

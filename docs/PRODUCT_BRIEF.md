# SIRAJ product brief (owner's spec, December 2026)

A prayer-only Android app that is set up once, then acts outside the app: it wakes the
person, silences the phone, blocks distracting apps, verifies the prayer with phone
sensors, and learns the person so its lock fades as the habit forms.

## Rules that are never broken
1. Prayer only. No social feed, no public leaderboard, no share button by default.
2. Light on storage and battery. Sensors sleep outside the prayer window.
3. Nobody is ever trapped: "I prayed" and a limited emergency option are always reachable.
4. Calls and essential phone functions always work; incoming alerts go quiet during prayer.
5. Personal prayer data and reasons for missed prayers stay on the phone.
6. Never shame the person.
7. Android first; must work on cheap, older phones.
8. Arabic and English from launch, right-to-left layout.

## Stage 1: reliable core (build first)
- Prayer times with local mosque adjustment (done).
- Vibration only, violent, for every prayer (owner, 15 Dec 2026): people may be in class or a
  meeting. No ringtone, no chime. Only the Fajr and Tahajjud wake-up may ring, with a switch.
- Reminders before each prayer: nudge only, labelled "Asr in 10 min". Main alert over the lock screen.
- Screens say as little as possible; settings are split into small pages, never one long list.
- Live countdown in hours, minutes and seconds.
- Prayer-time silence via Do Not Disturb for the prayer window.
- System-wide app blocking at prayer time: user-chosen apps (default all), released after
  iqamah or the user's set duration. Calls stay available.
- Emergency limited to 3 a day (2 or 3 in settings), remaining count shown. "I prayed" on
  every lock state, including Fajr.
- Fajr wake-up alarm (walk to stop); Tahajjud settings.
- Self-healing health check with a test alarm; re-prompt after system updates.
- New font system and type scale (clean warm sans + elegant serif), Arabic counterpart.
- Done when: on a cheap phone, silent and DND, the alert wakes the person five days in a row;
  lock and silence start/end on time with no manual step; setup under three minutes.

## Stage 2: accountability and language
- Lost-time screen after a missed prayer: time passed, compulsory tap-only reason
  (asleep, work/study, travelling, family/home, unwell/exhausted, forgot, chose not to pray),
  "I prayed" always on it, gentle tone, reasons stay on the phone.
- Arabic and English chosen at setup and in settings (fluent translation, not machine).
- If-then plan at setup, weak-prayer detection, rule-based strictness ladder.

## Stage 3: learning
- On-device contextual bandit for lock strength, reminder timing and cue; eases off when
  uninstall risk shows. Reasons, routine and weather feed it. Event-based cues.

## Stage 4: sensor verification (one at a time, each tested)
- Masjid mode: starts on "I'm going to pray", ends on leaving; place + steps + stay. While-in-use
  location only, never background (built, needs phone testing).
- Fajr wake confirmation: phone-on-bed sensing that the person got up and walked.
- Home mode: rak'ah pattern from a phone in the trouser pocket (rules, no training data yet), "I prayed"
  as fallback (built, needs testing with real prayers, positions and clothing).

## Stage 5: delight
- Private, variable rewards after verified prayers (verified sources only), fading over time.
- Khushu sensing only if a small test shows steadiness can be measured.

## Known limits (be honest with users)
- No normal Android app can prevent powering off; the lock resumes on restart within the window.
- App blocking needs an Accessibility service; sideloaded apps on Android 13+ must first be
  given "Allow restricted settings".
- DND exceptions the user set (starred contacts, alarms) are respected.

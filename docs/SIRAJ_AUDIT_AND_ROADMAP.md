# SIRAJ — Audit and Build Roadmap

_Written 2026-12-01, against branch `siraj/integrated-agent-stage` (PR #9, CI green at tip)._

> **سِرَاج** — "a lamp". The Qur'an calls the Prophet ﷺ *sirājan munīrā*, "a light-giving lamp" (al-Aḥzāb 33:46).
> A lamp does not ask to be looked at. It lets you see everything else.
> That is the product: **a layer over the phone, not another app inside it.**

---

## 1. Where the code actually is

| Fact | Detail |
|---|---|
| Real working branch | `siraj/integrated-agent-stage`: 250 commits ahead of `main`, every other `siraj/*` branch is (almost) merged into it. `main` is stale. |
| Size | 226 Kotlin files, ~21.8k lines. SIRAJ core under `com.jannahos.siraj.*` is ~1.9k lines, with unit tests. |
| Already built | Command parser + orchestrator, device-action policy with confirmation gate, action history, Android action executor (reminders, prayer/Quran/bedtime lock, DND), Quran/Hadith/Tafsir evidence retrieval with provenance, local memory store, OCR (ML Kit), bring-your-own-key AI provider, voice input + TTS on the SIRAJ screen. |
| Package | `applicationId = com.jannah.ramadan`, namespace `com.jannahos`. **The handoff says `com.jannah.app2`; the code does not.** Pick the final ID once, before any public release (suggest `app.siraj`). |
| Build | `compileSdk/targetSdk 36`, R8 minify **on**, release signing removed from source, CI runs unit tests + lint + debug assemble on `siraj/**`. |

### Critical findings

1. **The signing key is public.** `jannah.keystore` and its password (`jannah123`) are in `main`'s history on a public repo. Anyone can sign an APK that installs as an "update" of builds signed with it. Treat that key as burned: generate a new keystore, keep it out of git, and store it in GitHub Actions secrets.
2. **The repo is 1.3 GB** because of history (APKs and a 51 MB hadith JSON). Shallow clones work; full clones take forever. When SIRAJ gets its final package ID, start a **fresh repository** from this branch's tree, with large data in Git LFS or downloaded on first run.
3. **Feature sprawl.** ~60 `*Store`/`*Log`/`*Tracker` files (StruggleTracker, CharacterLog, DeedsEngine, SadaqahLog, WeeklyReview, IntegrityStore…) are the measuring and gamifying features the philosophy forbids. Most should be deleted, not hidden.
4. **Alarm collisions (fixed in this pass).** The old request codes overlapped between consecutive days, so tomorrow's adhan alarm silently replaced today's +3-minute reminder.
5. **Lock screen showed only an alarm icon (fixed in this pass).** See §2.
6. `PrePrayerReceiver` was dead code (never registered). Removed.

---

## 2. Fixed in this pass: the Living Prayer Card

Each prayer now has **one** notification that evolves in place on the lock screen:

```
Asr in 15 min        ⏱ 14:59    (silent, 15 min before adhan)
Asr · Adhan          ⏱ 09:59    (vibrates 10 s, counts down to iqamah)
Asr · Iqamah in 4 min ⏱ 03:59   (vibrates 3 s)
Asr · Iqamah now               (opens prayer screen)
```

- `VISIBILITY_PUBLIC` on the channel **and** the notification, plus an identical `publicVersion`, so Samsung One UI's "hide content" setting doesn't redact it.
- A crescent glyph (`ic_stat_prayer`) replaces the generic alarm-clock icon, so a prayer alert is never mistaken for a call or message.
- The countdown is drawn by the system (`setChronometerCountDown`), so it costs no wakeups or battery.
- New channel IDs (`siraj_prayer_*_v2`) because Android never lets an app change an existing channel's lock-screen visibility.
- Files: `PrayerNotifications.kt` (new), `PrayerReminderReceiver.kt`, `PrayerReminderScheduler.kt`, `AdhanService.kt`, `PrayerNotificationsTest.kt`.

---

## 3. What SIRAJ is

**SIRAJ is an operating layer that arranges your phone around your prayers, so you rarely need to open anything.**

You set it up once. After that you meet it on the lock screen, in the notification shade, in a Quick Settings tile, when you hold the power button, and at the moment you reach for a distracting app. The app itself is the control room, not the destination.

### Why this design, backed by research

| Principle | Evidence | What SIRAJ does |
|---|---|---|
| Anchor behaviour to existing cues, not clock times | Gollwitzer, *Implementation intentions* (American Psychologist, 1999): "when X, I will Y" plans strongly raise follow-through. BJ Fogg, *Tiny Habits* (2019): anchor a new habit to an existing routine. | The five prayers are the anchors. "After Asr, revise for 25 minutes." "After Isha, call my mother." SIRAJ schedules against prayer times, not 4:37 PM. |
| Friction beats willpower | Thaler & Sunstein, *Nudge* (2008); Nir Eyal, *Indistractable* (2019): use pre-commitment and friction to stop distraction. | A pause screen when you open chosen apps during salah windows or after Isha. Not a block, a pause with your own stated intention shown back to you. |
| Rewards and scores kill intrinsic motivation | Deci, Koestner & Ryan, meta-analysis (Psychological Bulletin, 1999): tangible rewards undermine intrinsic motivation. | **No streaks, points, scores or charts anywhere.** |
| Attention residue | Sophie Leroy (2009); Cal Newport, *Deep Work* (2016): switching tasks leaves residue that reduces focus. | Notifications that arrive during salah are held and released after, with a one-line summary. You return to prayer without residue. |
| The heart and the gaze | Ibn al-Qayyim, *al-Jawāb al-Kāfī*: guarding the gaze and its effect on the heart. al-Ghazālī, *Iḥyāʾ*, Book on Disciplining the Soul: change the environment before relying on resolve. | The bedtime layer and the late-night pause target the hours when the worst scrolling happens. |
| Dopamine without addiction | Delight from capability (doing something you couldn't easily do before), not variable rewards (Eyal, *Hooked*, describes exactly what we refuse to build). | Voice: "SIRAJ, prepare my phone for Fajr" does five things in one sentence. That's the "wow". |

### The seven surfaces (the product is here, not in screens)

1. **Living Prayer Card** (lock screen, done): one evolving card per prayer with a countdown.
2. **Salah Shield** (`NotificationListenerService`, new): during each prayer window, holds non-essential notifications and releases them afterwards with a summary like "While you prayed: 4 WhatsApp, 1 email from Ama." Calls and starred contacts always come through. *I'm not aware of any Islamic app that does this.*
3. **Intention Gate** (existing `FocusAccessibilityService`, repurposed): opening a chosen app inside a protected window shows a 5-second screen with the intention you wrote yourself ("I want to stop wasting Isha on TikTok"), then **you** choose whether to continue. Nothing is logged or scored.
4. **Hold-power SIRAJ** (`VoiceInteractionService` / `ACTION_ASSIST`, new): SIRAJ can be set as the phone's digital assistant, so holding power or home opens a voice sheet over any app. "SIRAJ, I have 20 minutes before Maghrib." This is the realistic version of "Hey SIRAJ"; always-on hotword detection isn't available to third-party apps.
5. **Prayer-anchored intentions** (existing reminder engine plus a parser): "after Isha", "before Fajr", "between Asr and Maghrib" become first-class times.
6. **Quick Settings tile + widget** (existing): one tap for "I'm about to pray" (DND and Shield on until iqamah + 15 min, then everything restored).
7. **Night layer** (existing bedtime and face-down features): after Isha + N minutes, the Intention Gate tightens, the screen leans warm, and Al-Mulk is offered once.

### Platform limits (so we don't promise what Android won't allow)

- No silent grayscale or Digital Wellbeing control without ADB (`WRITE_SECURE_SETTINGS`). Possible later as an optional ADB-granted power mode.
- Accessibility and notification-listener permissions get strict Play Store review. They need a clear in-app disclosure and a prominent-disclosure video.
- Full-screen intents on Android 14+ are limited to alarm and calling apps. A prayer alarm qualifies, but the user has to grant it; ask during setup.
- Background activity launches are blocked, so the iqamah step stays a notification with a tap-through.

---

## 4. Status (updated 2026-12-02, branch `siraj/living-prayer-card`)

| Item | State |
|---|---|
| Living Prayer Card (lock screen) | **Built, CI green** |
| Salah Shield (notification listener, snooze until window ends, summary) | **Built, CI green**: `siraj/layer/SalahShieldService.kt`, `ShieldReleaseReceiver.kt` |
| Intention Gate (your words, 5 s, then you decide) | **Built, CI green**: `siraj/layer/IntentionGate*.kt`, hooked into `FocusAccessibilityService` |
| Pray now (tile, button, voice command, optional DND, auto-restore) | **Built, CI green**: `PrayNowTileService.kt`, `PrayNow` |
| Prayer-anchored reminders ("after Isha", "20 min before Fajr") | **Built, CI green**: `PrayerAnchors.kt`, wired into `parseDeviceAction` |
| Hold to speak (SIRAJ as digital assistant) | **Built, CI green**: `SirajAssistActivity` (`ACTION_ASSIST`) |
| Night window | **Built, CI green**: Intention Gate from Isha + N until Fajr |
| Layer settings screen | **Built, CI green**: You → The Layer |
| Tracking/scoring removed | **Done**: 44 files, ~5.3k lines; 196 Kotlin files remain |
| Tested on a real phone | **Not yet** |

## 5. Still open

**Needs your decision**
- Final package ID (suggest `app.siraj`) and a new signing key stored in GitHub Actions secrets. The old key is public and must not be reused.
- Fresh repository from this branch (the current one is 1.3 GB of history).

**Next engineering**
- Test on a real phone, especially Samsung One UI: lock-screen card, Shield snoozing, gate launch from accessibility, assistant role.
- Play Store prominent-disclosure screens for accessibility and notification access.
- Multi-step voice plans ("prepare my phone for Fajr") through the existing confirmation gate.
- Launcher icon (lamp glyph) and store screenshots built around the lock screen, Shield summary and voice sheet.
- Remaining dead code sweep (resources and helpers only the deleted screens used).

**Never:** feeds, streaks, scores, leaderboards, social features, analytics SDKs.

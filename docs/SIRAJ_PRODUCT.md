# SIRAJ — Product and Architecture

_Agreed direction, 2026-12-02. Supersedes the feature lists in older docs._

> **SIRAJ is free to belong to, and premium to extend.**
> A complete, offline-first Muslim productivity system that works mostly outside the app,
> with an optional paid intelligence layer for the things that cost money to run.

## 1. What SIRAJ is

An intelligent Islamic layer over the phone. It arranges your device around salah, puts the Quran and hadith one shortcut away wherever you write, and takes real actions when you ask. It has no feed, no streaks and no scores.

Five capabilities, one product:

| Capability | Today | Later |
|---|---|---|
| **Conversational interaction** | Text and voice commands (deterministic phrases), hold-power assistant | Natural-language conversation (Plus) |
| **Personal intelligence** | Local memory, prayer-anchored time ("after Isha") | Personal AI context across notes and routines (Plus) |
| **Action and automation** | Pray now, Salah Shield, Intention Gate, locks, reminders, DND, all behind a confirmation gate | Multi-step plans ("prepare me for tomorrow") (Plus) |
| **Islamic intelligence** | Offline Quran (6,236 ayahs, translation), 34,574 hadith, Nawawi 40, sourced answers | AI explanation with attributed sources (Plus) |
| **A new digital experience** | Living Prayer Card, Today home, Smart Notes with summon, lamp identity | — |

## 2. Free and Plus

**Rule:** Quran, hadith, prayer and the layer are never paywalled. Plus charges only for what costs SIRAJ money per use: cloud AI, voice understanding and sync.

| | **SIRAJ Free**: complete and offline | **SIRAJ Plus**: subscription |
|---|---|---|
| Prayer | Times, Living Prayer Card, adhan/iqamah alerts, Qibla, Jumu'ah | — |
| Layer | Salah Shield, Intention Gate, Night window, Pray now, locks | — |
| Quran | Reader, Mushaf pages, search, plan, bookmarks | AI tafsir assistant with cited sources |
| Notes | Smart Notes with `/q` `/h` `/n` summon, share, backup | Ask questions across your notes; auto-linking of sources |
| Commands | Fixed text and voice commands, prayer-anchored reminders | Free-form conversation and voice, multi-step plans, natural-language automations |
| Data | Local, encrypted, manual backup | Optional end-to-end-encrypted sync |
| Ads | **Never** | **Never** |

Pricing is not set yet. It depends on measured AI cost per active user. Use Play regional pricing (prices well below US levels in West Africa and South Asia), offer monthly and annual plans with the discount shown plainly, and start with a single subscription; add usage credits only if real data calls for them.

## 3. Architecture

```
 User ─▶ SIRAJ Interface (Today · Quran · Notes · SIRAJ · You · lock screen · tiles · assistant)
          │
          ▼
   Input (text / voice / shortcut)
          │
          ▼
   Orchestrator ──▶ Deterministic parser  (free, offline: commands, /q /h /n, prayer anchors)
          │      └─▶ AI intent model      (Plus, cloud, via SIRAJ Cloud)
          ▼
   Structured intent  (SirajAction / SirajDeviceAction / SummonQuery)
          │
          ▼
   Policy & safety validator  (permissions, confirmation, evidence policy for religious claims)
          │
          ▼
   Deterministic executor ─▶ Android (alarms, notification listener, accessibility, DND, tiles)
          │
          ▼
   Feedback + action history (local)
```

**Non-negotiable:** the AI never executes code or touches the device directly. It only proposes structured actions; the deterministic policy and executor decide. This is already how the code works (`siraj/actions/*`).

### Code map (branch `siraj/living-prayer-card`)

| Layer | Package |
|---|---|
| Interface | `ui/` (HomeScreen, `ui/quran/*`, NotesScreen, LayerScreen, SirajScreen) |
| Orchestrator and parsing | `siraj/core/*`, `ui/screens/SirajScreen.parseDeviceAction`, `siraj/notes/Summon.kt`, `siraj/layer/PrayerAnchors.kt` |
| Knowledge | `siraj/knowledge/*`, `siraj/notes/SummonResolver.kt`, `QuranTextStore`, `QuranSearchEngine` |
| Policy and execution | `siraj/actions/*` |
| The layer | `siraj/layer/*`, `PrayerNotifications`, `PrayerReminderScheduler` |
| AI (bring-your-own-key today) | `siraj/ai/*` |

## 4. What Plus needs before it can ship

1. **SIRAJ Cloud**: a small server that holds the model API key, enforces per-user limits and verifies Google Play purchase tokens. The app must never ship a model key.
2. **Play Billing**: one subscription product (monthly and annual base plans) in Play Console, with an `Entitlements` module in the app reading purchase state, verified server-side.
3. **Cost model**: measure tokens per conversation in a closed beta before setting prices.
4. **Policy**: Play's AI-generated content rules (in-app reporting of offensive output) and a clear "AI can be wrong; check the cited source" line on religious answers.

Until then, the existing bring-your-own-key AI provider stays available to anyone who wants it.

## 5. What SIRAJ will not become

Not another prayer-time app, Quran reader with a chatbot bolted on, habit tracker, task manager in Islamic colours, generic chatbot, social network or content feed, or anything that measures someone's religion.

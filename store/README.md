# SIRAJ store assets

Regenerate with `python store/build.py` (needs Chrome or Edge). HTML sources land in `src/`, PNGs in `png/`.

| File | Use on Google Play | Size |
|---|---|---|
| `png/01_lockscreen.png` … `png/06_principles.png` | Phone screenshots (order matters: lock screen first) | 1080×1920 |
| `png/feature_graphic.png` | Feature graphic | 1024×500 |
| `png/icon_512.png` | App icon | 512×512 |

The screenshots are designed mockups of real features on branch `siraj/living-prayer-card`. Before publishing, replace or check them against captures from a real device so the listing matches the shipped app. Other apps are shown with generic names (Messages, Mail, Social, Scroll) on purpose: no third-party brands.

**Icon:** a lamp in a niche, from Ayat an-Nur (24:35). A cream mihrab arch with an ember flame, on deep ink. The Android adaptive icon is in `app/src/main/res/drawable/ic_launcher_*.xml` and includes a monochrome layer for themed icons.

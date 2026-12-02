"""Builds SIRAJ Play Store assets.

    python store/build.py

Writes HTML sources to store/src/ and renders PNGs to store/png/ with headless
Chrome (or Edge). Screenshots are 1080x1920, the feature graphic 1024x500 and
the icon 512x512, which are the sizes Google Play asks for.
"""
import os
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SRC = ROOT / "src"
PNG = ROOT / "png"

INK = "#140D0A"
INK2 = "#241713"
CREAM = "#F4EDE2"
SAND = "#EFE6D6"
EMBER = "#C2410C"
EMBER_LIGHT = "#F08A3C"
MUTED = "#7A6656"

ICON_SVG = """
<svg viewBox="0 0 108 108" xmlns="http://www.w3.org/2000/svg" class="{cls}">
  <defs>
    <radialGradient id="bg{uid}" cx="54" cy="60" r="62" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#3A1F14"/><stop offset="1" stop-color="#140D0A"/>
    </radialGradient>
    <linearGradient id="fl{uid}" x1="54" y1="44.5" x2="54" y2="72.6" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#F08A3C"/><stop offset="1" stop-color="#C2410C"/>
    </linearGradient>
  </defs>
  {bg}
  <path d="M38.5,79 L38.5,53 C38.5,41.5 46,34 54,28.5 C62,34 69.5,41.5 69.5,53 L69.5,79"
        fill="none" stroke="#F4EDE2" stroke-width="3.4" stroke-linecap="round" stroke-linejoin="round"/>
  <path d="M33,79.5 L75,79.5" stroke="#F4EDE2" stroke-width="3.4" stroke-linecap="round"/>
  <path d="M54,44.5 C58.4,52.2 63.2,57.4 63.2,63.6 C63.2,69.1 59.1,72.6 54,72.6 C48.9,72.6 44.8,69.1 44.8,63.6 C44.8,57.4 49.6,52.2 54,44.5 Z" fill="url(#fl{uid})"/>
  <path d="M54,56.5 C56.1,60.2 58.1,62.3 58.1,65.2 C58.1,67.9 56.3,69.6 54,69.6 C51.7,69.6 49.9,67.9 49.9,65.2 C49.9,62.3 51.9,60.2 54,56.5 Z" fill="#FCE3BF"/>
</svg>"""


def icon(cls="", uid="a", background=True):
    bg = f'<rect width="108" height="108" fill="url(#bg{uid})"/>' if background else ""
    return ICON_SVG.format(cls=cls, uid=uid, bg=bg)


CRESCENT = """<svg viewBox="0 0 24 24" class="glyph"><path fill="currentColor"
 d="M13.5,2.6A9.5,9.5 0,1 0,21.4 14.5A7.6,7.6 0,1 1,13.5 2.6Z"/><path fill="currentColor"
 d="M18.6,3.2l0.85,1.75 1.75,0.85 -1.75,0.85 -0.85,1.75 -0.85,-1.75 -1.75,-0.85 1.75,-0.85z"/></svg>"""

BASE_CSS = f"""
* {{ box-sizing: border-box; margin: 0; padding: 0; }}
html, body {{ width: 1080px; height: 1920px; overflow: hidden; }}
body {{ font-family: 'Segoe UI', Roboto, system-ui, sans-serif; -webkit-font-smoothing: antialiased; }}
.frame {{ position: relative; width: 1080px; height: 1920px; overflow: hidden; }}
.light {{ background: {SAND}; color: {INK}; }}
.dark {{ background: radial-gradient(120% 70% at 50% 0%, #2C1A13 0%, {INK} 60%); color: {CREAM}; }}
.copy {{ position: absolute; top: 120px; left: 96px; right: 96px; }}
.eyebrow {{ font-size: 26px; letter-spacing: 7px; font-weight: 600; color: {EMBER}; }}
.dark .eyebrow {{ color: {EMBER_LIGHT}; }}
h1 {{ font-family: Georgia, 'Times New Roman', serif; font-weight: 400; font-size: 82px; line-height: 1.08;
      letter-spacing: -1px; margin-top: 30px; }}
.sub {{ font-size: 34px; line-height: 1.42; margin-top: 30px; color: {MUTED}; max-width: 860px; }}
.dark .sub {{ color: #B7A797; }}
.phone {{ position: absolute; left: 120px; top: 640px; width: 840px; height: 1700px; border-radius: 84px;
          background: #000; padding: 16px; box-shadow: 0 40px 120px rgba(20,13,10,.35); }}
.dark .phone {{ box-shadow: 0 40px 140px rgba(0,0,0,.6), 0 0 0 2px #3a2a22; }}
.screen {{ position: relative; width: 100%; height: 100%; border-radius: 70px; overflow: hidden; }}
.status {{ display: flex; justify-content: space-between; padding: 30px 56px 0; font-size: 26px; font-weight: 600; }}
.glyph {{ width: 100%; height: 100%; }}
.chip {{ display: inline-flex; align-items: center; gap: 10px; }}
"""


def page(body, extra_css="", size=(1080, 1920)):
    w, h = size
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{BASE_CSS}
html, body {{ width: {w}px; height: {h}px; }}
{extra_css}</style></head><body>{body}</body></html>"""


def copy(eyebrow, headline, sub):
    return f'<div class="copy"><div class="eyebrow">{eyebrow}</div><h1>{headline}</h1><div class="sub">{sub}</div></div>'


# ── 1. Lock screen ──────────────────────────────────────────────────────────
def shot_lockscreen():
    css = f"""
    .wall {{ background: linear-gradient(170deg, #3B2418 0%, #1B120E 55%, #0E0907 100%); color: #fff; }}
    .clock {{ text-align: center; margin-top: 120px; }}
    .clock .t {{ font-size: 190px; font-weight: 300; letter-spacing: -4px; line-height: 1; }}
    .clock .d {{ font-size: 32px; opacity: .8; margin-top: 18px; }}
    .notif {{ margin: 0 34px; background: rgba(250,246,240,.94); color: {INK}; border-radius: 44px; padding: 34px 38px; }}
    .notif + .notif {{ margin-top: 16px; }}
    .n-head {{ display: flex; align-items: center; gap: 14px; font-size: 24px; color: {MUTED}; }}
    .n-icon {{ width: 44px; height: 44px; border-radius: 50%; background: {EMBER}; color: #fff; padding: 9px; }}
    .n-title {{ font-size: 36px; font-weight: 700; margin-top: 18px; display: flex; justify-content: space-between; }}
    .n-body {{ font-size: 30px; margin-top: 8px; color: #3B3531; }}
    .count {{ color: {EMBER}; font-variant-numeric: tabular-nums; font-weight: 700; }}
    .grey {{ opacity: .72; }}
    .grey .n-icon {{ background: #8a8a8a; }}
    .stack {{ margin-top: 150px; }}
    .hint {{ text-align: center; font-size: 24px; opacity: .55; margin-top: 60px; }}
    """
    body = f"""<div class="frame dark">
    {copy("SIRAJ", "Know it’s prayer time<br>without unlocking.", "One card per prayer on your lock screen, with a live countdown to iqamah. Never mistaken for a message.")}
    <div class="phone"><div class="screen wall">
      <div class="status"><span>1:14</span><span>●●● 82%</span></div>
      <div class="clock"><div class="t">1:14</div><div class="d">Wednesday, 2 December</div></div>
      <div class="stack">
        <div class="notif">
          <div class="n-head"><div class="n-icon">{CRESCENT}</div>SIRAJ · Prayer time · now</div>
          <div class="n-title"><span>Dhuhr · Adhan</span><span class="count">⏱ 09:41</span></div>
          <div class="n-body">It is time for Dhuhr. Iqamah at 1:24 PM.</div>
        </div>
        <div class="notif grey">
          <div class="n-head"><div class="n-icon"></div>Messages · 12m</div>
          <div class="n-body" style="margin-top:12px">2 new messages</div>
        </div>
      </div>
      <div class="hint">Swipe up to unlock</div>
    </div></div></div>"""
    return page(body, css)


# ── 2. Salah Shield ─────────────────────────────────────────────────────────
def shot_shield():
    css = f"""
    .shade {{ background: #EDE7DF; color: {INK}; }}
    .qs {{ display: flex; gap: 18px; padding: 40px 40px 10px; }}
    .qs div {{ flex: 1; height: 110px; border-radius: 55px; background: #DCD3C8; }}
    .qs .on {{ background: {EMBER}; }}
    .card {{ margin: 22px 34px 0; background: #fff; border-radius: 44px; padding: 36px 40px; }}
    .h {{ display: flex; align-items: center; gap: 14px; font-size: 24px; color: {MUTED}; }}
    .ic {{ width: 44px; height: 44px; border-radius: 50%; background: {EMBER}; color: #fff; padding: 9px; }}
    .title {{ font-family: Georgia, serif; font-size: 46px; margin-top: 20px; }}
    .rows {{ margin-top: 26px; }}
    .row {{ display: flex; justify-content: space-between; font-size: 32px; padding: 20px 0; border-top: 1px solid #EEE6DC; }}
    .row b {{ color: {EMBER}; }}
    .foot {{ font-size: 27px; color: {MUTED}; margin-top: 18px; }}
    .back {{ opacity: .9; }}
    .back .ic {{ background: #9b938b; }}
    .small {{ font-size: 30px; margin-top: 12px; }}
    """
    body = f"""<div class="frame light">
    {copy("SALAH SHIELD", "Your phone waits<br>while you pray.", "From the adhan until the prayer ends, non-urgent notifications are held. Calls and alarms still reach you.")}
    <div class="phone"><div class="screen shade">
      <div class="status"><span>1:41</span><span>82%</span></div>
      <div class="qs"><div></div><div></div><div class="on"></div><div></div></div>
      <div class="card">
        <div class="h"><div class="ic">{CRESCENT}</div>SIRAJ · Salah Shield · now</div>
        <div class="title">While you prayed</div>
        <div class="rows">
          <div class="row"><span>Messages</span><b>4</b></div>
          <div class="row"><span>Mail</span><b>2</b></div>
          <div class="row"><span>Social</span><b>1</b></div>
        </div>
        <div class="foot">They are back in your notifications.</div>
      </div>
      <div class="card back"><div class="h"><div class="ic"></div>Messages · 22m</div><div class="small">Are we still meeting after Asr?</div></div>
      <div class="card back"><div class="h"><div class="ic"></div>Mail · 19m</div><div class="small">Your weekly summary is ready</div></div>
    </div></div></div>"""
    return page(body, css)


# ── 3. Intention Gate ───────────────────────────────────────────────────────
def shot_gate():
    css = f"""
    .gate {{ background: #141010; color: {CREAM}; padding: 0 64px; }}
    .g-top {{ margin-top: 70px; }}
    .g-brand {{ color: {EMBER}; font-size: 22px; letter-spacing: 6px; font-weight: 600; }}
    .g-ctx {{ color: #9C8F84; font-size: 30px; margin-top: 18px; }}
    .g-mid {{ margin-top: 110px; }}
    .g-you {{ color: #9C8F84; font-size: 28px; }}
    .g-q {{ font-family: Georgia, serif; font-size: 60px; line-height: 1.2; margin-top: 26px; }}
    .g-ask {{ font-size: 32px; color: rgba(244,237,226,.8); margin-top: 44px; }}
    .g-btns {{ position: absolute; left: 64px; right: 64px; top: 930px; text-align: center; }}
    .g-close {{ background: {EMBER}; border-radius: 30px; padding: 38px; font-size: 34px; font-weight: 600; }}
    .g-open {{ color: #9C8F84; opacity: .45; font-size: 30px; margin-top: 34px; }}
    """
    body = f"""<div class="frame light">
    {copy("INTENTION GATE", "A pause,<br>in your own words.", "Open a distracting app during prayer time and SIRAJ shows you what you wrote. Then you decide.")}
    <div class="phone"><div class="screen gate">
      <div class="status" style="padding:30px 0 0"><span>4:07</span><span>79%</span></div>
      <div class="g-top"><div class="g-brand">SIRAJ</div><div class="g-ctx">It is Asr time. This window closes in 18 min.</div></div>
      <div class="g-mid">
        <div class="g-you">You wrote:</div>
        <div class="g-q">“I don’t want to give my prayer time to my feed.”</div>
        <div class="g-ask">Do you still want to open Scroll?</div>
      </div>
      <div class="g-btns"><div class="g-close">Close Scroll</div><div class="g-open">Open anyway in 4</div></div>
    </div></div></div>"""
    return page(body, css)


# ── 4. Hold to speak ────────────────────────────────────────────────────────
def shot_voice():
    css = f"""
    .app {{ background: linear-gradient(#2a201b, #17110e); }}
    .ghost {{ margin: 50px 50px; height: 200px; border-radius: 40px; background: rgba(255,255,255,.06); }}
    .sheet {{ position: absolute; left: 0; right: 0; top: 330px; bottom: 0; background: {CREAM}; color: {INK};
              border-radius: 64px 64px 0 0; padding: 56px 54px; }}
    .lamp {{ width: 96px; height: 96px; border-radius: 26px; overflow: hidden; }}
    .wave {{ display: flex; gap: 10px; align-items: center; height: 90px; margin: 30px 0 10px; }}
    .wave i {{ display: block; width: 12px; border-radius: 6px; background: {EMBER}; }}
    .said {{ font-family: Georgia, serif; font-size: 48px; line-height: 1.25; }}
    .plan {{ margin-top: 36px; border: 2px solid #E2D6C6; border-radius: 40px; padding: 38px; background: #fff; }}
    .plan .k {{ font-size: 24px; letter-spacing: 4px; color: {EMBER}; font-weight: 600; }}
    .plan .v {{ font-size: 36px; margin-top: 16px; line-height: 1.35; }}
    .plan .when {{ font-size: 30px; color: {MUTED}; margin-top: 12px; }}
    .btns {{ display: flex; gap: 20px; margin-top: 34px; }}
    .btns div {{ flex: 1; text-align: center; border-radius: 26px; padding: 28px; font-size: 30px; font-weight: 600; }}
    .yes {{ background: {EMBER}; color: #fff; }} .no {{ background: #EEE6DC; color: {INK}; }}
    """
    bars = "".join(f'<i style="height:{h}px"></i>' for h in [18, 34, 58, 80, 52, 30, 64, 88, 46, 24, 40, 70, 36, 20, 12])
    body = f"""<div class="frame dark">
    {copy("HOLD TO SPEAK", "Speak. SIRAJ plans<br>around your salah.", "Hold the power button in any app. Time a reminder to a prayer, start Pray now, or ask about an ayah.")}
    <div class="phone"><div class="screen app">
      <div class="status" style="color:#fff"><span>6:52</span><span>64%</span></div>
      <div class="ghost"></div>
      <div class="sheet">
        <div class="lamp">{icon(uid="v")}</div>
        <div class="wave">{bars}</div>
        <div class="said">“Remind me after Isha to call my mother.”</div>
        <div class="plan">
          <div class="k">REMINDER</div>
          <div class="v">Call my mother</div>
          <div class="when">After Isha · today, 8:12 PM</div>
          <div class="btns"><div class="yes">Confirm</div><div class="no">Cancel</div></div>
        </div>
      </div>
    </div></div></div>"""
    return page(body, css)


# ── 5. Pray now tile ────────────────────────────────────────────────────────
def shot_praynow():
    css = f"""
    .qsbg {{ background: #1C1512; color: #fff; padding: 0 34px; }}
    .grid {{ display: grid; grid-template-columns: 1fr 1fr; gap: 18px; margin-top: 50px; }}
    .tile {{ height: 150px; border-radius: 48px; background: #2E2420; display: flex; align-items: center; gap: 22px;
             padding: 0 36px; font-size: 30px; color: #D9CFC6; }}
    .tile .d {{ width: 46px; height: 46px; border-radius: 50%; background: #4A3C35; }}
    .tile.on {{ background: {EMBER}; color: #fff; font-weight: 600; }}
    .tile.on .g {{ width: 52px; height: 52px; }}
    .card {{ margin-top: 44px; background: rgba(250,246,240,.95); color: {INK}; border-radius: 44px; padding: 36px 40px; }}
    .h {{ display: flex; align-items: center; gap: 14px; font-size: 24px; color: {MUTED}; }}
    .ic {{ width: 44px; height: 44px; border-radius: 50%; background: {EMBER}; color: #fff; padding: 9px; }}
    .t {{ font-size: 38px; font-weight: 700; margin-top: 16px; display: flex; justify-content: space-between; }}
    .t span:last-child {{ color: {EMBER}; }}
    .b {{ font-size: 30px; color: #3B3531; margin-top: 8px; }}
    .act {{ margin-top: 24px; font-size: 28px; font-weight: 700; color: {EMBER}; letter-spacing: 1px; }}
    """
    lamp_glyph = """<svg viewBox="0 0 24 24" class="g"><path d="M6,21 L6,11.5 C6,7.8 8.6,5.3 12,3 C15.4,5.3 18,7.8 18,11.5 L18,21 M4,21.2 L20,21.2" fill="none" stroke="#fff" stroke-width="1.8" stroke-linecap="round"/><path fill="#fff" d="M12,9.5 C13.6,12.3 15.3,14.1 15.3,16.3 C15.3,18.3 13.8,19.5 12,19.5 C10.2,19.5 8.7,18.3 8.7,16.3 C8.7,14.1 10.4,12.3 12,9.5 Z"/></svg>"""
    body = f"""<div class="frame light">
    {copy("PRAY NOW", "One tap before you<br>stand for prayer.", "Notifications are held and Do Not Disturb turns on. When you are done, everything comes back.")}
    <div class="phone"><div class="screen qsbg">
      <div class="status" style="padding:30px 22px 0"><span>5:31</span><span>71%</span></div>
      <div class="grid">
        <div class="tile"><div class="d"></div>Internet</div>
        <div class="tile"><div class="d"></div>Bluetooth</div>
        <div class="tile on">{lamp_glyph}In prayer</div>
        <div class="tile"><div class="d"></div>Flashlight</div>
        <div class="tile"><div class="d"></div>Do Not Disturb</div>
        <div class="tile"><div class="d"></div>Auto-rotate</div>
      </div>
      <div class="card">
        <div class="h"><div class="ic">{CRESCENT}</div>SIRAJ · Salah Shield</div>
        <div class="t"><span>In prayer</span><span>⏱ 23:12</span></div>
        <div class="b">Notifications are held until you return.</div>
        <div class="act">I’M BACK</div>
      </div>
    </div></div></div>"""
    return page(body, css)


# ── 6. Principles ───────────────────────────────────────────────────────────
def shot_principles():
    css = f"""
    .big {{ position: absolute; left: 96px; top: 200px; width: 240px; height: 240px; border-radius: 56px; overflow: hidden;
            box-shadow: 0 30px 90px rgba(0,0,0,.55); }}
    .copy2 {{ position: absolute; left: 96px; right: 96px; top: 540px; }}
    .copy2 h1 {{ font-size: 96px; }}
    .ar {{ font-size: 54px; color: {EMBER_LIGHT}; margin-top: 18px; font-family: 'Segoe UI', 'Noto Naskh Arabic', serif; }}
    .list {{ position: absolute; left: 96px; right: 96px; top: 1110px; }}
    .li {{ display: flex; gap: 30px; padding: 34px 0; border-top: 1px solid rgba(244,237,226,.14); font-size: 36px; line-height: 1.35; }}
    .li b {{ color: {EMBER_LIGHT}; font-weight: 600; min-width: 64px; font-family: Georgia, serif; }}
    .li span {{ color: #D9CEC2; }}
    """
    body = f"""<div class="frame dark">
    <div class="big">{icon(uid="p")}</div>
    <div class="copy2">
      <div class="eyebrow">SIRAJ · سِرَاج · A LAMP</div>
      <h1>No streaks.<br>No scores.<br>No feed.</h1>
    </div>
    <div class="list">
      <div class="li"><b>01</b><span>Set it up once. It works on your lock screen, not in an app you have to open.</span></div>
      <div class="li"><b>02</b><span>Prayer times are calculated offline on your phone. Nothing about your worship leaves it.</span></div>
      <div class="li"><b>03</b><span>It never measures your deen. It only protects your attention.</span></div>
    </div></div>"""
    return page(body, css)


# ── Feature graphic & icon ──────────────────────────────────────────────────
def feature_graphic():
    css = f"""
    body {{ background: radial-gradient(90% 140% at 22% 50%, #3A1F14 0%, {INK} 62%); color: {CREAM}; }}
    .fg {{ position: relative; width: 1024px; height: 500px; display: flex; align-items: center; padding: 0 80px; gap: 64px; }}
    .ic {{ width: 260px; height: 260px; border-radius: 60px; overflow: hidden; flex: none; box-shadow: 0 24px 70px rgba(0,0,0,.55); }}
    .wm {{ font-family: Georgia, serif; font-size: 104px; letter-spacing: 6px; line-height: 1; }}
    .ar {{ color: {EMBER_LIGHT}; font-size: 40px; margin-top: 14px; }}
    .tag {{ font-size: 30px; color: #CDBFB2; margin-top: 26px; line-height: 1.35; max-width: 520px; }}
    """
    body = f"""<div class="fg"><div class="ic">{icon(uid="f")}</div>
      <div><div class="wm">SIRAJ</div><div class="ar">سِرَاج</div>
      <div class="tag">Your phone, arranged around salah.</div></div></div>"""
    return page(body, css, size=(1024, 500))


def store_icon():
    css = "svg.full { display:block; width:512px; height:512px; }"
    return page(icon(cls="full", uid="i"), css, size=(512, 512))


ASSETS = [
    ("01_lockscreen", shot_lockscreen, (1080, 1920)),
    ("02_salah_shield", shot_shield, (1080, 1920)),
    ("03_intention_gate", shot_gate, (1080, 1920)),
    ("04_hold_to_speak", shot_voice, (1080, 1920)),
    ("05_pray_now", shot_praynow, (1080, 1920)),
    ("06_principles", shot_principles, (1080, 1920)),
    ("feature_graphic", feature_graphic, (1024, 500)),
    ("icon_512", store_icon, (512, 512)),
]


def find_browser():
    candidates = [
        os.environ.get("CHROME"),
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        shutil.which("google-chrome"), shutil.which("chromium"), shutil.which("chrome"),
    ]
    for c in candidates:
        if c and Path(c).exists():
            return c
    sys.exit("No Chrome/Edge found. Set CHROME=/path/to/chrome.")


def main():
    SRC.mkdir(exist_ok=True)
    PNG.mkdir(exist_ok=True)
    browser = find_browser()
    for name, build, (w, h) in ASSETS:
        html = SRC / f"{name}.html"
        html.write_text(build(), encoding="utf-8")
        out = PNG / f"{name}.png"
        subprocess.run([
            browser, "--headless=new", "--disable-gpu", "--hide-scrollbars",
            "--force-device-scale-factor=1", f"--window-size={w},{h}",
            f"--screenshot={out}", "--default-background-color=00000000",
            html.resolve().as_uri(),
        ], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        print(f"{out.relative_to(ROOT.parent)}  {w}x{h}")


if __name__ == "__main__":
    main()

"""Google Play's phone screenshots: a capture from a phone, framed, with a caption, in the app's own colours.

    python tools/store_shots.py CAPTURES --bars 112,140 [--sides 14] [--only 1,3]     -> docs/play/screenshots/*.png

CAPTURES is a folder of raw captures named as in SHOTS (1-reader.png, ...), straight from
`adb exec-out screencap -p`. --bars cuts off the status bar and the navigation bar, --sides what a
phone draws over its edges; a page caught in mid-scroll starts lower, with "name:pixels" in --start.
The page is drawn by Chrome or Edge without a window; fonts are the app's own. Needs Pillow.

What Google asks of them (support.google.com/googleplay/android-developer/answer/9866151): captions
take up no more than a fifth of the picture, and say nothing of price ("free"), rank, or anything
soon out of date, such as how many lessons there are. Tablet screenshots carry no added text at all,
so this does not make them.
"""
import argparse, concurrent.futures, html, os, pathlib, shutil, subprocess, sys, tempfile

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
FONTS = ROOT / "core-ui/src/main/res/font"
SIZE = (1080, 1920)

# Name, pigment, the sign behind the caption, headline, line under it, and which end of the capture
# must be seen whole: the other runs off the picture.
SHOTS = [
    ("1-reader", "lapis", 0x1329B, "Read stories 4,000 years old", "The Shipwrecked Sailor, in the original, from beginning to end", "top"),
    ("2-word", "carnelian", 0x13171, "See what every sign does", "Sounds, meanings and silent signs, each explained", "top"),
    ("3-listen", "turquoise", 0x13114, "Hear every word spoken", "In the pronunciation Egyptologists use", "bottom"),
    ("4-mistake", "ochre", 0x133DE, "Learn from every mistake", "No hearts, no streaks: an answer that explains", "bottom"),
    ("5-sound-it-out", "malachite", 0x1308B, "Read words you were never taught", "Work them out from the signs, as Champollion did", "top"),
    ("6-path", "lapis", 0x130C1, "From first signs to whole texts", "Sign by sign, a few minutes at a time", "top"),
    ("7-library", "carnelian", 0x133DB, "Know how much you can read", "Word by word, in every text of the Library", "top"),
    ("8-treasury", "gold", 0x132F9, "Earn amulets for real skills", "Each with its own piece of Egyptian lore", "top"),
]

# The app's palette (core-ui Palette.kt): the face of each pigment and its deep shade.
PIGMENTS = {
    "lapis": ("#2154a6", "#122f61"),
    "carnelian": ("#b9472f", "#742318"),
    "turquoise": ("#239b8e", "#11544c"),
    "ochre": ("#cf7420", "#83440f"),
    "malachite": ("#3f8f5b", "#1f5132"),
    "gold": ("#c08c17", "#7c570a"),
}

PAGE = """<!doctype html><meta charset="utf-8"><style>
@font-face {{ font-family: S; font-weight: 700; src: url("{fonts}/noto_serif_bold.ttf"); }}
@font-face {{ font-family: S; font-weight: 400; src: url("{fonts}/noto_serif_regular.ttf"); }}
@font-face {{ font-family: H; src: url("{fonts}/noto_sans_egyptian_hieroglyphs.ttf"); }}
* {{ margin: 0; box-sizing: border-box; }}
html {{ font-size: {rem}px; }}
body {{ width: {w}px; height: {h}px; overflow: hidden; position: relative; color: #f9f1dc; font-family: S;
  background: repeating-linear-gradient(90deg, #ffffff07 0 2px, transparent 2px 9px),
    repeating-linear-gradient(0deg, #00000009 0 2px, transparent 2px 11px),
    radial-gradient(120% 80% at 50% {glow}, {face}, {deep}); }}
.sign {{ position: absolute; font: {signsize}rem/1 H; color: #f6da8a; opacity: .17; right: -1rem; {signplace}; }}
.words {{ position: absolute; left: 0; right: 0; {wordplace}; height: 36rem; padding: 0 5rem; text-align: center;
  display: flex; flex-direction: column; justify-content: center; }}
h1 {{ font-size: 7.3rem; line-height: 1.12; letter-spacing: -.01em; text-wrap: balance; }}
p {{ font-size: 3.4rem; line-height: 1.3; margin-top: 1.4rem; color: #f6e3b4; text-wrap: balance; }}
.frame {{ position: absolute; left: 50%; width: {fw}px; margin-left: -{half}px; {frameplace};
  border: .85rem solid #f1d58b; box-shadow: 0 0 0 .3rem #7a5a14, 0 2.4rem 6rem #0009; background: #efe2bf; overflow: hidden; }}
.frame img {{ display: block; width: 100%; }}
</style><div class="sign">{sign}</div>
<div class="words"><h1>{title}</h1><p>{line}</p></div>
<div class="frame"><img src="{shot}"></div>"""


def browser():
    for path in (r"C:\Program Files\Google\Chrome\Application\chrome.exe",
                 r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"):
        if os.path.exists(path):
            return path
    found = shutil.which("google-chrome") or shutil.which("chromium")
    return found or sys.exit("needs Chrome, Chromium or Edge")


def make(shot, captures, out, bars, sides, start, temp):
    name, pigment, sign, title, line, whole = shot
    source = captures / f"{name}.png"
    if not source.exists():
        return f"{name}: no capture"
    w, h = SIZE
    rem = w / 108
    image = Image.open(source).convert("RGB")
    image = image.crop((sides, start.get(name, bars[0]), image.width - sides, image.height - bars[1]))
    cut = temp / f"{name}-cut.png"
    image.save(cut)
    face, deep = PIGMENTS[pigment]
    down = whole == "top"
    fw = round(w * (0.82 if down else 0.796))
    page = temp / f"{name}.html"
    page.write_text(PAGE.format(
        fonts=FONTS.as_uri(), rem=rem, w=w, h=h, face=face, deep=deep, fw=fw, half=fw // 2,
        sign=chr(sign), title=html.escape(title), line=html.escape(line), shot=cut.as_uri(), signsize=52,
        glow="15%" if down else "85%",
        signplace="top: -3rem" if down else "bottom: 0",
        wordplace="top: 0" if down else "bottom: 0",
        frameplace=("top: 36rem; border-radius: 4.6rem 4.6rem 0 0; border-bottom: 0" if down
                    else "bottom: 36rem; border-radius: 0 0 4.6rem 4.6rem; border-top: 0"),
    ), encoding="utf-8")
    target = out / f"{name}.png"
    raw = temp / f"{name}-raw.png"
    subprocess.run([browser(), "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                    "--allow-file-access-from-files", f"--user-data-dir={temp / ('profile-' + name)}",
                    f"--window-size={w},{h}", "--virtual-time-budget=3000", f"--screenshot={raw}", page.as_uri()],
                   check=True, capture_output=True, timeout=60)
    # Play takes no alpha channel; and nothing about this computer stays in the file.
    done = Image.open(raw).convert("RGB")
    if done.size != SIZE:
        return f"{name}: came out {done.size}, not {SIZE}"
    done.save(target, optimize=True)
    return f"{name}: {target.stat().st_size // 1024} KB"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("captures", type=pathlib.Path)
    parser.add_argument("--only", help="numbers of the pictures to make, such as 1,3")
    parser.add_argument("--out", type=pathlib.Path, default=ROOT / "docs/play/screenshots")
    parser.add_argument("--bars", default="0,0", help="pixels to cut off the top and the bottom of each capture")
    parser.add_argument("--sides", type=int, default=0, help="pixels to cut off each side of every capture")
    parser.add_argument("--start", nargs="*", default=[], help="where a capture starts, such as 1-reader:215")
    args = parser.parse_args()
    out = args.out
    out.mkdir(parents=True, exist_ok=True)
    wanted = [s for s in SHOTS if not args.only or s[0].split("-")[0] in args.only.split(",")]
    start = {name: int(at) for name, at in (pair.split(":") for pair in args.start)}
    bars = tuple(int(n) for n in args.bars.split(","))
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as folder:
        with concurrent.futures.ThreadPoolExecutor(4) as pool:
            jobs = [pool.submit(make, s, args.captures.resolve(), out, bars, args.sides, start, pathlib.Path(folder)) for s in wanted]
            for job in jobs:
                print(job.result())


if __name__ == "__main__":
    main()

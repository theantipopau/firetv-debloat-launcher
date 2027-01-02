#!/usr/bin/env python3
"""Download the screensaver's landscape set (public domain, Wikimedia Commons).

Commons serves the nearest large file (3000-3840px wide); each is cut to the saver's own
2560x1440 frame, then re-encoded once at quality 75 with metadata stripped, so the APK
carries TV-sized pictures and not the museums' originals.

Usage: python tools/fetch_art.py [--out DIR] [--quality 75] [--sheet SHEET.jpg]
Then rebuild the APK. The credit lines are printed for launcher/WALLPAPER-CREDITS.md.
"""
import argparse, io, os, sys, time, urllib.error, urllib.parse, urllib.request
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
UA = {"User-Agent": "tvhome-art/1.0 (personal TV launcher; one-off artwork fetch)"}
FILE = "https://commons.wikimedia.org/wiki/Special:FilePath/%s?width=2560"
SIZE = (2560, 1440)
# file, on-screen label, title, artist, date, Commons file
ART = [
    ("14.jpg", "Wheatfield with Crows \u00b7 Van Gogh", "Wheatfield with Crows", "Vincent van Gogh", "1890", "Korenveld met kraaien - s0149V1962 - Van Gogh Museum.jpg"),
    ("18.jpg", "The Fighting Temeraire \u00b7 Turner", "The Fighting Temeraire", "J. M. W. Turner", "1839", "The Fighting Temeraire, JMW Turner, National Gallery.jpg"),
    ("20.jpg", "The Hay Wain \u00b7 Constable", "The Hay Wain", "John Constable", "1821", "John-constable-the-hay-wain.jpg"),
    ("25.jpg", "Starry Night over the Rh\u00f4ne \u00b7 Van Gogh", "Starry Night over the Rh\u00f4ne", "Vincent van Gogh", "1888", "Vincent van Gogh - Starry Night - Google Art Project.jpg"),
    ("26.jpg", "Impression, Sunrise \u00b7 Monet", "Impression, Sunrise", "Claude Monet", "1872", "Monet - Impression, Sunrise.jpg"),
    ("27.jpg", "The Great Wave off Kanagawa \u00b7 Hokusai", "The Great Wave off Kanagawa", "Katsushika Hokusai", "c. 1831", "The Great Wave off Kanagawa.jpg"),
    ("28.jpg", "Rain, Steam and Speed \u00b7 Turner", "Rain, Steam and Speed", "J. M. W. Turner", "1844", "Turner - Rain, Steam and Speed - National Gallery file.jpg"),
    ("29.jpg", "The Oxbow \u00b7 Thomas Cole", "The Oxbow", "Thomas Cole", "1836", "Cole Thomas The Oxbow (The Connecticut River near Northampton 1836).jpg"),
    ("30.jpg", "Among the Sierra Nevada \u00b7 Bierstadt", "Among the Sierra Nevada, California", "Albert Bierstadt", "1868", "Albert Bierstadt - Among the Sierra Nevada, California - Google Art Project.jpg"),
    ("31.jpg", "Moonrise by the Sea \u00b7 Friedrich", "Moonrise by the Sea", "Caspar David Friedrich", "1822", "Caspar David Friedrich - Mondaufgang am Meer - Google Art Project.jpg"),
    ("32.jpg", "Water Lily Pond \u00b7 Monet", "Water Lily Pond", "Claude Monet", "1917\u201319", "Water-lily Pond by Claude Monet, 1917-1919, Art Institute of Chicago.JPG"),
    ("40.jpg", "Stacks of Wheat \u00b7 Monet", "Stacks of Wheat (End of Summer)", "Claude Monet", "1890\u201391",
     "Claude Monet - Stacks of Wheat (End of Summer) - 1985.1103 - Art Institute of Chicago.jpg"),
    ("41.jpg", "Poppy Field \u00b7 Monet", "Poppy Field (Giverny)", "Claude Monet", "1890\u201391",
     "Claude Monet - Poppy Field (Giverny) - 1922.4465 - Art Institute of Chicago.jpg"),
    ("42.jpg", "La Grande Jatte \u00b7 Seurat", "A Sunday on La Grande Jatte \u2014 1884", "Georges Seurat", "1884\u201386",
     "A Sunday on La Grande Jatte, Georges Seurat, 1884.jpg"),
    ("43.jpg", "Louveciennes in Snow \u00b7 Pissarro", "Route de Versailles, Louveciennes, Snow", "Camille Pissarro", "1872",
     "Camille Pissarro - Route de Versailles \u00e0 saint-Germain \u00e0 Louveciennes - 1872.jpg"),
    ("44.jpg", "The Crystal Palace \u00b7 Pissarro", "The Crystal Palace", "Camille Pissarro", "1871",
     "Camille Pissarro - Le Crystal Palace, Londres.jpg"),
    ("45.jpg", "The Seine at Port-Marly \u00b7 Sisley", "The Seine at Port-Marly, Piles of Sand", "Alfred Sisley", "1875",
     "Alfred Sisley - The Seine at Port-Marly, Piles of Sand - 1933.1177 - Art Institute of Chicago.jpg"),
    ("46.jpg", "The Herring Net \u00b7 Homer", "The Herring Net", "Winslow Homer", "1885",
     "Winslow Homer - The Herring Net (1885).jpg"),
    ("47.jpg", "Mishima: Morning Mist \u00b7 Hiroshige", "Mishima: Morning Mist", "Utagawa Hiroshige", "c. 1833\u201334",
     "Mishima Asa-Giri-\u6771\u6d77\u9053\u4e94\u5341\u4e09\u6b21\u4e4b\u5185 \u4e09\u5cf6 \u671d\u9727-Morning Mist MET DP123235.jpg"),
    ("48.jpg", "Landscape with Cottages \u00b7 Constable", "Landscape with Cottages", "John Constable", "1809\u201310",
     "John Constable - Landscape with Cottages - 1944.1 - Art Institute of Chicago.jpg"),
    ("49.jpg", "The Home of the Heron \u00b7 Inness", "The Home of the Heron", "George Inness", "1893",
     "George Inness - The Home of the Heron - Google Art Project.jpg"),
    ("50.jpg", "Snow at Benzaiten Shrine \u00b7 Hiroshige", "Snow at Benzaiten Shrine in Inokashira Pond", "Utagawa Hiroshige", "c. 1844\u201345",
     "Inokashira no ike benzaiten no yashiro LCCN2009615461.jpg"),
    ("51.jpg", "Cotopaxi \u00b7 Church", "Cotopaxi", "Frederic Edwin Church", "1862",
     "Frederic Edwin Church - Cotopaxi - Google Art Project.jpg"),
    ("52.jpg", "Golden Summer, Eaglemont \u00b7 Streeton", "Golden Summer, Eaglemont", "Arthur Streeton", "1889", "Arthur Streeton - Golden summer, Eaglemont - Google Art Project.jpg"),
    ("53.jpg", "Early Summer, Gorse in Bloom \u00b7 Streeton", "Early Summer, Gorse in Bloom", "Arthur Streeton", "1888", "Arthur Streeton - Early summer - gorse in bloom - Google Art Project.jpg"),
    ("54.jpg", "Still Glides the Stream \u00b7 Streeton", "Still Glides the Stream, and Shall for Ever Glide", "Arthur Streeton", "1890", "Arthur Streeton - 'Still glides the stream, and shall for ever glide' - Google Art Project.jpg"),
    ("56.jpg", "Violet and Gold \u00b7 McCubbin", "Violet and Gold", "Frederick McCubbin", "1911", "Frederick McCubbin - Violet and gold - Google Art Project.jpg"),
    ("57.jpg", "The Camp, Sirius Cove \u00b7 Roberts", "The Camp, Sirius Cove", "Tom Roberts", "1899", "Tom Roberts - The camp, Sirius Cove - Google Art Project.jpg"),
    ("58.jpg", "Pink Terraces \u00b7 Blomfield", "Pink Terraces", "Charles Blomfield", "1886", "Charles Blomfield - Pink Terraces - Google Art Project.jpg"),
    ("59.jpg", "The Flood in the Darling \u00b7 Piguenit", "The Flood in the Darling 1890", "W. C. Piguenit", "1895", "Wc Piguenit - The flood in the Darling 1890 - Google Art Project.jpg"),
    ("60.jpg", "The Storm \u00b7 Withers", "The Storm", "Walter Withers", "1896", "Walter Withers - The storm - Google Art Project.jpg"),
    ("62.jpg", "Evening Shadows \u00b7 Johnstone", "Evening Shadows, Backwater of the Murray", "H. J. Johnstone", "1880", "H J. Johnstone - Evening shadows, backwater of the Murray, South Australia - Google Art Project.jpg"),
]


def shrink(raw, quality=75):
    """Cut to the saver's 2560x1440 frame; refuse a source that would need enlarging."""
    im = Image.open(io.BytesIO(raw)).convert("RGB")
    scale = max(SIZE[0] / im.width, SIZE[1] / im.height)
    if scale > 1.0:
        raise ValueError("source is %dx%d; it would need enlarging to 2560x1440" % (im.width, im.height))
    im = im.resize((round(im.width * scale), round(im.height * scale)), Image.LANCZOS)
    left, top = (im.width - SIZE[0]) // 2, (im.height - SIZE[1]) // 2
    im = im.crop((left, top, left + SIZE[0], top + SIZE[1]))
    buf = io.BytesIO()
    im.save(buf, "JPEG", quality=quality, optimize=True)
    return im, buf.getvalue()


def credit(name, title, artist, date, source):
    return ("- `%s` %s, %s: %s, public domain. https://commons.wikimedia.org/wiki/File:%s"
            % (name, title, date, artist, urllib.parse.quote(source.replace(" ", "_"))))


def download(url, tries=4):
    """Commons answers a burst with 429; wait it out rather than failing the set."""
    for n in range(tries):
        try:
            return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=180).read()
        except urllib.error.HTTPError as e:
            if e.code not in (429, 503) or n == tries - 1:
                raise
            time.sleep(20 * (n + 1))


def sheet(rows, path):
    """A three-across contact sheet of the 16:9 frames the saver shows."""
    cw, ch, pad = 480, 270, 12
    out = Image.new("RGB", (3 * cw + 4 * pad, -(-len(rows) // 3) * (ch + pad) + pad), (16, 16, 16))
    for i, im in enumerate(rows):
        im = im.resize((cw, ch), Image.LANCZOS)
        out.paste(im, (pad + (i % 3) * (cw + pad), pad + (i // 3) * (ch + pad)))
    out.save(path, "JPEG", quality=88)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=os.path.join(HERE, "..", "launcher", "assets", "art"))
    ap.add_argument("--quality", type=int, default=75)
    ap.add_argument("--sheet", help="write a contact sheet of the cropped 16:9 frames here")
    ap.add_argument("--pause", type=float, default=3, help="seconds between downloads")
    ap.add_argument("--skip-existing", action="store_true", help="keep valid files already in --out")
    a = ap.parse_args()
    os.makedirs(a.out, exist_ok=True)

    total, previews, credits = 0, [], []
    for name, label, title, artist, date, source in ART:
        path = os.path.join(a.out, name)
        im = None
        if a.skip_existing and os.path.exists(path):
            try:
                im = Image.open(path).convert("RGB")
                if im.size != SIZE:
                    im = None
            except Exception:
                im = None
        if im is None:
            try:
                raw = download(FILE % urllib.parse.quote(source))
                im, data = shrink(raw, quality=a.quality)
                with open(path, "wb") as fh:
                    fh.write(data)
                time.sleep(a.pause)
            except Exception as e:
                sys.exit("%s failed: %s" % (name, e))
        total += os.path.getsize(path)
        previews.append(im)
        credits.append(credit(name, title, artist, date, source))
        print("%s  %-40s %4dx%-4d %6.0f kB  %s" % (name, label, im.width, im.height,
                                                    os.path.getsize(path) / 1000, title))

    print("\n%d files, %.1f MB total" % (len(ART), total / 1e6))
    print("\n".join(credits))
    if a.sheet:
        sheet(previews, a.sheet)
        print("\ncontact sheet:", a.sheet)


if __name__ == "__main__":
    main()

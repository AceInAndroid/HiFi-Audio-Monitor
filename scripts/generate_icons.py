#!/usr/bin/env python3
"""Regenerate the original geometric HiFi mark. Optional dependency: Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
BG = "#102A43"
FG = "#EDF7FF"
ACCENT = "#59D9E8"
# Each glyph is drawn from rectangles, without fonts or third-party artwork.
BARS = [(0,0,4,28), (12,0,16,28), (4,12,12,16),
        (22,9,26,28), (32,0,36,28), (36,0,48,4),
        (36,12,46,16), (54,9,58,28)]
DOTS = [(22,0,26,4), (54,0,58,4)]

def path(rects, ox=25, oy=40):
    return " ".join(f"M{x+ox},{y+oy}h{w-x}v{h-y}h{x-w}Z"
                    for x,y,w,h in rects)

def vector(rects, color):
    return f'<path android:fillColor="{color}" android:pathData="{path(rects)}" />'

def png(size, adaptive=False, mask=None):
    scale = 8
    canvas = Image.new("RGBA", (size*scale,size*scale), (0,0,0,0))
    d = ImageDraw.Draw(canvas)
    n = size*scale
    if mask == "circle": d.ellipse((0,0,n-1,n-1), fill=BG)
    elif mask != "transparent": d.rounded_rectangle((0,0,n-1,n-1),radius=n*0.235, fill=BG)
    # Adaptive foreground respects the 66/108 safe region. Legacy mark is larger.
    factor = n / 108 * (1 if adaptive else 1.17)
    ox = (n-58*factor)/2
    oy = (n-28*factor)/2
    for rects,color in [(BARS,FG),(DOTS,ACCENT)]:
        for x,y,w,h in rects:
            d.rectangle((round(ox+x*factor),round(oy+y*factor),round(ox+w*factor)-1,round(oy+h*factor)-1),fill=color)
    return canvas.resize((size,size),Image.Resampling.LANCZOS)

svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">
  <title>HiFi Audio Monitor</title>
  <rect width="108" height="108" rx="25.38" fill="{BG}"/>
  <g transform="translate(-9.18 -9.18) scale(1.17)">
    <path fill="{FG}" d="{path(BARS)}"/>
    <path fill="{ACCENT}" d="{path(DOTS)}"/>
  </g>
</svg>'''
(ROOT/'assets/icon.svg').write_text(svg+'\n')
png(1024).save(ROOT/'assets/icon-1024.png')
for density,size in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    folder=ROOT/f'app/res/mipmap-{density}'
    folder.mkdir(exist_ok=True)
    png(size).save(folder/'ic_launcher.png')
    png(size,mask='circle').save(folder/'ic_launcher_round.png')
(ROOT/'app/res/drawable/ic_launcher_foreground.xml').write_text(
    '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
    + vector(BARS,FG)+'\n'+vector(DOTS,ACCENT)+'\n</vector>\n')
# Monochrome notification mark fits Android's 24dp asset canvas, including padding.
(ROOT/'app/res/drawable/ic_stat_hifi.xml').write_text(
    '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="108" android:viewportHeight="108">\n'
    +vector(BARS+DOTS,'#FFFFFF')+'\n</vector>\n')
preview=Image.new('RGB',(1024,400),'#F1F5F9')
for image,x,y in [(png(260),60,64),(png(260,adaptive=True,mask='circle'),382,64),(png(48),760,96),(png(72),748,192)]:
    preview.paste(image,(x,y),image)
preview.save(ROOT/'assets/icon-preview.png')
print('Generated SVG, PNG, adaptive foreground and notification icon.')

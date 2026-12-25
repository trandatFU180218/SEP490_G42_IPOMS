"""Draw the demo pictures (payment receipts, delivery proofs, worn lenses, defects) into docs/db/demo-files/demo/.

Usage: python docs/db/tools/demo_images.py
Everything is drawn here with the standard library: no photo, no real bank, no real person. Every picture carries DEMO.
The pictures do not depend on the demo date, so this runs again only when a picture has to change.
"""
import json
import math
import random
import struct
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / 'demo-files'
W, H = 640, 480
FONT = {
    'A': '0E11111F111111', 'B': '1E11111E11111E', 'C': '0E11101010110E', 'D': '1E11111111111E', 'E': '1F10101E10101F',
    'F': '1F10101E101010', 'G': '0E11101713110F', 'H': '1111111F111111', 'I': '0E04040404040E', 'K': '11121418141211',
    'L': '1010101010101F', 'M': '111B1515111111', 'N': '11191513111111', 'O': '0E11111111110E', 'P': '1E11111E101010',
    'Q': '0E11111115120D', 'R': '1E11111E141211', 'S': '0F10100E01011E', 'T': '1F040404040404', 'U': '1111111111110E',
    'V': '11111111110A04', 'W': '11111115151B11', 'X': '11110A040A1111', 'Y': '11110A04040404', '0': '0E11131519110E',
    '1': '040C040404040E', '2': '0E11010204081F', '3': '1F02040201110E', ' ': '00000000000000', '-': '0000001F000000',
    '.': '00000000000C0C', ':': '000C0C000C0C00'}


class Canvas:
    def __init__(self, color):
        self.px = [bytearray(bytes(color) * W) for _ in range(H)]

    def dot(self, x, y, color):
        if 0 <= x < W and 0 <= y < H:
            self.px[y][x * 3:x * 3 + 3] = bytes(color)

    def rect(self, x0, y0, x1, y1, color):
        for y in range(max(0, y0), min(H, y1)):
            self.px[y][max(0, x0) * 3:min(W, x1) * 3] = bytes(color) * (min(W, x1) - max(0, x0))

    def disc(self, cx, cy, radius, color, inner=0):
        for y in range(int(cy - radius), int(cy + radius) + 1):
            for x in range(int(cx - radius), int(cx + radius) + 1):
                if inner <= math.hypot(x - cx, y - cy) <= radius:
                    self.dot(x, y, color)

    def line(self, x0, y0, x1, y1, color, width=2):
        n = int(max(abs(x1 - x0), abs(y1 - y0), 1))
        for i in range(n + 1):
            x, y = x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n
            self.rect(int(x), int(y), int(x) + width, int(y) + width, color)

    def text(self, x, y, text, color, size=3):
        for ch in text:
            rows = bytes.fromhex(FONT[ch])
            for j, bits in enumerate(rows):
                for i in range(5):
                    if bits >> (4 - i) & 1:
                        self.rect(x + i * size, y + j * size, x + (i + 1) * size, y + (j + 1) * size, color)
            x += 6 * size

    def png(self):
        raw = b''.join(b'\0' + bytes(row) for row in self.px)

        def chunk(kind, data):
            return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
        return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', W, H, 8, 2, 0, 0, 0))
                + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


INK, GREY, BLUE, WHITE, GREEN, RED = (30, 41, 59), (148, 163, 184), (3, 105, 161), (255, 255, 255), (22, 128, 82), (190, 40, 40)


def payment(n):
    c = Canvas((226, 232, 240))
    c.rect(110, 30, 530, 450, WHITE)
    c.rect(110, 30, 530, 100, BLUE)
    c.text(140, 50, 'NGAN HANG DEMO', WHITE, 4)
    c.text(140, 130, 'GIAO DICH THANH CONG', GREEN, 3)
    for i, row in enumerate(['TU: DAI LY DEMO', 'DEN: IPOMS DEMO', 'SO TK: 0000000000', f'ANH MINH HOA 0{n}']):
        c.text(140, 180 + 45 * i, row, INK, 3)
        c.rect(140, 210 + 45 * i, 500, 212 + 45 * i, (226, 232, 240))
    c.text(140, 390, 'KHONG PHAI CHUNG TU THAT', RED, 2)
    return c


def delivery(n):
    c = Canvas((203, 213, 225))
    c.rect(0, 330, W, H, (148, 120, 92))
    c.rect(190, 150, 450, 370, (196, 154, 108))
    c.rect(300, 150, 340, 370, (222, 190, 150))
    c.rect(210, 230, 295, 300, WHITE)
    c.text(218, 245, 'IPOMS', INK, 2)
    c.text(218, 270, f'DEMO 0{n}', INK, 2)
    c.text(150, 60, 'ANH GIAO HANG DEMO', INK, 3)
    return c


def lens(n, title, damage):
    r = random.Random(n)
    c = Canvas((241, 245, 249))
    c.disc(320, 260, 165, (186, 214, 232))
    c.disc(320, 260, 165, (71, 105, 135), inner=161)
    c.disc(265, 205, 38, (214, 232, 243))
    if damage == 'scratch':
        for _ in range(9 + n):
            x, y = r.randint(230, 380), r.randint(180, 330)
            c.line(x, y, x + r.randint(20, 60), y + r.randint(-25, 25), (90, 110, 130), 2)
    elif damage == 'peel':
        for _ in range(16):
            a = r.uniform(0, 1.4)
            c.disc(320 + 142 * math.cos(a), 260 + 142 * math.sin(a), r.randint(6, 14), (236, 222, 160))
    else:
        for _ in range(26):
            a, d = r.uniform(0, 6.28), r.uniform(0, 130)
            c.disc(320 + d * math.cos(a), 260 + d * math.sin(a), 3, (120, 90, 60))
    c.disc(320, 260, 60, RED, inner=57)
    c.text(120, 30, title, INK, 3)
    return c


def main():
    folder = OUT / 'demo'
    folder.mkdir(parents=True, exist_ok=True)
    art = {'payment': [payment(n) for n in (1, 2, 3)], 'delivery': [delivery(n) for n in (1, 2)],
           'warranty': [lens(1, 'DEMO BAO HANH 01', 'scratch'), lens(2, 'DEMO BAO HANH 02', 'peel')],
           'defect': [lens(3, 'DEMO LOI QC 01', 'scratch'), lens(4, 'DEMO LOI QC 02', 'dust')]}
    index = {}
    for kind, pictures in art.items():
        for n, picture in enumerate(pictures, start=1):
            name = f'{kind}-{n}.png'
            data = picture.png()
            (folder / name).write_bytes(data)
            index.setdefault(kind, []).append(dict(key=f'demo/{name}', name=f'demo-{name}', size=len(data)))
    (OUT / 'index.json').write_text(json.dumps(index, indent=1) + '\n', encoding='utf8', newline='\n')
    print(sum(len(v) for v in index.values()), 'pictures')


if __name__ == '__main__':
    main()

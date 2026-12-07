#!/usr/bin/env python3
"""The ZX507's boot logo with "POWERED BY nextman" (devlog 2026-12-07).

The bootloader reads icx_kernel_logo.bmp.gz from the boot_logo partition and hands the picture
to the kernel, which keeps it on screen until the boot animation starts: the W mark, WALKMAN,
and near the bottom "POWERED BY" over "android". This draws Kevin Chang's nextman wordmark
(apps/modes/res/drawable-nodpi/nextman_wordmark.png, used with his permission, not under the
GPL) in place of "android", centred as "android" was and on its baseline, and moves "POWERED BY"
9 pixels left so it lines up with the wordmark, as it did with "android". Only pixels in that
block change; the header, the size and everything else stay as they were.

It changes only the picture of Sony's firmware 4.06.00 (sha256 below). For any other picture it
writes nothing and exits 2. No PIL: the BMP is 24-bit, uncompressed and bottom-up, and the PNG
is decoded with zlib.

Usage: boot-logo.py <icx_kernel_logo.bmp> <wordmark.png> <out.bmp>
"""

import hashlib
import struct
import sys
import zlib

STOCK_SHA256 = '86ab69e0a9d23b6579829c2c6141c5e37687aca196cb5bd03d3e7cfd8f81c683'
W, H, OFF = 720, 1280, 54
STRIDE = W * 3
LABEL = (243, 1111, 343, 1124)    # "POWERED BY": x0, y0, x1, y1 (exclusive), y from the top
ANDROID = (236, 1126, 486, 1190)  # "android" (ink x 242-479, y 1130-1183) and blank margin
SHIFT = -9                        # the label's left edge, 243 -> 234 (the wordmark's)
WORD_X, WORD_Y = 233, 1135        # wordmark top left: ink x 234-486 (centre 360), baseline 1179
CHANGED_ROWS = range(1105, 1196)


def read_png(path):
    """8-bit, non-interlaced PNG -> (w, h, rows of (r, g, b, a))."""
    d = open(path, 'rb').read()
    if d[:8] != b'\x89PNG\r\n\x1a\n':
        sys.exit(f'{path}: not a PNG')
    i, idat, plte, trns = 8, b'', b'', b''
    while i < len(d):
        n, = struct.unpack_from('>I', d, i)
        t, b = d[i + 4:i + 8], d[i + 8:i + 8 + n]
        i += 12 + n
        if t == b'IHDR':
            w, h, depth, ct, _, _, interlace = struct.unpack('>IIBBBBB', b)
        elif t == b'IDAT':
            idat += b
        elif t == b'PLTE':
            plte = b
        elif t == b'tRNS':
            trns = b
    if depth != 8 or interlace:
        sys.exit(f'{path}: only 8-bit non-interlaced PNGs')
    ch = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ct]
    stride = w * ch
    raw = zlib.decompress(idat)
    rows, prev, p = [], bytearray(stride), 0
    for _ in range(h):
        f, line = raw[p], bytearray(raw[p + 1:p + 1 + stride])
        p += 1 + stride
        for x in range(stride):
            a = line[x - ch] if x >= ch else 0
            b = prev[x]
            c = prev[x - ch] if x >= ch else 0
            if f == 1:
                line[x] = (line[x] + a) & 255
            elif f == 2:
                line[x] = (line[x] + b) & 255
            elif f == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        prev, row = line, []
        for x in range(w):
            q = line[x * ch:(x + 1) * ch]
            if ct == 0:
                row.append((q[0], q[0], q[0], 255))
            elif ct == 2:
                row.append((q[0], q[1], q[2], 255))
            elif ct == 3:
                k = q[0]
                row.append(tuple(plte[3 * k:3 * k + 3]) + (trns[k] if k < len(trns) else 255,))
            elif ct == 4:
                row.append((q[0], q[0], q[0], q[1]))
            else:
                row.append(tuple(q))
        rows.append(row)
    return w, h, rows


def main():
    if len(sys.argv) != 4:
        sys.exit(__doc__.strip().splitlines()[-1])
    src, png, out = sys.argv[1:]
    d = bytearray(open(src, 'rb').read())
    if hashlib.sha256(d).hexdigest() != STOCK_SHA256:
        print(f'{src}: not the 4.06.00 boot logo this was made for; nothing written', file=sys.stderr)
        sys.exit(2)
    off, = struct.unpack_from('<I', d, 10)
    _, w, h, _, bpp, comp = struct.unpack_from('<IiiHHI', d, 14)
    assert (off, w, h, bpp, comp) == (OFF, W, H, 24, 0)

    def at(x, y):
        return OFF + (H - 1 - y) * STRIDE + 3 * x

    x0, y0, x1, y1 = LABEL
    label = [bytes(d[at(x0, y):at(x1, y)]) for y in range(y0, y1)]
    for y in range(y0, y1):
        d[at(x0, y):at(x1, y)] = bytes(3 * (x1 - x0))
    for y, row in zip(range(y0, y1), label):
        d[at(x0 + SHIFT, y):at(x1 + SHIFT, y)] = row

    x0, y0, x1, y1 = ANDROID
    for y in range(y0, y1):
        d[at(x0, y):at(x1, y)] = bytes(3 * (x1 - x0))

    ww, wh, wm = read_png(png)
    for y in range(wh):
        for x in range(ww):
            r, g, b, a = wm[y][x]
            if a:
                i = at(WORD_X + x, WORD_Y + y)
                for k, fg in enumerate((b, g, r)):  # BMP pixels are BGR
                    d[i + k] = (d[i + k] * (255 - a) + fg * a + 127) // 255

    old = open(src, 'rb').read()
    for y in range(H):
        if y not in CHANGED_ROWS:
            assert d[at(0, y):at(W, y)] == old[at(0, y):at(W, y)], y
    assert d[:OFF] == old[:OFF] and len(d) == len(old)
    open(out, 'wb').write(d)
    print(f'{out}: POWERED BY nextman, sha256 {hashlib.sha256(d).hexdigest()}')


if __name__ == '__main__':
    main()

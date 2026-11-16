import math
import struct
import zlib
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
WINDOWS_ICO_PATH = REPO_ROOT / "shared/packaging/windows/emberr.ico"
LINUX_PNG_PATH = REPO_ROOT / "shared/packaging/linux/emberr.png"
APP_ICON_PATH = REPO_ROOT / "shared/src/desktopMain/resources/app_icon.png"
PLAY_STORE_PATH = REPO_ROOT / "shared/src/androidMain/ic_launcher-playstore.png"

ICO_SIZES = [16, 24, 32, 48, 64, 128, 256]
SMALL_SIZES = {16, 24, 32, 48}
TILE_CORNER_RADIUS = 23
OUTLINE_GROWTH = 3

TRANSPARENT = 0
WHITE = 1
BLACK = 2
GREY = 3
TILE = 4
FACE = 5
GREY_VALUE = 0x84
DARK_VALUE = 0x11
TILE_TOP_VALUE = 0xFF
TILE_BOTTOM_VALUE = 0xE6
FACE_LIGHT_VALUE = 0xFF
FACE_SHADE_VALUE = 0xF4
FACE_FADE_START = 0.35
FACE_TOP_Y = 14
FACE_BOTTOM_Y = 74
EYE_RADIUS_X = 6.2
EYE_RADIUS_Y = 9


def cubic(p0, p1, p2, p3, steps=32):
    points = []
    for i in range(1, steps + 1):
        t = i / steps
        u = 1 - t
        points.append((
            u ** 3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t ** 3 * p3[0],
            u ** 3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t ** 3 * p3[1],
        ))
    return points


def quad(p0, p1, p2, steps=16):
    points = []
    for i in range(1, steps + 1):
        t = i / steps
        u = 1 - t
        points.append((
            u * u * p0[0] + 2 * u * t * p1[0] + t * t * p2[0],
            u * u * p0[1] + 2 * u * t * p1[1] + t * t * p2[1],
        ))
    return points


def ellipse(center_x, center_y, radius_x, radius_y, steps=96):
    return [
        (center_x + radius_x * math.cos(2 * math.pi * i / steps), center_y + radius_y * math.sin(2 * math.pi * i / steps))
        for i in range(steps)
    ]


HEAD = [(17, 52)]
HEAD += cubic((17, 52), (17, 36), (30, 28), (50, 28))
HEAD += cubic((50, 28), (70, 28), (83, 36), (83, 52))
HEAD += cubic((83, 52), (83, 66), (70, 74), (50, 74))
HEAD += cubic((50, 74), (30, 74), (17, 66), (17, 52))

LEFT_EAR = [(21, 48), (20, 14)] + quad((20, 14), (21, 8), (27, 11)) + [(47, 30)]
RIGHT_EAR = [(79, 48), (80, 14)] + quad((80, 14), (79, 8), (73, 11)) + [(53, 30)]

CLOAK = [(32, 68), (24.1, 85.4)]
CLOAK += quad((24.1, 85.4), (22, 90), (26.5, 87.8))
CLOAK += [(28.4, 86.8)] + quad((28.4, 86.8), (32, 85), (34.5, 88.1))
CLOAK += [(36.9, 91.1)] + quad((36.9, 91.1), (40, 95), (43.9, 91.9))
CLOAK += [(46.9, 89.5)] + quad((46.9, 89.5), (50, 87), (52.7, 90))
CLOAK += [(54.7, 92.3)] + quad((54.7, 92.3), (58, 96), (61.1, 92.1))
CLOAK += [(63.5, 89.1)] + quad((63.5, 89.1), (66, 86), (69.7, 87.5))
CLOAK += [(73.4, 89.1)] + quad((73.4, 89.1), (78, 91), (76, 86.4))
CLOAK += [(68, 68)]

LEFT_EYE = ellipse(38, 53, EYE_RADIUS_X, EYE_RADIUS_Y)
RIGHT_EYE = ellipse(62, 53, EYE_RADIUS_X, EYE_RADIUS_Y)

FACE_SHAPES = [HEAD, LEFT_EAR, RIGHT_EAR]
EYES = [LEFT_EYE, RIGHT_EYE]


class Placement:
    def __init__(self, unit_pixels, offset_x, offset_y):
        self.unit_pixels = unit_pixels
        self.offset_x = offset_x
        self.offset_y = offset_y

    def point(self, x, y):
        return (x * self.unit_pixels + self.offset_x, y * self.unit_pixels + self.offset_y)


class Canvas:
    def __init__(self, size, supersample):
        self.size = size
        self.supersample = supersample
        self.side = size * supersample
        self.cells = bytearray(self.side * self.side)

    def fill_polygon(self, hi_res_points, value):
        side = self.side
        count = len(hi_res_points)
        first_row = max(0, int(min(p[1] for p in hi_res_points)))
        last_row = min(side - 1, int(max(p[1] for p in hi_res_points)) + 1)
        for row in range(first_row, last_row + 1):
            y = row + 0.5
            crossings = []
            for i in range(count):
                x1, y1 = hi_res_points[i]
                x2, y2 = hi_res_points[(i + 1) % count]
                if (y1 <= y < y2) or (y2 <= y < y1):
                    crossings.append(x1 + (y - y1) * (x2 - x1) / (y2 - y1))
            crossings.sort()
            for k in range(0, len(crossings) - 1, 2):
                start = max(0, int(math.ceil(crossings[k] - 0.5)))
                end = min(side, int(math.ceil(crossings[k + 1] - 0.5)))
                if end > start:
                    self.cells[row * side + start:row * side + end] = bytes([value]) * (end - start)

    def stroke_polygon(self, hi_res_points, value, half_width):
        side = self.side
        count = len(hi_res_points)
        radius_squared = half_width * half_width
        for i in range(count):
            x1, y1 = hi_res_points[i]
            x2, y2 = hi_res_points[(i + 1) % count]
            dx = x2 - x1
            dy = y2 - y1
            length_squared = dx * dx + dy * dy
            first_row = max(0, int(min(y1, y2) - half_width) - 1)
            last_row = min(side - 1, int(max(y1, y2) + half_width) + 1)
            first_column = max(0, int(min(x1, x2) - half_width) - 1)
            last_column = min(side - 1, int(max(x1, x2) + half_width) + 1)
            for row in range(first_row, last_row + 1):
                py = row + 0.5
                for column in range(first_column, last_column + 1):
                    px = column + 0.5
                    if length_squared == 0:
                        t = 0.0
                    else:
                        t = max(0.0, min(1.0, ((px - x1) * dx + (py - y1) * dy) / length_squared))
                    nearest_x = x1 + t * dx
                    nearest_y = y1 + t * dy
                    if (px - nearest_x) ** 2 + (py - nearest_y) ** 2 <= radius_squared:
                        self.cells[row * side + column] = value

    def to_rgba(self, color_values):
        side = self.side
        supersample = self.supersample
        total = supersample * supersample
        masks = {}
        for value in color_values:
            table = bytes(1 if i == value else 0 for i in range(256))
            masks[value] = self.cells.translate(table)
        rows = bytearray()
        for out_row in range(self.size):
            counts = {}
            for value, mask in masks.items():
                sub_rows = [mask[(out_row * supersample + k) * side:(out_row * supersample + k + 1) * side] for k in range(supersample)]
                column_sums = [sum(column) for column in zip(*sub_rows)]
                counts[value] = [sum(group) for group in zip(*[column_sums[j::supersample] for j in range(supersample)])]
            line = bytearray()
            for out_column in range(self.size):
                opaque = 0
                weighted = 0
                for value, color in color_values.items():
                    amount = counts[value][out_column]
                    opaque += amount
                    weighted += amount * (color(out_row) if callable(color) else color)
                if opaque == 0:
                    line += b"\x00\x00\x00\x00"
                else:
                    gray = round(weighted / opaque)
                    line += bytes((gray, gray, gray, round(opaque * 255 / total)))
            rows += b"\x00" + line
        return bytes(rows)


def png_chunk(tag, data):
    body = tag + data
    return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)


def encode_png(size, filtered_rows):
    header = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    return (
        b"\x89PNG\r\n\x1a\n"
        + png_chunk(b"IHDR", header)
        + png_chunk(b"IDAT", zlib.compress(filtered_rows, 9))
        + png_chunk(b"IEND", b"")
    )


def supersample_for(size):
    return min(16, max(3, 1024 // size))


def blend(first, second, amount):
    return first + (second - first) * amount


def render_tile_icon(size):
    cat_scale = 0.82 if size in SMALL_SIZES else 0.74
    canvas = Canvas(size, supersample_for(size))
    side = canvas.side
    placement = Placement(
        unit_pixels=cat_scale * side / 100,
        offset_x=(50 - 50 * cat_scale) * side / 100,
        offset_y=(50 - 52 * cat_scale) * side / 100,
    )
    return paint_clean_icon(canvas, placement, rounded_tile=True)


def render_play_store_icon(size):
    canvas = Canvas(size, supersample_for(size))
    side = canvas.side
    factor = side / 108
    placement = Placement(
        unit_pixels=0.48 * factor,
        offset_x=(50 + 4.22 - 50 * 0.48) * factor,
        offset_y=(52 + 5 - 52 * 0.48) * factor,
    )
    return paint_clean_icon(canvas, placement, rounded_tile=False)


def paint_clean_icon(canvas, placement, rounded_tile):
    side = canvas.side
    size = canvas.size
    supersample = canvas.supersample

    if rounded_tile:
        corner = TILE_CORNER_RADIUS * side / 100
        tile = []
        corner_centers = [(side - corner, corner, -90), (side - corner, side - corner, 0), (corner, side - corner, 90), (corner, corner, 180)]
        for center_x, center_y, start_degrees in corner_centers:
            for step in range(33):
                angle = math.radians(start_degrees + 90 * step / 32)
                tile.append((center_x + corner * math.cos(angle), center_y + corner * math.sin(angle)))
    else:
        tile = [(0, 0), (side, 0), (side, side), (0, side)]
    canvas.fill_polygon(tile, TILE)

    canvas.fill_polygon([placement.point(*p) for p in CLOAK], GREY)
    half_width = OUTLINE_GROWTH * placement.unit_pixels
    for shape in FACE_SHAPES:
        hi_res_shape = [placement.point(*p) for p in shape]
        canvas.stroke_polygon(hi_res_shape, BLACK, half_width)
        canvas.fill_polygon(hi_res_shape, BLACK)
    for shape in FACE_SHAPES:
        canvas.fill_polygon([placement.point(*p) for p in shape], FACE)
    for eye in EYES:
        canvas.fill_polygon([placement.point(*p) for p in eye], BLACK)

    def tile_color(out_row):
        return blend(TILE_TOP_VALUE, TILE_BOTTOM_VALUE, (out_row + 0.5) / size)

    def face_color(out_row):
        cat_y = ((out_row + 0.5) * supersample - placement.offset_y) / placement.unit_pixels
        position = (cat_y - FACE_TOP_Y) / (FACE_BOTTOM_Y - FACE_TOP_Y)
        fade = max(0.0, min(1.0, (position - FACE_FADE_START) / (1 - FACE_FADE_START)))
        return blend(FACE_LIGHT_VALUE, FACE_SHADE_VALUE, fade)

    colors = {TILE: tile_color, FACE: face_color, BLACK: DARK_VALUE, GREY: GREY_VALUE}
    return encode_png(size, canvas.to_rgba(colors))


def render_window_icon(size):
    supersample = supersample_for(size)
    canvas = Canvas(size, supersample)
    placement = Placement(
        unit_pixels=2 * supersample,
        offset_x=-4 * supersample,
        offset_y=-5 * supersample,
    )

    canvas.fill_polygon([placement.point(*p) for p in CLOAK], WHITE)
    half_width = OUTLINE_GROWTH * placement.unit_pixels
    for shape in FACE_SHAPES:
        hi_res_shape = [placement.point(*p) for p in shape]
        canvas.stroke_polygon(hi_res_shape, WHITE, half_width)
        canvas.fill_polygon(hi_res_shape, WHITE)
    for eye in EYES:
        canvas.fill_polygon([placement.point(*p) for p in eye], TRANSPARENT)

    return encode_png(size, canvas.to_rgba({WHITE: 255}))


def build_ico(png_by_size):
    sizes = sorted(png_by_size)
    header = struct.pack("<HHH", 0, 1, len(sizes))
    offset = 6 + 16 * len(sizes)
    entries = b""
    images = b""
    for size in sizes:
        data = png_by_size[size]
        entries += struct.pack("<BBBBHHII", size % 256, size % 256, 0, 0, 1, 32, len(data), offset + len(images))
        images += data
    return header + entries + images


def main():
    png_by_size = {size: render_tile_icon(size) for size in ICO_SIZES}
    WINDOWS_ICO_PATH.write_bytes(build_ico(png_by_size))
    LINUX_PNG_PATH.write_bytes(render_tile_icon(512))
    PLAY_STORE_PATH.write_bytes(render_play_store_icon(512))
    APP_ICON_PATH.write_bytes(render_window_icon(192))


if __name__ == "__main__":
    main()

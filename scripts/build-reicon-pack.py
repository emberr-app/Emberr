import json
import math
import os
import re
import sys
import xml.etree.ElementTree as ElementTree

ICON_SOURCE = re.compile(r"createIcon\('([^']+)',\s*\{(.*?)\}\);", re.S)
WEIGHT_MARKUP = re.compile(r"\b([OF]):\s*`(.*?)`", re.S)
NUMBER = re.compile(r"-?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?")
CORNER_CURVE = 0.5523
LINE_CAPS = {"butt": 0, "round": 1, "square": 2}
LINE_JOINS = {"miter": 0, "round": 1, "bevel": 2}
INHERITED = ("fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin", "stroke-miterlimit", "fill-rule")


def short_number(value):
    text = f"{round(float(value), 2):.2f}".rstrip("0").rstrip(".")
    return "0" if text in ("", "-0") else text


def compact_path(path_data):
    tokens = re.findall(r"[A-Za-z]|" + NUMBER.pattern, path_data)
    pieces = []
    for token in tokens:
        pieces.append(token if token.isalpha() else short_number(token))
    return " ".join(pieces)


def parse_transform(text):
    matrix = (1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
    for name, raw_args in re.findall(r"(\w+)\(([^)]*)\)", text or ""):
        args = [float(a) for a in NUMBER.findall(raw_args)]
        if name == "translate":
            step = (1.0, 0.0, 0.0, 1.0, args[0], args[1] if len(args) > 1 else 0.0)
        elif name == "rotate":
            angle = math.radians(args[0])
            step = (math.cos(angle), math.sin(angle), -math.sin(angle), math.cos(angle), 0.0, 0.0)
        else:
            raise ValueError(f"Unsupported transform {name}")
        a, b, c, d, e, f = matrix
        a2, b2, c2, d2, e2, f2 = step
        matrix = (a * a2 + c * b2, b * a2 + d * b2, a * c2 + c * d2, b * c2 + d * d2, a * e2 + c * f2 + e, b * e2 + d * f2 + f)
    return matrix


def apply(matrix, x, y):
    a, b, c, d, e, f = matrix
    return a * x + c * y + e, b * x + d * y + f


def rect_path(element, matrix):
    x, y = float(element.get("x", 0)), float(element.get("y", 0))
    width, height = float(element.get("width")), float(element.get("height"))
    rx = float(element.get("rx", element.get("ry", 0)))
    ry = float(element.get("ry", element.get("rx", 0)))
    rx, ry = min(rx, width / 2), min(ry, height / 2)
    kx, ky = rx * CORNER_CURVE, ry * CORNER_CURVE
    commands = [("M", [(x + rx, y)]), ("L", [(x + width - rx, y)])]
    if rx > 0:
        commands.append(("C", [(x + width - rx + kx, y), (x + width, y + ry - ky), (x + width, y + ry)]))
    commands.append(("L", [(x + width, y + height - ry)]))
    if rx > 0:
        commands.append(("C", [(x + width, y + height - ry + ky), (x + width - rx + kx, y + height), (x + width - rx, y + height)]))
    commands.append(("L", [(x + rx, y + height)]))
    if rx > 0:
        commands.append(("C", [(x + rx - kx, y + height), (x, y + height - ry + ky), (x, y + height - ry)]))
    commands.append(("L", [(x, y + ry)]))
    if rx > 0:
        commands.append(("C", [(x, y + ry - ky), (x + rx - kx, y), (x + rx, y)]))
    parts = []
    for command, points in commands:
        parts.append(command)
        for px, py in points:
            tx, ty = apply(matrix, px, py)
            parts.extend([short_number(tx), short_number(ty)])
    parts.append("Z")
    return " ".join(parts)


def ellipse_path(cx, cy, rx, ry):
    left, right = short_number(cx - rx), short_number(cx + rx)
    cy, rx, ry = short_number(cy), short_number(rx), short_number(ry)
    return f"M {left} {cy} A {rx} {ry} 0 1 0 {right} {cy} A {rx} {ry} 0 1 0 {left} {cy} Z"


def points_path(points_text, closes):
    numbers = [short_number(n) for n in NUMBER.findall(points_text)]
    pairs = [f"{numbers[i]} {numbers[i + 1]}" for i in range(0, len(numbers) - 1, 2)]
    return "M " + " L ".join(pairs) + (" Z" if closes else "")


def element_path(element):
    tag = element.tag
    transform = element.get("transform")
    if transform and tag != "rect":
        raise ValueError(f"Unsupported transform on {tag}")
    if tag == "path":
        return compact_path(element.get("d"))
    if tag == "rect":
        return rect_path(element, parse_transform(transform))
    if tag == "circle":
        r = float(element.get("r"))
        return ellipse_path(float(element.get("cx", 0)), float(element.get("cy", 0)), r, r)
    if tag == "ellipse":
        return ellipse_path(float(element.get("cx", 0)), float(element.get("cy", 0)), float(element.get("rx")), float(element.get("ry")))
    if tag == "line":
        return " ".join(["M", short_number(element.get("x1", 0)), short_number(element.get("y1", 0)),
                         "L", short_number(element.get("x2", 0)), short_number(element.get("y2", 0))])
    if tag == "polyline":
        return points_path(element.get("points"), closes=False)
    if tag == "polygon":
        return points_path(element.get("points"), closes=True)
    raise ValueError(f"Unsupported element {tag}")


def collect_layers(element, inherited, opacity, layers):
    if element.tag in ("defs", "clipPath", "title", "desc"):
        return
    style = dict(inherited)
    for name in INHERITED:
        if element.get(name) is not None:
            style[name] = element.get(name)
    opacity *= float(element.get("opacity", 1))
    if element.tag in ("svg", "g"):
        for child in element:
            collect_layers(child, style, opacity, layers)
        return
    has_fill = style.get("fill", "none") != "none"
    has_stroke = style.get("stroke", "none") != "none"
    if not has_fill and not has_stroke:
        has_fill = True
    layer = [element_path(element), 1 if has_fill else 0, 1 if style.get("fill-rule") == "evenodd" else 0]
    stroke_width = float(style.get("stroke-width", 1)) if has_stroke else 0.0
    layer += [short_number(stroke_width), LINE_CAPS[style.get("stroke-linecap", "butt")],
              LINE_JOINS[style.get("stroke-linejoin", "miter")], short_number(style.get("stroke-miterlimit", 4)),
              short_number(opacity)]
    layer = [float(v) if isinstance(v, str) and v != layer[0] else v for v in layer]
    layers.append(layer)


def layers_for(markup):
    root = ElementTree.fromstring(f'<svg fill="none">{markup}</svg>')
    layers = []
    collect_layers(root, {"fill": "none"}, 1.0, layers)
    return layers


def main():
    icons_dir, wanted_list, out_dir = sys.argv[1], sys.argv[2], sys.argv[3]
    wanted_names = open(wanted_list, encoding="utf-8").read().split()
    by_weight = {"O": [], "F": []}
    for wanted_name in wanted_names:
        source = open(os.path.join(icons_dir, wanted_name + ".js"), encoding="utf-8").read()
        match = ICON_SOURCE.search(source)
        name, body = match.group(1), match.group(2)
        for weight, markup in WEIGHT_MARKUP.findall(body):
            by_weight[weight].append({"n": name, "l": layers_for(markup)})
    os.makedirs(out_dir, exist_ok=True)
    for weight, file_name in (("O", "reicon_outline.json"), ("F", "reicon_filled.json")):
        path = os.path.join(out_dir, file_name)
        with open(path, "w", encoding="utf-8") as file:
            json.dump(by_weight[weight], file, separators=(",", ":"))
        print(file_name, len(by_weight[weight]), os.path.getsize(path))


main()

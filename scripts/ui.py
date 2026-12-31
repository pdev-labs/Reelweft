#!/usr/bin/env python3
"""Find a uiautomator node by visible text/description and print its tap point."""
import argparse
import re
import sys
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument("xml")
parser.add_argument("--text")
parser.add_argument("--exact-text", action="store_true")
parser.add_argument("--desc")
parser.add_argument("--desc-nonempty", action="store_true")
parser.add_argument("--exclude-desc")
parser.add_argument("--exclude-text")
parser.add_argument("--class-name", dest="class_name")
parser.add_argument("--min-center-y", type=int, default=-10**9)
parser.add_argument("--max-center-y", type=int, default=10**9)
parser.add_argument("--pick", choices=["first", "last", "top", "bottom"], default="first")
args = parser.parse_args()

try:
    root = ET.parse(args.xml).getroot()
except Exception as exc:
    print(f"could not parse {args.xml}: {exc}", file=sys.stderr)
    sys.exit(1)


def bounds(node):
    match = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
    if not match:
        return None
    return tuple(int(v) for v in match.groups())


matches = []
for node in root.iter("node"):
    a = node.attrib
    box = bounds(node)
    if box is None:
        continue
    left, top, right, bottom = box
    cx, cy = (left + right) // 2, (top + bottom) // 2
    if not (args.min_center_y <= cy <= args.max_center_y):
        continue
    text = a.get("text", "")
    desc = a.get("content-desc", "")
    if args.text is not None:
        if args.exact_text:
            if text != args.text:
                continue
        elif args.text.lower() not in text.lower():
            continue
    if args.desc is not None and args.desc.lower() not in desc.lower():
        continue
    if args.desc_nonempty and not desc.strip():
        continue
    if args.exclude_desc and args.exclude_desc.lower() in desc.lower():
        continue
    if args.exclude_text and args.exclude_text.lower() in text.lower():
        continue
    if args.class_name and args.class_name not in a.get("class", ""):
        continue
    matches.append((cx, cy, top, text, desc))

if not matches:
    sys.exit(2)

if args.pick == "last":
    chosen = matches[-1]
elif args.pick == "top":
    chosen = min(matches, key=lambda m: m[2])
elif args.pick == "bottom":
    chosen = max(matches, key=lambda m: m[2])
else:
    chosen = matches[0]
print(f"{chosen[0]} {chosen[1]}")

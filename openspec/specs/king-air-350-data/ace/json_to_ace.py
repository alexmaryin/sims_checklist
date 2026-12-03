#!/usr/bin/env python3
"""Convert a sims_checklist aircraft JSON file into a native Garmin ACE checklist.

The binary ".ace" container written by Garmin's Aviation Checklist Editor
(ACE, 190-00348-00 Rev. C) is undocumented, but it is a line-oriented file:

    F0 F0 F0 F0                     magic
    00 01                           revision
    <default group> <default list>  one byte each, 0-based
    0D 0A                           CRLF, start of the text section
    <checklist name>                CRLF
    <aircraft make and model>       CRLF
    <aircraft information>          CRLF
    <manufacturer identification>   CRLF
    <copyright information>         CRLF
    <N<group name>                  group, N = indent 0-4
      (N<checklist name>            checklist, N = indent 0-4
        <entry>                     one or more lines
      )
    >
    END
    <checksum>                      4 bytes: ~CRC32(all bytes above), little-endian

Entry lines are "<type><indent><text>" where type is r (challenge + response,
response follows "~"), c (challenge, no response), n (note), t (subtitle),
w (warning), a (caution), p (plain text); indent is 0-4 or "c" for centered.
Blank lines after an entry are literal blank lines.  Text is Windows-1252.

Usage:
    python json_to_ace.py                    # write king_air_350.ace
    python json_to_ace.py --check            # fail if the file is out of date
    python json_to_ace.py --decode FILE      # dump a .ace as readable text
    python json_to_ace.py --stdout           # binary to stdout
"""

from __future__ import annotations

import argparse
import json
import re
import struct
import sys
import zlib
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO_ROOT = HERE.parents[3]

DEFAULT_JSON = (
    REPO_ROOT
    / "shared/src/commonMain/composeResources/files/aircraft/king_air_350.json"
)
DEFAULT_OUT = HERE / "king_air_350.ace"

MAGIC = b"\xf0\xf0\xf0\xf0"
REVISION = b"\x00\x01"
CRLF = b"\r\n"
MAX_INDENT = 4

CHECKLIST_LINE = "LINE"

# Category -> ACE group.  ACE requires the emergency group to be the first
# group in the file, so groups are emitted in this order.
GROUP_ORDER = ("EMERGENCY PROCEDURES", "NORMAL PROCEDURES")
CATEGORY_TO_GROUP = {
    "NON_NORMAL": "EMERGENCY PROCEDURES",
    "NORMAL": "NORMAL PROCEDURES",
    "PROCEDURE": "NORMAL PROCEDURES",
}

MANUFACTURER = "sims_checklist"
COPYRIGHT = "Derived from sims_checklist bundled checklist data"

# Text formatting per entry, mirroring the ACE Entry Properties dialog.
TYPE_CHARS = {
    "plain": "p",
    "note": "n",
    "subtitle": "t",
    "warning": "w",
    "caution": "a",
    "challenge": "c",
    "challenge_response": "r",
}


def sanitize(text: str, where: str, warnings: list[str]) -> str:
    """Fit text to ACE's Text box and to Windows-1252."""
    text = text.replace("\u2192", "->").replace("\u21d2", "->")
    text = text.replace("\u2013", "-").replace("\u2014", "-")
    # "~" separates a challenge from its response, so it cannot appear in text.
    text = re.sub(r"~\s*", "approx. ", text)
    text = re.sub(r"\s*@\s*", " at ", text)

    # ACE's editor rejects these outright; the shipped 172R checklist avoids
    # every one of them, so translate rather than emit them.
    text = text.replace("=", "-")
    for ch in "`[]^{}|":
        if ch in text:
            warnings.append(f"{where}: removed {ch!r} (not accepted by ACE)")
            text = text.replace(ch, "")

    text = re.sub(r"[ \t]+", " ", text).strip()
    text = text.replace("\r", " ").replace("\n", " ")

    kept = []
    for ch in text:
        try:
            ch.encode("cp1252")
        except UnicodeEncodeError:
            warnings.append(f"{where}: replaced non-cp1252 char {ch!r}")
            kept.append("?")
        else:
            kept.append(ch)
    text = "".join(kept)

    if not text:
        warnings.append(f"{where}: text is empty after sanitizing")
    return text


def entry_lines(
    type_name: str,
    text: str,
    response: str = "",
    indent: int = 0,
    warnings: list[str] | None = None,
    where: str = "",
) -> list[str]:
    warnings = warnings if warnings is not None else []
    indent_char = "c" if indent == -1 else str(indent)
    line = TYPE_CHARS[type_name] + indent_char + text
    if response:
        line += "~" + response
    return [line]


def split_details(details: str) -> list[str]:
    return [line.strip() for line in details.splitlines() if line.strip()]


def item_lines(item: dict, where: str, warnings: list[str]) -> list[str]:
    caption = sanitize(item.get("caption", ""), where, warnings)
    action = sanitize(item.get("action", ""), where, warnings)
    lines: list[str] = []

    if caption.upper() == CHECKLIST_LINE:
        # Caption-only rule from the bundled record; ACE has no separator entry,
        # so it becomes a blank line after the previous entry.
        lines.append("")
    elif action:
        lines.extend(entry_lines("challenge_response", caption, action, warnings=warnings, where=where))
    else:
        lines.extend(entry_lines("challenge", caption, warnings=warnings, where=where))

    for detail in split_details(item.get("details", "")):
        note = sanitize(detail, f"{where} details", warnings)
        lines.extend(entry_lines("note", note, indent=1, warnings=warnings, where=where))

    return lines


def build_document(
    aircraft: dict, warnings: list[str] | None = None
) -> tuple[list[str], int, int]:
    """Return (lines of the text section, default group index, default list index)."""
    warnings = warnings if warnings is not None else []

    groups: dict[str, list[dict]] = {name: [] for name in GROUP_ORDER}
    for checklist in aircraft["checklists"]:
        category = checklist.get("category", "NORMAL")
        groups.setdefault(CATEGORY_TO_GROUP[category], []).append(checklist)

    ordered_groups = [name for name in GROUP_ORDER if groups.get(name)]
    if not ordered_groups:
        raise SystemExit("aircraft has no checklists")

    lines: list[str] = [
        sanitize(f'{aircraft["name"]} Checklist', "title", warnings),
        sanitize(aircraft["name"], "aircraft", warnings),
        "Normal procedures",
        MANUFACTURER,
        COPYRIGHT,
    ]

    for group_name in ordered_groups:
        lines.append(f"<0{sanitize(group_name, 'group', warnings)}")
        for checklist in groups[group_name]:
            caption = sanitize(
                checklist["caption"], f"checklist {checklist['id']}", warnings
            )
            lines.append(f"(0{caption}")
            for index, item in enumerate(checklist["items"]):
                where = f"{caption} item {index + 1}"
                lines.extend(item_lines(item, where, warnings))
            lines.append(")")
        lines.append(">")
    lines.append("END")

    return lines, 0, 0


def encode(lines: list[str], default_group: int = 0, default_checklist: int = 0) -> bytes:
    body = bytearray()
    body += MAGIC + REVISION + bytes([default_group, default_checklist]) + CRLF
    for line in lines:
        body += line.encode("cp1252") + CRLF

    checksum = (~zlib.crc32(bytes(body))) & 0xFFFFFFFF
    return bytes(body) + struct.pack("<I", checksum)


def decode(data: bytes) -> tuple[list[str], list[str]]:
    """Decode a .ace file into header lines and text-section lines."""
    if len(data) < 12 or data[:4] != MAGIC:
        raise ValueError("not an ACE file (bad magic)")

    body = data[8:-4]
    expected = struct.unpack("<I", data[-4:])[0]
    actual = (~zlib.crc32(data[:-4])) & 0xFFFFFFFF
    if expected != actual:
        raise ValueError(
            f"checksum mismatch: file says {expected:08X}, computed {actual:08X}"
        )

    lines = body.decode("cp1252").split("\r\n")
    if lines and lines[0] == "":
        lines = lines[1:]
    if lines and lines[-1] == "":
        lines = lines[:-1]
    return lines[:5], lines[5:]


def format_text(header: list[str], lines: list[str]) -> str:
    """Render the text section the way ACE stores it, one directive per line."""
    out = [f"[FILE] Checklist Name | {header[0]}"]
    names = [
        "Aircraft Make and Model",
        "Aircraft Information",
        "Manufacturer Identification",
        "Copyright Information",
    ]
    for name, value in zip(names, header[1:]):
        out.append(f"[FILE] {name} | {value}")
    for line in lines:
        if line == "":
            out.append("[BLANK]")
        elif line[0] == "<":
            out.append(f"[GROUP] {line[2:]}")
        elif line[0] == "(":
            out.append(f"[CHECKLIST] {line[2:]}")
        elif line in ")>":
            continue
        elif line == "END":
            break
        else:
            out.append(f"[ENTRY] {line}")
    return "\n".join(out) + "\n"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--json", type=Path, default=DEFAULT_JSON)
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT)
    parser.add_argument("--stdout", action="store_true")
    parser.add_argument("--decode", type=Path, metavar="FILE")
    parser.add_argument(
        "--check",
        action="store_true",
        help="exit 1 if the output file differs from a fresh build",
    )
    args = parser.parse_args()

    if args.decode:
        header, lines = decode(args.decode.read_bytes())
        sys.stdout.write(format_text(header, lines))
        return 0

    aircraft = json.loads(args.json.read_text(encoding="utf-8"))
    warnings: list[str] = []
    lines, default_group, default_checklist = build_document(aircraft, warnings)
    data = encode(lines, default_group, default_checklist)

    # Round-trip check: the decoder must recover exactly what we wrote.
    header, decoded = decode(data)
    assert header == lines[:5], "header round-trip mismatch"
    assert decoded == lines[5:], "encode/decode round-trip mismatch"

    for warning in warnings:
        print(f"warning: {warning}", file=sys.stderr)

    if args.stdout:
        sys.stdout.buffer.write(data)
        return 0

    if args.check:
        current = args.out.read_bytes() if args.out.exists() else b""
        if current != data:
            print(f"{args.out} is out of date", file=sys.stderr)
            return 1
        print(f"{args.out} is up to date")
        return 0

    args.out.write_bytes(data)
    print(f"wrote {args.out} ({len(data)} bytes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

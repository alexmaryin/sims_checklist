#!/usr/bin/env python3
"""Encode an aviation checklist into a native Garmin ACE (.ace) file, or decode one.

The .ace container is undocumented; this implementation was verified against
files written by Garmin's ACE editor (see references/native-format.md).

Input is a plain-text checklist:

    TITLE: Beech King Air 350 Checklist        checklist name
    AIRCRAFT: Beechcraft King Air 350          make and model
    INFO: Normal procedures                    aircraft information
    MANUFACTURER: Textron Aviation             manufacturer identification
    COPYRIGHT: Derived from ...                copyright information
    DEFAULT_GROUP: 0                           which group opens first (0-based)
    DEFAULT_CHECKLIST: 0                       which checklist in that group

    # GROUP: NORMAL PROCEDURES
    ## PREFLIGHT
    Fuel/Payload Menu -> SET & CHECK CG        challenge + response
    CHALLENGE: Doors                           challenge without a response
    CHALLENGE: V1 | 95-100 KIAS                challenge + response, explicit
    NOTE: Battery position...MIN 23 VOLTS      note
    WARNING: ...                               warning
    CAUTION: ...                               caution
    PLAINTEXT: ...                             plain text
    TITLE: Subtitle                            subtitle inside a checklist

Any item may be prefixed with ">" characters to indent it one level each, e.g.
"> NOTE: ...". A blank line inside a checklist becomes one blank line on the
device. A bare line (no "TYPE:" and no " -> ") is a challenge without response.

Usage:
    python ace_convert.py checklist.txt                  # writes checklist.ace
    python ace_convert.py checklist.txt -o mine.ace
    python ace_convert.py --decode mine.ace              # back to text
    python ace_convert.py checklist.txt --check          # CI: is the .ace current?
    python ace_convert.py checklist.txt --strict         # fail on lossy text
    cat checklist.txt | python ace_convert.py - -o mine.ace
"""

from __future__ import annotations

import argparse
import re
import struct
import sys
import zlib
from pathlib import Path

MAGIC = b"\xf0\xf0\xf0\xf0"
REVISION = b"\x00\x01"
CRLF = b"\r\n"

TYPE_CHARS = {
    "CHALLENGE": "c",
    "NOTE": "n",
    "SUBTITLE": "t",
    "WARNING": "w",
    "CAUTION": "a",
    "PLAINTEXT": "p",
}
CHALLENGE_RESPONSE = "r"

META_KEYS = {
    "TITLE": "title",
    "AIRCRAFT": "aircraft",
    "INFO": "info",
    "MANUFACTURER": "manufacturer",
    "COPYRIGHT": "copyright",
    "DEFAULT_GROUP": "default_group",
    "DEFAULT_CHECKLIST": "default_checklist",
}

DEFAULTS = {
    "title": "Checklist",
    "aircraft": "",
    "info": "",
    "manufacturer": "",
    "copyright": "",
    "default_group": 0,
    "default_checklist": 0,
}

MAX_INDENT = 4


class TextError(ValueError):
    pass


# --------------------------------------------------------------------------- text


def sanitize(
    text: str,
    where: str,
    strict: bool,
    warnings: list[str] | None = None,
) -> str:
    """Fit text to the Windows-1252 / ACE Text box character set."""
    text = text.replace("\u2192", "->").replace("\u21d2", "->")
    text = text.replace("\u2013", "-").replace("\u2014", "-")

    problems = [ch for ch in text if _not_encodable(ch)]
    problems += [ch for ch in "`=[]~@^{}|" if ch in text]
    if problems:
        chars = sorted(set(problems))
        if strict:
            raise TextError(f"{where}: characters not usable in ACE: {chars}")
        if warnings is not None:
            warnings.append(f"{where}: translated {chars}")

    text = re.sub(r"~\s*", "approx. ", text)  # "~" separates response
    text = re.sub(r"\s*@\s*", " at ", text)
    text = re.sub(r"\s*->\s*", " -> ", text)
    text = text.replace("=", "-")
    for ch in "`[]^{}|":
        text = text.replace(ch, _replacement(ch))
    text = re.sub(r"[ \t]+", " ", text).strip()

    kept = []
    for ch in text:
        kept.append("?" if _not_encodable(ch) else ch)
    return "".join(kept)


def _not_encodable(ch: str) -> bool:
    try:
        ch.encode("cp1252")
    except UnicodeEncodeError:
        return True
    return False


def _replacement(ch: str) -> str:
    return {
        "`": "'",
        "=": "-",
        "[": "(",
        "]": ")",
        "~": "-",
        "@": "at",
        "^": "",
        "{": "(",
        "}": ")",
        "|": "/",
    }.get(ch, "?")


def parse(
    text: str,
    strict: bool = False,
    warnings: list[str] | None = None,
) -> tuple[dict, list[tuple[str, int, str, str]]]:
    """Parse the text format into metadata plus ordered structural entries.

    Structural entries are ("group"|"checklist"|"end", 0, name, "") and
    ("entry", indent, type, text) where type is a key of TYPE_CHARS or
    "CHALLENGE_RESPONSE" with text "challenge\\x00response".
    """
    warnings = warnings if warnings is not None else []
    meta = dict(DEFAULTS)
    entries: list[tuple[str, int, str, str]] = []
    in_group = False
    in_checklist = False

    for number, raw in enumerate(text.splitlines(), start=1):
        line = raw.rstrip()
        if not line.strip():
            if in_checklist:
                entries.append(("blank", 0, "", ""))
            continue

        indent = 0
        centered = False
        stripped = line.lstrip()
        if stripped.startswith("|"):
            centered = True
            line = stripped[1:].lstrip()
        while line.startswith(">"):
            indent += 1
            line = line[1:].lstrip()
        if centered:
            if indent:
                raise TextError(f"line {number}: cannot combine '>' indent with '|' centering")
            indent = -1
        elif indent > MAX_INDENT:
            raise TextError(f"line {number}: indent {indent} exceeds {MAX_INDENT}")

        upper = line.upper()
        if upper.startswith("# GROUP:"):
            if in_checklist:
                entries.append(("end", 0, "checklist", ""))
                in_checklist = False
            if in_group:
                entries.append(("end", 0, "group", ""))
            entries.append(("group", 0, sanitize(line[len("# GROUP:"):].strip(), f"line {number}", strict, warnings), ""))
            in_group = True
            continue

        if line.startswith("## "):
            if in_checklist:
                entries.append(("end", 0, "checklist", ""))
            if not in_group:
                raise TextError(f"line {number}: checklist before any # GROUP")
            entries.append(("checklist", 0, sanitize(line[3:].strip(), f"line {number}", strict, warnings), ""))
            in_checklist = True
            continue

        if not in_group:
            for key, name in META_KEYS.items():
                if upper.startswith(key + ":"):
                    value = line[len(key) + 1:].strip()
                    if name in ("default_group", "default_checklist"):
                        meta[name] = int(value or 0)
                    else:
                        meta[name] = sanitize(value, f"line {number}", strict, warnings)
                    break
            else:
                raise TextError(f"line {number}: expected metadata or '# GROUP:'")
            continue

        if not in_checklist:
            raise TextError(f"line {number}: item outside a ## checklist")

        key, sep, value = line.partition(":")
        key = key.strip().upper()
        typed = sep and (key in TYPE_CHARS or key in ("CHALLENGE", "TITLE"))

        if typed and key == "TITLE":
            # Inside a checklist TITLE is a subtitle, not the file title.
            entries.append(("entry", indent, "t", sanitize(value, f"line {number}", strict, warnings)))
        elif typed and key == "CHALLENGE":
            challenge, bar, response = value.partition("|")
            if bar:
                entries.append(
                    (
                        "entry",
                        indent,
                        CHALLENGE_RESPONSE,
                        sanitize(challenge, f"line {number}", strict, warnings)
                        + "\x00"
                        + sanitize(response, f"line {number}", strict, warnings),
                    )
                )
            else:
                entries.append(("entry", indent, "c", sanitize(value, f"line {number}", strict, warnings)))
        elif typed:
            entries.append(("entry", indent, TYPE_CHARS[key], sanitize(value, f"line {number}", strict, warnings)))
        elif " -> " in line:
            challenge, response = line.split(" -> ", 1)
            entries.append(
                (
                    "entry",
                    indent,
                    CHALLENGE_RESPONSE,
                    sanitize(challenge, f"line {number}", strict, warnings)
                    + "\x00"
                    + sanitize(response, f"line {number}", strict, warnings),
                )
            )
        else:
            entries.append(("entry", indent, "c", sanitize(line, f"line {number}", strict, warnings)))

    if in_checklist:
        entries.append(("end", 0, "checklist", ""))
    if in_group:
        entries.append(("end", 0, "group", ""))

    if meta["default_group"] >= max(1, sum(1 for e in entries if e[0] == "group")):
        raise TextError("DEFAULT_GROUP points past the last group")
    if not any(e[0] == "checklist" for e in entries):
        raise TextError("checklist has no ## checklist section")
    return meta, entries


def render_lines(meta: dict, entries: list[tuple[str, int, str, str]]) -> list[str]:
    lines = [
        meta["title"],
        meta["aircraft"],
        meta["info"],
        meta["manufacturer"],
        meta["copyright"],
    ]
    for kind, indent, type_name, text in entries:
        if kind == "group":
            lines.append(f"<{indent}{type_name}")
        elif kind == "checklist":
            lines.append(f"({indent}{type_name}")
        elif kind == "end":
            lines.append(")" if type_name == "checklist" else ">")
        elif kind == "blank":
            lines.append("")
        elif type_name == CHALLENGE_RESPONSE:
            challenge, response = text.split("\x00", 1)
            indent_char = "c" if indent < 0 else str(indent)
            lines.append(f"r{indent_char}{challenge}~{response}")
        else:
            indent_char = "c" if indent < 0 else str(indent)
            lines.append(f"{type_name}{indent_char}{text}")
    lines.append("END")
    return lines


# -------------------------------------------------------------------------- binary


def encode(meta: dict, entries: list) -> bytes:
    lines = render_lines(meta, entries)
    default_group = meta["default_group"]
    default_checklist = meta["default_checklist"]

    body = bytearray()
    body += MAGIC + REVISION + bytes([default_group, default_checklist]) + CRLF
    for line in lines:
        body += line.encode("cp1252") + CRLF

    checksum = (~zlib.crc32(bytes(body))) & 0xFFFFFFFF
    return bytes(body) + struct.pack("<I", checksum)


def decode(data: bytes) -> tuple[dict, list[tuple[str, int, str, str]]]:
    """Decode a .ace file back into the text model (checksum verified)."""
    if len(data) < 12 or data[:4] != MAGIC:
        raise TextError("not an ACE file (bad magic number)")
    expected = struct.unpack("<I", data[-4:])[0]
    actual = (~zlib.crc32(data[:-4])) & 0xFFFFFFFF
    if expected != actual:
        raise TextError(f"checksum mismatch: file {expected:08X}, computed {actual:08X}")

    default_group, default_checklist = data[6], data[7]
    lines = data[8:-4].decode("cp1252").split("\r\n")
    if lines and lines[0] == "":
        lines = lines[1:]
    if lines and lines[-1] == "":
        lines = lines[:-1]
    if len(lines) < 6:
        raise TextError("file too short")

    header, body = lines[:5], lines[5:]
    meta = dict(
        DEFAULTS,
        title=header[0],
        aircraft=header[1],
        info=header[2],
        manufacturer=header[3],
        copyright=header[4],
        default_group=default_group,
        default_checklist=default_checklist,
    )

    entries: list[tuple[str, int, str, str]] = []
    for line in body:
        if line == "":
            entries.append(("blank", 0, "", ""))
        elif line == "END":
            break
        elif line[0] == "<":
            entries.append(("group", int(line[1]) if line[1].isdigit() else 0, line[2:], ""))
        elif line[0] == "(":
            entries.append(("checklist", int(line[1]) if line[1].isdigit() else 0, line[2:], ""))
        elif line == ")":
            entries.append(("end", 0, "checklist", ""))
        elif line == ">":
            entries.append(("end", 0, "group", ""))
        elif line[0] == CHALLENGE_RESPONSE and "~" in line:
            challenge, response = line[2:].split("~", 1)
            indent = -1 if line[1] == "c" else (int(line[1]) if line[1].isdigit() else 0)
            entries.append(("entry", indent, CHALLENGE_RESPONSE, challenge + "\x00" + response))
        elif line[0] in "cnwtap" and len(line) > 1:
            type_name = {"c": "c", "n": "n", "t": "t", "w": "w", "a": "a", "p": "p", "r": "r"}[line[0]]
            indent = -1 if line[1] == "c" else (int(line[1]) if line[1].isdigit() else 0)
            entries.append(("entry", indent, type_name, line[2:]))
        else:
            entries.append(("entry", 0, "p", line))
    return meta, entries


def format_text(meta: dict, entries: list) -> str:
    out = [
        f"TITLE: {meta['title']}",
        f"AIRCRAFT: {meta['aircraft']}",
        f"INFO: {meta['info']}",
        f"MANUFACTURER: {meta['manufacturer']}",
        f"COPYRIGHT: {meta['copyright']}",
        f"DEFAULT_GROUP: {meta['default_group']}",
        f"DEFAULT_CHECKLIST: {meta['default_checklist']}",
        "",
    ]
    names = {v: k for k, v in TYPE_CHARS.items()}
    for kind, indent, type_name, text in entries:
        prefix = "| " if indent < 0 else ">" * indent + (" " if indent else "")
        if kind == "group":
            out.append(f"# GROUP: {type_name}")
        elif kind == "checklist":
            out.append(f"## {type_name}")
        elif kind == "end":
            continue
        elif kind == "blank":
            out.append("")
        elif type_name == CHALLENGE_RESPONSE:
            challenge, response = text.split("\x00", 1)
            out.append(f"{prefix}CHALLENGE: {challenge} | {response}")
        else:
            out.append(f"{prefix}{names.get(type_name, 'PLAINTEXT')}: {text}")
    return "\n".join(out).rstrip("\n") + "\n"


# ----------------------------------------------------------------------------- cli


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("input", type=Path, help="checklist text file, or .ace when --decode")
    parser.add_argument("-o", "--out", type=Path, help="output .ace path (default: input with .ace suffix)")
    parser.add_argument("--decode", action="store_true", help="decode a .ace file back to text")
    parser.add_argument("--check", action="store_true", help="exit 1 if the output file is out of date")
    parser.add_argument("--strict", action="store_true", help="fail instead of sanitizing lossy characters")
    parser.add_argument("--stdout", action="store_true", help="write the binary to stdout")
    args = parser.parse_args(argv)

    try:
        if args.decode:
            meta, entries = decode(args.input.read_bytes())
            if args.check or args.stdout:
                parser.error("--decode cannot be combined with --check/--stdout")
            sys.stdout.write(format_text(meta, entries))
            return 0

        source = args.input.read_text(encoding="utf-8") if str(args.input) != "-" else sys.stdin.read()
        warnings: list[str] = []
        meta, entries = parse(source, strict=args.strict, warnings=warnings)
        for warning in warnings:
            print(f"warning: {warning}", file=sys.stderr)
        data = encode(meta, entries)

        if args.stdout:
            sys.stdout.buffer.write(data)
            return 0

        out = args.out or (args.input if str(args.input) != "-" else Path("checklist.txt")).with_suffix(".ace")
        if args.check:
            current = out.read_bytes() if out.exists() else b""
            if current != data:
                print(f"{out} is out of date", file=sys.stderr)
                return 1
            print(f"{out} is up to date")
            return 0

        out.write_bytes(data)
        print(f"wrote {out} ({len(data)} bytes)")
        return 0
    except TextError as error:
        print(f"error: {error}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    raise SystemExit(main())

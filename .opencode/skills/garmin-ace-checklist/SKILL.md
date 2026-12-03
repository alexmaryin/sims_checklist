---
name: garmin-ace-checklist
description: >
  Converts an aviation checklist (POH/AFM PDF, another app's checklist, CSV,
  Markdown, or a JSON catalogue) into a native Garmin ACE .ace file usable on
  G3X/G3X Touch, G1000, G3000, GTN 5.13+, GPSMAP 695/696 and aera 795/796, or
  decodes an existing .ace back to editable text. Use when someone mentions
  Garmin ACE, Aviation Checklist Editor, .ace checklist files, Garmin onboard
  checklists, or asks to port checklists to a Garmin avionics/EFB.
license: Apache-2.0
metadata:
  author: sims_checklist
  version: "1.0.0"
---

# Garmin ACE checklist conversion

The `.ace` container is undocumented but fully mapped in
`references/native-format.md`. `scripts/ace_convert.py` encodes and decodes it;
it reproduces Garmin-authored files byte for byte.

In this repository the worked example is the King Air 350:
`openspec/specs/king-air-350-data/ace/` (JSON → `.ace` generator, generated
file, README). Reuse its conventions. If a format rule changes, update both
that generator and `scripts/ace_convert.py` so they cannot drift.

## Quick start

```console
# write checklist.ace from the text format below
python .opencode/skills/garmin-ace-checklist/scripts/ace_convert.py checklist.txt

# verify the binary is current (CI)
python .opencode/skills/garmin-ace-checklist/scripts/ace_convert.py checklist.txt --check

# inspect/decode any .ace
python .opencode/skills/garmin-ace-checklist/scripts/ace_convert.py --decode file.ace

# fail instead of silently sanitizing bad characters
python .opencode/skills/garmin-ace-checklist/scripts/ace_convert.py checklist.txt --strict
```

## Input format

```text
TITLE: Beech King Air 350 Checklist       checklist name (device title)
AIRCRAFT: Beechcraft King Air 350         make and model
INFO: Normal procedures                   aircraft information / tail number
MANUFACTURER: Textron Aviation            manufacturer identification
COPYRIGHT: Derived from ...
DEFAULT_GROUP: 0                          0-based group opened first
DEFAULT_CHECKLIST: 0                      0-based checklist in that group

# GROUP: NORMAL PROCEDURES
## PREFLIGHT
Fuel/Payload Menu -> SET & CHECK CG       challenge + response
CHALLENGE: Doors                          challenge without response
CHALLENGE: V1 | 95-100 KIAS               explicit challenge + response
NOTE: Battery position...MIN 23 VOLTS     note
WARNING: ... / CAUTION: ... / PLAINTEXT: ...
TITLE: Subheading                         subtitle inside a checklist

> NOTE: indented note                     one ">" per indent level (max 4)
| NOTE: centered note                      centering ("c" indent on device)
```

A blank line inside a checklist becomes a blank line on the device. A line with
neither `TYPE:` nor ` -> ` is a challenge without a response.

## Conversion workflow

1. **Extract the source.** Prefer real selectable text:
   `pdftotext -layout in.pdf out.txt` or PyMuPDF (`page.get_text()`). Never
   reconstruct procedures from memory or from a photo of a page.
2. **Outline it.** Map the source to `# GROUP` (normal / abnormal / emergency)
   and `## checklist` headings. Preserve the source order. Sections that are
   not actions (limitations, performance tables, takeoff-speed charts) are
   either omitted or attached as `NOTE:` under the nearest relevant item.
3. **Classify each line** with the table below. Do not invent WARNING/CAUTION
   text — only carry over what the source calls out.
4. **Write the text file**, then encode and decode it:
   the decoded text must read exactly like the source outline.
5. **Audit counts.** Every source item must appear once; every reference line
   must appear as a note. Compare per-checklist totals against the source.
6. **Validate the binary** with `--check` and, ideally, open it in Garmin ACE
   or on the target device before flight.

### Classifying source lines

| Source shape | ACE entry |
|---|---|
| `Battery switch — ON` / switch, lever, knob with a target state | `Label -> RESPONSE` (challenge + response) |
| Procedural sentence with no single response, "Land as soon as practical" | `CHALLENGE:` (no response) |
| Reference figure, limitation, power table, speed schedule | `NOTE:` (indent under its challenge) |
| Manufacturer WARNING / CAUTION box | `WARNING:` / `CAUTION:` |
| Section heading inside a checklist ("IF ENGINE FAILS TO START") | `TITLE:` (subtitle) |
| Visual rule / separator in the source | blank line |
| Free-form paragraph | `PLAINTEXT:` |

House style used by the bundled King Air record: challenges flush left,
supporting notes indented one level (`> NOTE:`), one item per source line,
captions kept in the source's upper/lower case.

## Validation

```console
python .../ace_convert.py checklist.txt
python .../ace_convert.py --decode checklist.ace    # compare with the outline
python .../ace_convert.py checklist.txt --check
```

The script refuses to write a file whose checksum does not verify on decode, and
its header/footer must match `references/native-format.md`. As an independent
cross-check, decoding a Garmin-authored `.ace` and re-encoding it must be a
byte-for-byte match — `usrchk.ace` and a real 172R checklist both round-trip
identically.

If a browser/third-party decoder is available (for example the API behind
`checklistace.com`), uploading the generated file and getting `checksumOk: true`
is a cheap independent confirmation. Never make production output depend on a
network service.

## Pitfalls

- **Checksum is not plain CRC32.** Store `~CRC32(all bytes before it)` as
  little-endian, or the device rejects the file.
- **`~` is the challenge/response separator.** It cannot appear in text; write
  "approx." instead.
- **Windows-1252 only.** `°` is fine; arrows, em dashes and smart quotes are not.
- **The ACE editor rejects `` ` = [ ] ~ @ ^ { } | ``** and Garmin's own
  checklist files avoid them. The script translates them (`=` → `-`,
  `@` → `at`, `|` → `/`, `→` → `->`). Review its warnings.
- **No blank line after the five metadata lines.** The file is
  `magic + revision + defaults + CRLF`, then the metadata lines immediately
  followed by the first `<GROUP`.
- **Emergency group must be first** if the installation has an EMERGCY
  softkey; default group/checklist bytes pick what opens first.
- **Filename is installation-specific** (`chklist.ace` on G1000, others per
  OEM). The container does not carry a required name.
- **Long lines are legal** (Garmin's 172R file has 300+ character entries) but
  wrap badly on small displays; break reference tables into one note per row.
- **Don't trust PDF columns.** Verify item order against the page image; two
  column layouts frequently interleave.

## Reference

- `references/native-format.md` — byte layout, entry types, checksum, worked
  hexdump.
- `assets/verification-checklist.md` — pre-flight checklist for a conversion.

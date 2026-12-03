# Native Garmin ACE (.ace) format

Reverse-engineered from files written by Garmin's Aviation Checklist Editor 2.2
and the Garmin ACE User's Guide (190-00348-00 Rev. C, which documents the editor
UI only). Validated byte-for-byte against:

- `usrchk.ace` — Garmin ACE output with one of every entry type
- `checklist172R.ace` — 29 KB Garmin-authored Cessna 172R checklist
- `minimal.ace`, `checklistProbe.ace` — ACE test files
- independent decoder at `checklistace.com` (`checksumOk: true`)

## Layout

```
offset 0   F0 F0 F0 F0        magic
offset 4   00 01              revision (observed constant)
offset 6   <default group>    one byte, 0-based
offset 7   <default checklist> one byte, 0-based
offset 8   0D 0A              CRLF
           "<checklist name>" CRLF
           "<make and model>" CRLF
           "<aircraft information>" CRLF
           "<manufacturer identification>" CRLF
           "<copyright information>" CRLF
           <structure> ...
           "END" CRLF
last 4     <checksum>         ~CRC32(offset 0 .. last byte before checksum)
```

The five metadata lines correspond to the ACE File Properties dialog, in this
order. Line 3 is "Aircraft Information (i.e., aircraft-specific
identification)" — a tail number in Garmin's own files. Tools that only know the
container sometimes label lines 3 and 4 `TAIL:` and `TYPE:`.

There is **no blank line** between the metadata and the first group.

## Structure lines

| Line | Meaning |
|------|---------|
| `<N` + name | start group; `N` = indent 0–4 |
| `(N` + name | start checklist; `N` = indent 0–4 |
| `)` | end checklist |
| `>` | end group |
| `END` | end of document (before the checksum) |

Groups nest checklists; checklists contain entries. A group with no checklists
is accepted by the decoder. Checklist/group names are free text.

## Entry lines

```
<type><indent><text>[~<response>]
```

| Type | ACE Entry Type | Notes |
|------|----------------|-------|
| `r` | Challenge | Response separated by `~`; response right-justified |
| `c` | Challenge | No response slot |
| `n` | Note | |
| `t` | Subtitle | |
| `w` | Warning | |
| `a` | Caution | |
| `p` | Plain Text | |

`<indent>` is `0`–`4`, or lowercase `c` for centered text. Centering is not
offered for Challenge entries in the editor, but the byte is accepted.

Blank lines after an entry (the editor's "number of blank lines to follow
entry") are literal empty CRLF lines. There is no separator entry.

Text is Windows-1252, CRLF line endings throughout, no BOM. The ACE editor
rejects `` ` = [ ] ~ @ ^ { } | ``; Garmin's shipped files contain none of them.
`~` must never appear inside text because it splits challenge from response.

## Checksum

```python
import struct, zlib

body = data[:-4]
data[-4:] == struct.pack("<I", (~zlib.crc32(body)) & 0xFFFFFFFF)
```

Equivalently: standard CRC-32 of everything except the last four bytes,
bitwise-inverted, stored little-endian. A file with a wrong checksum is
rejected by the device (and flagged by decoders).

## Worked example

`usrchk.ace` (382 bytes) in full:

```
F0 F0 F0 F0 00 01 00 00 0D 0A
GARMIN CHECKLIST PN XXX-XXXXX-XX
Aircraft Make and Model
Aircraft specific identification
Manufacturer Identification
Copyright Information
<0NORMAL
(0PREFLIGHT
r0EXTERNAL INSPECTION~DONE
p0PLAIN TEXT
n0NOTE
t0SUBTLE
w0WARNING
a0CAUTION
r0CHALLENGE~RESPONSE
)
(0BEFORE START
r0PARKING BRAKE~SET
r0MIXTURE~FULL RICH
r0SOMETHING ELSE~CHECK
)
>
END
DA 66 69 07        <- ~CRC32, little-endian
```

## Producing a file

Use `scripts/ace_convert.py`:

```console
python ace_convert.py checklist.txt -o mine.ace
python ace_convert.py --decode mine.ace
```

For the bundled sims_checklist JSON catalogue, use
`openspec/specs/king-air-350-data/ace/json_to_ace.py`; it applies the same
container rules to the `Aircraft`/`Checklist`/`Item` schema.

## Open questions / cautions

- The revision bytes `00 01` are the only value observed; each metadata byte is
  a single byte, so default indexes are limited to 0–255.
- No documented maximum entry length was found. Very long lines decode fine but
  may not fit small displays, so split reference tables into one note per row.
- Whether the device wraps or truncates overlong lines was not verified; test on
  the target unit before relying on long entries.
- Filenames are OEM-specific (`chklist.ace` on G1000); the container carries no
  name requirement.

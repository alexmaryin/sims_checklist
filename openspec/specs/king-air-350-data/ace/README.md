# Native Garmin ACE checklist — Beech King Air 350

`king_air_350.ace` is a real Garmin `.ace` file, generated from
`shared/src/commonMain/composeResources/files/aircraft/king_air_350.json`.

`usrchk.ace` (one directory up) is the reference exemplar produced by Garmin's
Aviation Checklist Editor; this generator reproduces its container byte for
byte. The result was independently verified with the decoder behind
`checklistace.com` (`checksumOk: true`) and against the format description in
[MaggieLeber/checklist](https://github.com/MaggieLeber/checklist).

For converting other aircraft or checklists, use the
`garmin-ace-checklist` skill (`.opencode/skills/garmin-ace-checklist/`); it has
the full format reference and a generic text→`.ace` converter.

## Regenerate

```console
python openspec/specs/king-air-350-data/ace/json_to_ace.py
python openspec/specs/king-air-350-data/ace/json_to_ace.py --check     # CI-friendly
python openspec/specs/king-air-350-data/ace/json_to_ace.py --decode openspec/specs/king-air-350-data/usrchk.ace
```

## Container format

| Bytes | Meaning |
|-------|---------|
| `F0 F0 F0 F0` | magic |
| `00 01` | revision |
| 2 bytes | default group, default checklist (0-based) |
| `0D 0A` | CRLF |
| 5 lines | checklist name, make and model, aircraft information, manufacturer, copyright |
| `<N` / `(N` | group / checklist, `N` = indent 0–4 |
| `)` / `>` / `END` | checklist end / group end / file end |
| last 4 bytes | `~CRC32(all preceding bytes)`, little-endian |

Entries are `<type><indent><text>`:

| Type | Meaning | Type | Meaning |
|------|---------|------|---------|
| `r` | challenge + response (`text~response`) | `n` | note |
| `c` | challenge without response | `t` | subtitle |
| `w` | warning | `a` | caution |
| `p` | plain text | `N` | `0`–`4`, or `c` for centered |

Blank lines after an entry are literal blank lines. Text is Windows-1252.

## Mapping from the bundled record

| JSON | ACE |
|------|-----|
| checklist | checklist, grouped by `category` (`NON_NORMAL` → EMERGENCY PROCEDURES, emitted first) |
| item `caption` + `action` | challenge with response (`r0`) |
| item `caption` with empty `action` | challenge without response (`c0`) |
| item `details`, one per line | note indented one level (`n1`) |
| item with `caption == "LINE"` | blank line |

Text is sanitized because ACE's editor rejects `` ` = [ ] ~ @ ^ { } | `` and the
shipped 172R checklist avoids all of them: `~` becomes `approx.`, `@` becomes
`at`, `=` becomes `-`, `→` becomes `->`. Everything else, including `°`, is kept.

The King Air record has no `NON_NORMAL` checklists, so there is no EMERGENCY
PROCEDURES group. Add one at the top if the installation expects the EMERGCY
softkey to open a group.

The file must be renamed to whatever the OEM documentation requires (for
example `chklist.ace` on a G1000) and copied to the root of the SD card.

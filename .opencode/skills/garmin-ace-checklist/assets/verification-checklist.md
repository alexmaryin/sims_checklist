# ACE conversion verification checklist

Run through this before treating a generated `.ace` as flight-ready.

## Source fidelity

- [ ] Source is the current POH/AFM revision (or the operator's approved checklist)
- [ ] Text came from real selectable text, not OCR or memory
- [ ] Columns/headings were checked against the page image (order not interleaved)
- [ ] Every source item appears exactly once in the output
- [ ] No procedure was invented, merged, or reordered
- [ ] WARNING/CAUTION entries match the source wording; none were invented
- [ ] Reference figures (V-speeds, power settings, limitations) are retained as notes
- [ ] Non-action sections (performance charts, limitations pages) were intentionally
      omitted or attached as notes — the decision is documented

## Structure

- [ ] Emergency group, if any, is the **first** group
- [ ] Group and checklist order matches the source
- [ ] `DEFAULT_GROUP` / `DEFAULT_CHECKLIST` point at the intended opening page
- [ ] Checks that are not actions use `CHALLENGE:` (no response), not an empty response
- [ ] Supporting notes are indented under their challenge (`> NOTE:`)
- [ ] Visual rules were turned into blank lines, not fake items

## Binary

- [ ] `ace_convert.py checklist.txt --check` passes
- [ ] `--decode` output matches the source outline, line for line
- [ ] Header lines are: checklist name, make/model, aircraft information,
      manufacturer, copyright — in that order, no blank line before the first group
- [ ] Checksum verifies (the script refuses to decode a bad one)
- [ ] File is Windows-1252 with CRLF; no BOM
- [ ] No `~` in text; `=`/`@`/`|`/brackets translated and reviewed
- [ ] Generated file was opened in Garmin ACE or on the target device
- [ ] File is renamed per the OEM documentation and copied to the SD-card root

## Regression (after changing the converter)

- [ ] `usrchk.ace` decodes and re-encodes byte-for-byte identical
- [ ] A Garmin-authored aircraft checklist (e.g. 172R) round-trips identical
- [ ] The bundled King Air 350 `.ace` still matches
      `openspec/specs/king-air-350-data/ace/king_air_350.ace`
- [ ] An independent decoder reports `checksumOk: true`

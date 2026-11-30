# Team-authored Aseprite artwork

`characters/` holds all 24 original `.aseprite` files supplied by the team.
The adjacent preview sheet displays each character with its three emotions.

Each character has a matching runtime PNG in:
`src/edu/batstateu/javajolt/ui/swing/assets/characters/`

The project uses **idle**, **correct**, and **hurt**. For older file naming,
`Happy` means `correct` and `Ouch`/`damaged` means `hurt`.

To regenerate PNGs from the Aseprite sources, use:

```bash
python -m pip install pillow
python tools/export_character_sprites.py
```

The exporter supports the present source pack's single-frame RGBA layer layout.
It also removes the white exterior background of the main mascot sprites.

## Achievement badges

`achievements/` holds the ten original team-authored Aseprite badge files.
Runtime PNGs are in `src/edu/batstateu/javajolt/ui/swing/assets/achievements/`.
Regenerate with `python tools/export_achievement_badges.py` (Pillow required only for export).

## Official application icon

- `icons/javajoltIcon.aseprite`: untouched, team-authored editable source.
- `icons/javajolt_icon_source.png`: byte-preserved supplied PNG reference.
- `icons/javajolt_icon_master.png`: optimized transparent **88 x 88** master.
- `icons/javajolt.ico`: Windows ICO containing 16, 24, 32, 48, 64, 128 and 256 px images.
- Runtime PNGs: `src/edu/batstateu/javajolt/ui/swing/assets/icons/javajolt_<size>.png` at the same seven sizes.

The actual supplied Aseprite is one-frame **80 x 80 RGBA**, with visible pixels
touching all four canvas edges; it differs from the preliminary 110 x 110 brief.
The master centers those original pixels with four transparent pixels on each
side. No artwork pixels, proportions, colors or transparency were changed.
The 88 px framing was selected by inspecting the small variants: a 96 px draft
lost the eye pixels at 16 px; the final 88 px canvas retains them.

Regenerate after updating the editable source:

```powershell
python -m pip install --upgrade pillow
python -B tools/export_application_icons.py
```

This development-only exporter reuses the existing single-frame RGBA Aseprite
decoder without the character exporter's white-background removal. It crops
only transparent margins, centers the visible pixels on `MASTER_SIDE`, and
generates **each size directly from the master with nearest-neighbor sampling**.
It checks source-byte preservation, palette membership, alpha borders and ICO
decoding. Python 3.14 / Pillow 13.0 were used for this export. Players need Java
only; all PNG/ICO results are included. Adjust `MASTER_SIDE` if future artwork
needs different framing; inspect 16 and 24 px output before accepting a revision.

The ICO is a genuine seven-entry icon directory with six 32-bit DIB images and
explicit 1-bit transparency masks, plus a lossless 256 px PNG frame. Its RGBA
pixels match the runtime PNG variants exactly; no second resizing is performed.
Swing uses the PNGs through `MainWindow.configureWindowIcon()` and `UiAssets`.
The ICO is for shortcuts or future native packaging and is never loaded by Java.

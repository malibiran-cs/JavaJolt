# Official application icon integration

## Result and framing

JavaJolt now supplies seven official icon images through
`MainWindow.configureWindowIcon()` during its primary constructor, before the
frame becomes visible. The existing `UiAssets.image()` cache and classpath,
override and source fallback paths are reused. Available valid variants are
installed together with `JFrame.setIconImages()`. Missing, unreadable or wrongly
sized variants produce development warnings and are skipped; no valid icons
leaves the system default intact. Essential-resource loading remains strict.
Themes do not recolor or reload the icons.

The supplied file differs from the preliminary brief: it is a single-frame,
**80 × 80 RGBA** Aseprite image, with visible pixels reaching all four edges,
rather than a 110 × 110 canvas with 70 × 54 bounds. Its bytes remain unchanged:

`9d52f8ebaf9121af1e9b73b297b4f24c1e205e889eeb4ff8be7dda93af68728b` (SHA-256).

The supplied matching PNG is preserved as `javajolt_icon_source.png`. The final
master is **88 × 88**, with the original 80 × 80 pixels centered at **(4, 4)**.
No visible pixels, colors, proportions or alpha values were changed. An initial
96 px master lost eye pixels in its 16 px export; the final framing retains them.
Fine details are necessarily coarse at 16 px, but the head, eyes and antenna
remain recognizable. No small-size artwork was independently redesigned.

Python 3.14 / Pillow 13.0 and the project's existing single-frame Aseprite reader
were used only during development. Each PNG is generated **directly from the
master using nearest-neighbor sampling**. Players require no conversion tools.

| Asset | Resolutions / format |
| --- | --- |
| Runtime transparent PNGs | 16, 24, 32, 48, 64, 128, 256 px square |
| Windows ICO | The same seven resolutions; 16–128 px use 32-bit DIBs with transparency masks, 256 px uses lossless PNG |

The ICO has a real seven-entry icon directory. Its decoded RGBA pixels match
every corresponding runtime PNG exactly. Windows supports multiple icon sizes
for different shell surfaces; see [Microsoft's icon guidance](https://learn.microsoft.com/en-us/windows/win32/uxguide/vis-icons).
Swing uses PNGs; the ICO is for shortcuts and future native packaging.

## Files

All paths below are relative to the repository root.

| File | Responsibility |
| --- | --- |
| `src/edu/batstateu/javajolt/ui/swing/MainWindow.java` | One optional icon initialization path shared by all constructors |
| `src/edu/batstateu/javajolt/ui/swing/UiAssets.java` | Javadoc clarification that standalone icons use actual exported dimensions; loader behavior unchanged |
| `src/edu/batstateu/javajolt/preview/StagePreview.java` | Difficulty switcher copies its game window's icon list |
| `src/edu/batstateu/javajolt/ui/swing/assets/README.txt` | Runtime catalog, sizing and optional failure behavior |
| `art-source/README.md` | Source provenance, framing and regeneration instructions |
| `README.md` | Optional Windows shortcut customization instructions |
| `RUN_TESTS.bat` | Registers the new icon check |
| `tests/ApplicationIconCheck.java` | Raster/ICO checks, native window lifecycle and isolated resource-route startup checks |
| `tests/QuizStagePreviewCheck.java` | Verifies game and difficulty switcher share seven official icons |
| `tools/export_application_icons.py` | Repeatable exact artwork extraction, PNG/ICO export and integrity checks |
| `art-source/icons/javajoltIcon.aseprite` | Original supplied editable artwork, adopted unchanged |
| `art-source/icons/javajolt_icon_source.png` | Byte-preserved supplied PNG reference |
| `art-source/icons/javajolt_icon_master.png` | Regenerated optimized 88 px master |
| `art-source/icons/javajolt.ico` | Generated Windows multi-resolution icon |
| `src/edu/batstateu/javajolt/ui/swing/assets/icons/javajolt_16.png` | 16 px runtime icon |
| `src/edu/batstateu/javajolt/ui/swing/assets/icons/javajolt_24.png` | 24 px runtime icon |
| `src/edu/batstateu/javajolt/ui/swing/assets/icons/javajolt_32.png` | 32 px runtime icon |
| `src/edu/batstateu/javajolt/ui/swing/assets/icons/javajolt_48.png` | 48 px runtime icon |
| `src/edu/batstateu/javajolt/ui/swing/assets/icons/javajolt_64.png` | 64 px runtime icon |
| `src/edu/batstateu/javajolt/ui/swing/assets/icons/javajolt_128.png` | 128 px runtime icon |
| `src/edu/batstateu/javajolt/ui/swing/assets/icons/javajolt_256.png` | 256 px runtime icon |
| `progress-documentations/change-reports/application-icon-integration.md` | This report |
| `progress-documentations/change-reports/icon-evidence/icon-framing-review.png` | Small-size framing comparison |
| `progress-documentations/change-reports/icon-evidence/icon-review.png` | Final variants on dark/light backgrounds, with labeled zoom levels |
| `progress-documentations/change-reports/icon-evidence/running-window.png` | Native Windows game-window screenshot |
| `progress-documentations/change-reports/icon-evidence/taskbar.png` | Native Windows running taskbar icon screenshot |
| `progress-documentations/change-reports/icon-evidence/alt-tab-javajolt.png` | JavaJolt-only crop of native Alt + Tab screenshot |

`GameApplication.java` and `RUN_JAVAJOLT.bat` are unchanged. No gameplay, sound,
settings, editor, layout, sprite, theme or navigation implementation was changed.
Pre-existing unrelated working-tree files were left intact. No commit was made.

## Verification

- Complete source/test compilation with UTF-8 and `javac --release 21` succeeded
  into a temporary build directory. The sandboxed compiler initially could not
  close its resources; compilation succeeded outside the sandbox.
- **69 application icon checks passed**, including PNG dimensions, transparent
  borders, cache identity, ICO directory/pixel/mask integrity, constructor setup,
  dark/light theme independence, navigation and minimize/restore retention.
- Independent child JVMs passed: all icons missing, partial availability with
  corrupt and wrongly sized files, `javajolt.assets` override, and packaged
  classpath resources running the real `GameApplication.main()` entry point.
  Each rejected optional variant warns; normal assets produce no icon warnings.
- **All 19 existing regression suites passed**: progression, content coverage,
  mechanics, tutorial, Jolt sounds, Swing navigation/timers, enemy/badge artwork,
  settings, music lifecycle/routing, dashboard, countdown sounds, jingle ducking,
  quiz layout, StagePreview and both editor checks. Notable totals: Mechanics
  491, Tutorial 755, Settings 240, QuizLayout 713, StagePreview 294, editor 296,
  native editor 86. StagePreview exercised all difficulties with unlocked
  power-ups, then a lower-level preview; both game and switcher icons matched.
  Native tests ran sequentially. Temporary saves and in-memory preferences
  protected real player data and settings.
- The unchanged Windows batch launcher compiled and started the actual game
  successfully from a byte-identical temporary copy with a source-directory
  junction. A test-only in-memory preferences factory verified seven installed
  icons and clean disposal; launcher exit status was zero. Its generated output
  and save location were temporary, preserving repository `out/` and real saves.
- Windows WIC decoded **all seven ICO frames**, including 256 px, and confirmed
  exact RGBA equality against each PNG. Pillow independently decoded all frames.
- A temporary Windows `.lnk` targeting the batch launcher accepted the ICO;
  reopening it retained the icon path/index. No user's desktop shortcut changed.
- On this Windows desktop at **100% scaling**, native screenshots visually
  confirm the title-bar, running taskbar button and Alt + Tab icon. The PNG
  variants were inspected against both dark and light backgrounds.
- Owned-dialog ownership was checked. Individual native dialog title-bar icon
  display was not visually certified; platform dialog styles control it.
- The standard Taskbar API reports support, but `Taskbar.Feature.ICON_IMAGE`
  reports unsupported here. `JFrame.setIconImages()` already gives the observed
  running taskbar icon, so no platform-specific override was introduced.

Actual Windows display scales of **125%, 150% and 200% were not tested**. Pinned
shortcut/executable grouping and installer behavior were not tested or changed.
The legacy .NET Framework `System.Drawing.Icon` selector falls back to 128 px
when requested at 256 px; Windows WIC correctly decodes the supplied 256 px PNG
frame. This is a selector limitation, not a missing ICO frame.

## Screenshots

![Official icon in the native running window](icon-evidence/running-window.png)

![Official running taskbar icon](icon-evidence/taskbar.png)

![Official icon in Alt + Tab](icon-evidence/alt-tab-javajolt.png)

[Final small/large export review](icon-evidence/icon-review.png) ·
[Framing comparison](icon-evidence/icon-framing-review.png)

## Replacing or tuning the icon

1. Update `art-source/icons/javajoltIcon.aseprite`, retaining its editable source.
2. Run `python -B tools/export_application_icons.py` with Pillow installed for
   development. This regenerates the master, all runtime PNGs and ICO together.
3. Adjust `MASTER_SIDE` in that script if new art needs different padding.
   Keep the original visible pixels intact and inspect the 16/24 px outputs.
4. Recompile and run `ApplicationIconCheck` (or `RUN_TESTS.bat`), then inspect
   the native window and shortcut at the intended Windows display scales.
5. Refresh a shortcut's **Properties > Shortcut > Change Icon** if needed.

`SIZES` in the exporter and `APPLICATION_ICON_SIZES` in `MainWindow` own the
exported/loaded resolution lists. Keep the test list and asset documentation
aligned if those sizes change. Keep icon loading inside
`MainWindow.configureWindowIcon()`; no theme or UI-kit scaling is required.

Suggested commit message: `feat(ui): integrate official JavaJolt application icon`

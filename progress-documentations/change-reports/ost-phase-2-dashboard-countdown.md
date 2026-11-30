# OST Phase 2 Report: Dashboard and Countdown

## 1. Summary

Moved Exit Game into the dashboard's sixth secondary cell and removed the separate bottom row. Jolty now responds to left-click, Space and Enter, then returns to idle using one reusable 1700 ms timer. Countdown base amplitude is 0.75, with existing playback gates and timing preserved. All 14 regression suites and the 40-check native countdown probe passed; Phase 2 stops here for owner review.

## 2. Files

Swing paths are relative to `src/edu/batstateu/javajolt/ui/swing/`.

| Path | Status | Change and reason |
| --- | --- | --- |
| `screen/MainMenuScreen.java` | MODIFIED | Six-cell action grid, bottom alignment, compact fit, local mascot input/lifecycle. |
| `Theme.java` | MODIFIED | Adds only `FONT_BUTTON_COMPACT` for the dashboard's small-size layout. |
| `component/MascotView.java` | MODIFIED | Accessible context so the dashboard can expose Jolty's accessible name. |
| `SoundEffect.java` | MODIFIED | Changes only TIMER_COUNTDOWN base from 1.0f to 0.75f. |
| `assets/sfx/README.txt` | MODIFIED | Exact tuning location, gain math, unchanged warning timing and probe instructions. |
| `tests/DashboardRefinementCheck.java` | NEW | Layout, callbacks, reactions, accessibility, reduced motion, music and exit checks. |
| `tests/CountdownSoundCheck.java` | NEW | Catalog regression and optional real Java Sound gain/gate/timing checks. |
| `tests/SwingNavigationSmokeCheck.java` | MODIFIED | Replaces the old full-width Exit assertion with sixth-cell checks and includes Settings fit. |
| `RUN_TESTS.bat` | MODIFIED | Compiles and runs both new checks with existing isolated preferences. |
| `ost-phase-2-evidence/*.png` beside this report | NEW | Twelve captures: before/after, three sizes, both themes. |
| This report | NEW | Phase results, tuning, screenshots and review gate. |

Asset mapping is unchanged: Jolty uses `characters/mascot/correct.png` for happy and `idle.png` for reset. Countdown still uses `sfx/timer/timer_countdown_3.wav`. No artwork or WAV bytes were changed.

## 3. Ownership and rule check

MainMenuScreen owns cosmetic reaction input and its single non-repeating Swing timer; all input/timer actions run on the EDT. SHOWING_CHANGED stops/resets the reaction when CardLayout hides or removes the dashboard. Other mascot instances receive no reaction bindings. Existing renderer behavior handles reduced motion. SoundEffect owns amplitude tuning; MainWindow still owns navigation, exit and timer orchestration. No gameplay, save schema, music engine/routing, libraries or art changes.

## 4. Existing code touched

Exit remains the original danger button and callback, now after Settings in the same grid. SOUTH anchoring and weighty place the group against the existing 16 px card inset; 8 px button gaps remain. Removed the fixed primary preferred height so compact padding can fit at 900x620. The baseline already clipped dashboard actions at that size, so only this action group receives responsive font/padding and a 4 px header gap. Theme adds a 14 px compact button font without resizing other screens. MascotView gains standard accessibility plumbing without changing sprite/emotion rules. SFX code changes exactly one enum value; the README and batch script document/register validation. The smoke test now checks the sixth-cell Exit instead of the former full-width row.

## 5. Player-visible behavior changes

Exit now occupies the third cell beside Settings. All six secondary actions share dimensions and retain their order and behavior; Explore Lessons remains full width and taller. Jolty has a hand cursor, accessible name, tooltip and Space/Enter bindings. Left-click shows the existing happy sprite/glow, repeated activation restarts the same timer, and hiding/re-entering restores idle. Reduced motion keeps a static happy sprite. No additional sound or player reward is introduced. Countdown plays at 75% base linear amplitude.

## 6. Save compatibility

Player, SaveData, SaveService and application preference schemas are unchanged. Tests use temporary player paths and the Phase 1 in-memory Preferences factory; original preference values are restored. Reaction checks confirm unchanged XP, score and save bytes. Both normal save-and-exit and exit-without-saving were exercised through MainWindow using normal tutorial wiring.

## 7. Balance values introduced or changed

| Value | Location |
| --- | --- |
| Countdown base `0.75f` | `SoundEffect.TIMER_COUNTDOWN`; about -2.50 dB at master 100, amplitude 0.375 at master 50. |
| Happy duration `1700` ms | `MainMenuScreen.MASCOT_REACTION_MILLIS`. |
| Compact button font `14f` | `Theme.FONT_BUTTON_COMPACT`; used only by dashboard fit logic. |
| Card inset / button gaps | Existing Theme.GAP_M (16) / GAP_S (8), preserved. |
| Compact padding | Primary GAP_S; secondary horizontal GAP_S/2, vertical GAP_S/4. Header gap GAP_S/2. |
| Music and gameplay values | Unchanged, including all nine music base gains at 1.0f and countdown lead at 3000 ms. |

## 8. Verification

Temurin 25.0.3 compiled all sources/tests with `--release 21`; an actual JDK 21 runtime remains unavailable. Executed from project root:

```powershell
$phase2Build = Join-Path ([System.IO.Path]::GetTempPath()) 'javajolt-ost-phase2-build'
New-Item -ItemType Directory -Path $phase2Build -Force | Out-Null
$phase2Sources = @(Get-ChildItem src,tests -Recurse -Filter *.java | ForEach-Object FullName)
javac --release 21 -encoding UTF-8 -d $phase2Build $phase2Sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
$phase2Checks = @('ProgressConsistencyCheck','ContentCoverageCheck','edu.batstateu.javajolt.preview.MechanicsCheck','TutorialLogicCheck','JoltSoundRulesCheck','SwingNavigationSmokeCheck','SwingTimerFlowCheck','EnemyArtworkIntegrationCheck','AchievementBadgeIntegrationCheck','SettingsIntegrationCheck','edu.batstateu.javajolt.ui.swing.MusicIntegrationCheck','edu.batstateu.javajolt.ui.swing.MusicNavigationCheck','edu.batstateu.javajolt.ui.swing.DashboardRefinementCheck','CountdownSoundCheck')
foreach ($phase2Check in $phase2Checks) {
    $phase2Log = Join-Path $phase2Build ($phase2Check + '.txt')
    java '-Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory' '-Djavajolt.dashboardCapture=progress-documentations/change-reports/ost-phase-2-evidence' -cp $phase2Build $phase2Check *> $phase2Log
    $phase2Exit = $LASTEXITCODE
    Write-Output "$phase2Check exit=$phase2Exit"
    Get-Content -LiteralPath $phase2Log -Tail 2
    if ($phase2Exit -ne 0) { Get-Content -LiteralPath $phase2Log; throw "Failed: $phase2Check" }
}
java '-Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory' -cp $phase2Build CountdownSoundCheck --probe-audio
if ($LASTEXITCODE -ne 0) { throw 'Countdown probe failed' }
git diff --check
```

| Suite / check | Final result |
| --- | --- |
| ProgressConsistencyCheck | PASS; legacy/save checks retained. |
| ContentCoverageCheck | PASS; 21 combinations, 504 questions. |
| MechanicsCheck | PASS; 491 checks. |
| TutorialLogicCheck | PASS; 755 checks. |
| JoltSoundRulesCheck | PASS; 36 checks. |
| SwingNavigationSmokeCheck | PASS; 61 checks. |
| SwingTimerFlowCheck | PASS; 54 checks. |
| EnemyArtworkIntegrationCheck | PASS; 24 sprites/states. |
| AchievementBadgeIntegrationCheck | PASS; 10 badges, both themes. |
| SettingsIntegrationCheck | PASS; 240 checks. |
| MusicIntegrationCheck | PASS; 197 checks, including original OST hashes. |
| MusicNavigationCheck | PASS; 168 checks. |
| DashboardRefinementCheck | PASS; 255 checks. |
| CountdownSoundCheck | PASS; 10 device-independent checks. |
| CountdownSoundCheck --probe-audio | PASS; 40 checks including native gain/gates, final-three-second start and stop on Time Stop/submission/navigation. |

Required suites: **14 PASS, 0 FAIL, 0 SKIP**, plus the passing native probe. Dashboard music checks use the Phase 1 fake backend; native countdown checks use the Windows mixer and 1% master during playback. Native gain-only checks at 100/50 do not start playback. Layout checks validate text bounds, equal cells, gaps, primary prominence, no overlap and exact bottom inset at 900x620, 1100x720 and 1353x729 in both themes.

Before captures came from baseline 79265ec before runtime edits, using DashboardRefinementCheck --capture-before. Twelve before/after images are retained in `ost-phase-2-evidence/`; representative minimum-size comparison: [before](ost-phase-2-evidence/before-dark-900.png), [after](ost-phase-2-evidence/after-dark-900.png). Larger light-mode comparison: [before](ost-phase-2-evidence/before-light-1353.png), [after](ost-phase-2-evidence/after-light-1353.png).

Logs are in `%TEMP%/javajolt-ost-phase2-build/`. Development checks caught minimum-size clipping and the old smoke-test Exit layout expectation, plus fixture issues (visible portrait selection, tutorial wiring, test-thread timing and asynchronous native line state); these were corrected. RUN_TESTS.bat was updated but not executed because it writes to protected out/; its individual checks ran from temporary output.

## 9. Manual test steps for the owner

1. Open a safe StagePreview profile; inspect all seven actions at minimum, normal and maximized sizes in both themes. Check the bottom inset and each action, including Exit cancel/save/no-save.
2. Left-click Jolty, repeat rapidly, wait for idle, leave/re-enter quickly, and try right-click. Tab to Jolty and test Space/Enter. Repeat with reduced motion; the happy sprite should stay static and return to idle. Listen for unchanged Title continuity and no added SFX.
3. Enter a timed quiz. Listen to the softer countdown over topic music; test submission, Time Stop and leaving during the warning. Toggle countdown/SFX/music independently and vary master volume.

Automated rendering and native line checks passed. Owner judgment of appearance, actual keyboard focus delivery and perceived audio balance remains pending.

## 10. Docs updated

SFX README now identifies the exact 0.75f tuning line, amplitude/master math, unchanged timing, and optional probe. This report records implementation, adaptations, evidence and limitations. Historical reports, briefs and design notes were not rewritten.

## 11. Deviations, assumptions and risks

Used the proposed 1700 ms happy duration and existing happy art, with no added SFX. The minimum-size baseline required the scoped compact action style; Theme and MascotView accessibility edits are small supporting adaptations. Music engine, routing, settings, UiSounds and MainWindow are byte-unchanged from Phase 1. Countdown WAV repository hash remains `9a48502949df483dc5c94181334402fbbcbc7485`. Perceived loudness is not a linear percentage and requires listening approval. Exact JDK 21 execution is still unverified.

## 12. Noticed but intentionally not changed

Preserved the existing gameplay-design-notes edits and both untracked briefs. Existing achievement-card text clipping remains visible in the before/after captures and was not changed. An older MainWindow constructor without a TutorialCoordinator can fail on confirmed exit; normal GameApplication/StagePreview wiring supplies it, and the tests use that wiring. This pre-existing issue, SwingPreview and other architecture deviations remain untouched. No commits, pushes or merges were made.

Suggested commit: `fix(ui): align dashboard actions, add Jolty reaction and soften countdown`.

Stopped after Phase 2 for owner review. No Phase 3 work was started.

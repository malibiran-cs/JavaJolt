# Adaptive Quiz Layout and Code Editor Usability

## 1. Result

Coding questions now use a compact battle/answer layout selected solely by `InputMode.MULTI_LINE`. At the primary 1366 x 768 desktop target, an ordinary coding question provides a **312 px actual editor viewport with all power-ups**, compared with 21 px in the matched baseline fixture. That fits approximately 14 complete code lines at the existing 14-point font. Without power-ups the viewport is 349 px. The 900 x 620 minimum window provides 211 px with all power-ups.

The editor expands naturally at larger sizes. Multiple-choice, identification, feedback and lesson results restore normal screen spacing. The shared portraits, game rules, audio implementation, save formats and application minimum size were not changed.

## 2. Files and ownership

Swing paths below are relative to `src/edu/batstateu/javajolt/ui/swing/`.

| File | Status | Responsibility |
| --- | --- | --- |
| `screen/QuestionScreen.java` | MODIFIED | Applies/restores compact layout, measures wrapped prompts at their actual width, combines the coding heading, places requirements and the existing submit button in an adaptive footer, conditionally displays notices, and preserves safe gutter updates across reused editors. |
| `component/JavaCodeEditor.java` | MODIFIED | Uses constructor rows/columns and current font metrics/insets for preferred viewport dimensions. Document preferred size and scrolling remain independent. |
| `Theme.java` | MODIFIED | Adds coding-only spacing/sizing constants and sets the editor preference to 12 rows, 70 columns. Global spacing, font and portrait constants retain their values. |
| `tests/QuizLayoutCheck.java` | NEW | Decorated-window measurements, screenshots, editor capabilities, notices, transitions, long content and all 21 topic/difficulty combinations in both themes. Includes a baseline capture mode. |
| `tests/QuizStagePreviewCheck.java` | NEW | Exercises the real `StagePreview all --xp=1000` chooser/switcher and a Beginner XP 0 preview using temporary preview saves. |
| `RUN_TESTS.bat` | MODIFIED | Adds both checks to explicit compilation and execution lists. |
| `progress-documentations/change-reports/quiz-layout-evidence/` | NEW | Before/after CSV measurements, 32 matched screen captures and nine real StagePreview captures. |
| This report | NEW | Measurements, validation, limitations and future tuning instructions. |

`Screen`, `MainWindow`, portrait renderers, rounded controls, gameplay/services, question content, soundtrack routing, SFX and settings implementations were not edited. Existing unrelated working-tree changes were retained. No dependencies or build tools were introduced. No commits were made.

## 3. Layout behavior and lifecycle

`showQuestion()` calls `configureQuestionLayout(question.getInputMode() == InputMode.MULTI_LINE)` on every question. The method changes only local borders, layout gaps and power-up button padding. Both `showAnswerResult()` and `showLessonResult()` restore the normal configuration; the next question independently selects its own presentation.

The compact header contains the existing ANSWER label and an accent JAVA CODE EDITOR label on one row. Instructions sit beside the title when there is room. `createAdaptiveRow()` stacks the same components when their combined preferred width exceeds the available width. It does not create new editors, buttons or listeners during resizing.

The editor remains in the expandable CENTER region. Expected output, required concepts and imports are complete, wrapping plain text in the footer beside the original submit button. Very long requirements scroll within an 84 px preferred-height bound, preserving room for code and controls. At narrower widths the footer stacks. The button retains its original styling, listener, enabled state and Ctrl+Enter route.

Empty coding notices are hidden. `showPowerUpNotice()` reveals meaningful messages and revalidates the action row; `showTimeout()` continues through that path. Neither changes the editor, document, caret or selection. New questions clear the notice. Normal question presentation retains its existing feedback line behavior.

Question prompt height uses the styled text UI's preferred vertical span at the actual viewport width, bounded to 64-112 px. Before a real width is available, it uses the compact minimum; viewport resize events request layout again once the width exists. Long prompts retain all their text and scrolling. Paragraph styles and code-snippet formatting are preserved.

Jolt messages retain the existing center slot. If a coding question's status row cannot fit the milestone between its left/right statistics, the milestone moves into a separate row. Countdown changes, including frozen/practice labels, reconsider this placement without rebuilding the screen. Layout is invalidated only when the milestone arrangement or size changes.

## 4. Editor sizing and capabilities

`JavaCodeEditor.getPreferredScrollableViewportSize()` returns:

```text
width  = columns * fontMetrics.charWidth('m') + leftInset + rightInset
height = rows    * fontMetrics.getHeight()   + topInset  + bottomInset
```

The surrounding `JScrollPane` adds its own border, row header and scrollbar space. No fixed editor height or document preferred size is assigned. A short template therefore has a useful viewport preference, while longer code grows beyond it and larger windows provide more space. The checked Windows environment reports a 20 px line height, making 12 rows plus 8 px top/bottom insets a 256 px preferred viewport.

The monospaced 14-point font, syntax highlighting, caret/selection colors, four-space Tab indentation, template, non-wrapping Java, answer extraction and both scroll axes remain. New templates start with the caret at the top. Gutter and editor vertical padding are both 8 px. Gutter listeners capture their own editor instance, so queued updates from an earlier question cannot read a replacement editor. Formatting-only highlight events no longer regenerate line numbers.

## 5. Measurement method

Measurements use question 105, identical player/status/enemy text and both absent/present full power-up rows in both builds. The baseline uses the original three production files from the pre-change Git HEAD, compiled into a separate temporary directory with the same measurement fixture. Production files were never reverted in the working tree.

The native desktop is 1366 x 768 at **1.0 display scale**, with a measured **48 px bottom taskbar**. Primary tests therefore use an outer 1366 x 720 window. Its Swing content is 1350 x 681 after 16 px horizontal and 39 px vertical native decorations. The 1280 x 720 desktop case uses an outer 1280 x 672 window. The application minimum case is a decorated 900 x 620 window.

The physical monitor cannot display a 1920 x 1080 desktop. That case uses an explicitly sized, detached Swing component tree at 1904 x 993, reserving the same taskbar/decorations. It verifies layout growth and renders a standalone screenshot; it is an offscreen simulation, not a physical-monitor test. Smaller desktop cases are decorated windows on the available monitor.

Measurements are taken after multiple EDT/layout passes, using `JScrollPane.getViewport().getExtentSize()`, rather than the editor's preferred size. Visible-line estimates subtract editor top/bottom insets and divide by its font's actual line height. Negative baseline extents indicate an already invalid, collapsed editor allocation at that size, not usable negative space.

## 6. Before and after

Values are pixels, shown as **before -> after**. Dark and light measurements agree.

| Desktop / outer window | Power-ups | Battle height | Answer panel height | Actual editor viewport | Complete visible lines |
| --- | --- | --- | --- | --- | --- |
| 1366 x 768 / 1366 x 720 | None | 260 -> 164 | 333 -> 473 | 74 -> **349** | 2 -> 16 |
| 1366 x 768 / 1366 x 720 | All | 313 -> 201 | 280 -> 436 | 21 -> **312** | 0 -> 14 |
| 1280 x 720 / 1280 x 672 | None | 260 -> 164 | 285 -> 425 | 26 -> 301 | 0 -> 14 |
| 1280 x 720 / 1280 x 672 | All | 313 -> 201 | 232 -> 388 | Invalid (-27) -> 264 | 0 -> 12 |
| 900 x 620 window | None | 260 -> 165 | 233 -> 372 | Invalid (-26) -> 248 | 0 -> 11 |
| 900 x 620 window | All | 313 -> 202 | 180 -> 335 | Invalid (-79) -> **211** | 0 -> 9 |
| 1920 x 1080 simulation | None | 260 -> 164 | 645 -> 785 | 386 -> 661 | 17 -> 32 |
| 1920 x 1080 simulation | All | 313 -> 201 | 592 -> 748 | 333 -> 624 | 15 -> 30 |

CSV field order: theme, outer window, content size, power-up row visible, battle height, answer panel height, viewport height, complete visible lines.

- [Baseline CSV](quiz-layout-evidence/before/measurements.csv)
- [Updated CSV](quiz-layout-evidence/after/measurements.csv)
- Primary dark/full power-ups: [before](quiz-layout-evidence/before/dark-1366-true.png), [after](quiz-layout-evidence/after/dark-1366-true.png)
- Minimum light/full power-ups: [before](quiz-layout-evidence/before/light-900-true.png), [after](quiz-layout-evidence/after/light-900-true.png)
- Larger simulated dark/full power-ups: [before](quiz-layout-evidence/before/dark-1920-true.png), [after](quiz-layout-evidence/after/dark-1920-true.png)

## 7. Final tuning values

All new constants are in `Theme.java`; all sizes are Swing logical pixels.

| Constant | Value | Purpose |
| --- | --- | --- |
| `CODE_QUIZ_PADDING` | 16 | Outer coding screen border. |
| `CODE_BATTLE_ANSWER_GAP` | 12 | Space between battle and answer panel. |
| `CODE_BATTLE_BOTTOM_PADDING` | 4 | Battle bottom inset. |
| `CODE_ANSWER_PADDING` | 12 | Answer panel inset on all sides. |
| `CODE_CONTENT_GAP` | 8 | Answer header/editor/footer/notice gaps and stacked-row spacing. |
| `CODE_EDITOR_PADDING` | 8 | Editor internal inset and matching gutter top/bottom inset. |
| `CODE_PROMPT_MIN_HEIGHT` | 64 | Compact prompt preferred-height lower bound. |
| `CODE_PROMPT_MAX_HEIGHT` | 112 | Compact prompt preferred-height upper bound. |
| `CODE_REQUIREMENTS_MAX_HEIGHT` | 84 | Footer text preferred-height upper bound; excess scrolls. |
| `CODE_FOOTER_TEXT_WIDTH` | 480 | Desired text width when deciding inline versus stacked footer. |
| `CODE_EDITOR_ROWS` | 12 | Requested preferred visible code rows. |
| `CODE_EDITOR_COLUMNS` | 70 | Requested preferred monospaced columns. |

No coding-specific portrait reduction was needed: `Theme.CHARACTER_SIZE` remains 110, using the existing aspect-preserving, nearest-neighbor renderers and animations. Normal layout retains 32 px outer padding, a 24 px battle/answer gap, 16 px battle bottom padding and 24 px answer inset. Coding power-up button padding is locally 8 px vertical / 16 px horizontal in `configureQuestionLayout()`; normal 16 / 24 px padding is restored. Submit button padding is unchanged.

## 8. Verification

Compilation: all source and test files compile with Temurin JDK 25.0.3 using `--release 21`. An actual JDK 21 runtime is not installed. Initial sandboxed compiler attempts reported `Cannot close compiler resources`; the subsequent desktop-authorized compilation succeeded. Builds use the OS temporary directory, never `out/`. Tests use `IsolatedPreferencesFactory` and temporary saves; StagePreview uses its existing `PreviewSandbox`.

Focused results:

- `QuizLayoutCheck`: **713 checks passed**. Includes actual editor dimensions at all four sizes, both themes, power-up row on/off; all 42 topic/difficulty/theme combinations with long real coding questions at minimum size; long synthetic prompts/output/concepts/imports; narrower-than-minimum header/footer layout; control bounds; notice/caret preservation; first-line gutter alignment and updates; syntax highlighting; Tab; horizontal/vertical scrolling; Ctrl+Enter and disabled submission; coding/choice/identification/feedback/results transitions; and document growth independent of viewport preference.
- `QuizStagePreviewCheck`: **135 checks passed** in the successful run. All nine Arrays/Exception Handling/OOP difficulty combinations were reached through the actual launcher, chooser, difficulty switcher and answer/continue callbacks at XP 1000. Real coding viewports were **276-311 px**, with every unlocked power-up visible. Beginner XP 0 also reached a coding question without the power-up row. Advanced preview captures use light mode. The test reads an answer key only to navigate earlier questions; it does not replace submission or evaluation. When a random quiz has no coding question, it abandons before the final submission and retries without settling it.
- Existing regression suites: **15 passed, zero failed**. Together with the two new checks, **all 17 suites passed**.

| Existing suite | Successful result |
| --- | --- |
| `ProgressConsistencyCheck` | All progression/save checks passed. |
| `ContentCoverageCheck` | 21 topic/difficulty pairs, 504 questions. |
| `MechanicsCheck` | 491 passed, zero failed. |
| `TutorialLogicCheck` | 755 checks. |
| `JoltSoundRulesCheck` | 232 checks. |
| `SwingNavigationSmokeCheck` | 61 checks. |
| `SwingTimerFlowCheck` | 54 checks. |
| `EnemyArtworkIntegrationCheck` | All 24 sprites and portrait states. |
| `AchievementBadgeIntegrationCheck` | All 10 badges, both themes, filters and dashboard refresh. |
| `SettingsIntegrationCheck` | 240 checks, including reduced motion. |
| `MusicIntegrationCheck` | 197 checks. |
| `MusicNavigationCheck` | 168 checks. |
| `DashboardRefinementCheck` | 255 checks. |
| `CountdownSoundCheck` | 11 checks. |
| `JingleDuckingCheck` | 32 checks. |

Audio failure-injection cases deliberately emit diagnostics; their final exit status was zero. Native jingle listening was not repeated for this layout-only change.

Reproduction commands, from repository root:

```powershell
$quizBuild = Join-Path ([System.IO.Path]::GetTempPath()) 'javajolt-quiz-layout-build'
New-Item -ItemType Directory -Path $quizBuild -Force | Out-Null
$quizSources = @(rg --files src tests -g '*.java')
javac --release 21 -encoding UTF-8 -d $quizBuild $quizSources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp "$quizBuild;src" QuizLayoutCheck --check progress-documentations/change-reports/quiz-layout-evidence/after
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp "$quizBuild;src" QuizStagePreviewCheck progress-documentations/change-reports/quiz-layout-evidence/preview
```

`RUN_TESTS.bat` includes both checks alongside the existing suites. The executed regression commands use `java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp "$quizBuild;src" <check-class>` and stop on any nonzero exit status. Per-suite output is stored in `$quizBuild/<check-class>.log`.

## 9. Visual review and remaining limits

Before/after captures were visually inspected at the primary size in dark mode and at the minimum size in light mode. They show the combined heading, larger editing region, readable requirements, original orange submit button, full power-up row, intact portraits and normal battle information. Automated StagePreview tests also exercise live idle/correct/hurt presentation through the unchanged UI paths; existing artwork, settings, tutorial and timer suites cover their behavior.

No graphical checks were skipped. Physical 1920 x 1080 hardware, non-1.0 display scaling and subjective long-session typing comfort remain unverified. The larger size is explicitly simulated. There was no separate human keyboard/typing session; Tab and Ctrl+Enter were exercised through Swing actions. Audible soundtrack balance was not re-listened to in this UI task; audio code was untouched and its regression checks are included.

Long requirements intentionally scroll after 84 px; long prompts scroll after their bounded preferred allocation. Very small windows below the declared minimum may reduce editing space further. No impossible fixed 200 px editor minimum is imposed.

## 10. Future adjustments

- Prompt allocation: `Theme.CODE_PROMPT_MIN_HEIGHT` / `CODE_PROMPT_MAX_HEIGHT`, with styled-width measurement in `QuestionScreen.wrappedTextHeight()` and the prompt scroll pane's preferred-size override.
- Portraits: no new tuning point; existing `Theme.CHARACTER_SIZE` remains 110. A future coding-only reduction should remain local to `QuestionScreen`.
- Outer/inner padding and battle separation: `CODE_QUIZ_PADDING`, `CODE_ANSWER_PADDING`, `CODE_BATTLE_BOTTOM_PADDING`, `CODE_BATTLE_ANSWER_GAP`; applied by `configureQuestionLayout()`.
- Preferred editor dimensions: `CODE_EDITOR_ROWS` / `CODE_EDITOR_COLUMNS`; font-based calculation in `JavaCodeEditor.getPreferredScrollableViewportSize()`.
- Editor/gutter inset: `CODE_EDITOR_PADDING` in `createCodeEditor()`.
- Header/footer/notice spacing and wrapping: `CODE_CONTENT_GAP`, `CODE_FOOTER_TEXT_WIDTH`, `CODE_REQUIREMENTS_MAX_HEIGHT`; `createAdaptiveRow()` and `createRequirements()`.
- Coding power-up padding: the local `vertical` / `horizontal` assignments in `configureQuestionLayout()`.

## 11. Suggested commit

```text
fix(ui): improve coding question layout and editor space
```

No automatic commit was performed.

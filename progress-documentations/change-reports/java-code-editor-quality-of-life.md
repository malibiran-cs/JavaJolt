# Java Code Editor Quality-of-Life Improvements

## 1. Result and scope

The existing `JavaCodeEditor` now provides automatic indentation and brace expansion, context-aware delimiter/quote pairing, closing-delimiter skipping, selected-text wrapping, closing-brace alignment, multiline Tab/Shift+Tab, smart Backspace, undo/redo, Ctrl+/ comments, matching delimiters and a subtle current-line background.

The public constructor and existing public methods remain. The previous adaptive quiz layout, 12-row/70-column viewport preference, 14-point monospaced font, editor padding, gutter, scrolling and submit behavior are preserved. No toolbar, permanent panel, code completion, diagnostics, automatic imports, evaluation changes or game-rule changes were introduced.

## 2. Changed and created files

Swing paths below are relative to `src/edu/batstateu/javajolt/ui/swing/`.

| File | Status | Responsibility |
| --- | --- | --- |
| `component/JavaCodeEditor.java` | MODIFIED | Owns local editing actions, compound text history, caret/selection restoration, automatic-pair tracking, coalesced coloring, matching highlights and current-line painting. |
| `component/JavaEditingContext.java` | NEW | Pure lexical snapshot identifying code, comments, ordinary literals, text blocks and structural delimiter matches. It does not validate Java or evaluate answers. |
| `Theme.java` | MODIFIED | Adds current-line and matching-delimiter colors to both palettes. Existing layout constants and font sizes are unchanged. |
| `tests/JavaCodeEditorCheck.java` | NEW | Document/action/caret/selection/history checks on the EDT, including deferred coloring. No GUI window, clipboard, save or audio device required. |
| `tests/JavaCodeEditorGuiCheck.java` | NEW | Robot-driven native keys, clipboard round trip, focus isolation, theme screenshots, line-color pixels, submission/continuation and new-question history checks. |
| `tests/QuizStagePreviewCheck.java` | MODIFIED | Adds Decisions and Loops to the three previously covered topics; exercises Enter, undo and notices in real timed quizzes, verifies the timer continues and the restored template remains drawable, and fails on uncaught Swing exceptions. |
| `RUN_TESTS.bat` | MODIFIED | Compiles/runs both new editor checks alongside the existing checks. |
| `progress-documentations/change-reports/code-editor-evidence/` | NEW | Dark/light native-editor captures and 15 real StagePreview topic/difficulty captures. |
| This report | NEW | Behavior, validation, tuning points and known limits. |

`QuestionScreen` was reviewed but not modified for this task. Its gutter already ignores formatting-only events after the adaptive-layout work. `MainWindow`, `CodeQuestionService`, question banks/templates, timing, HP/XP/score, Jolt/audio, power-up rules, tutorial progression and persistence implementations were not changed. Unrelated working-tree changes were preserved; no commits were made.

## 3. Automatic indentation

`insertIndentedLine()` reads the leading spaces/tabs of the current line before the selection/caret. Ordinary Enter inserts a newline with that indentation. It adds one configured indentation unit when the final non-whitespace character before the caret is a structural `{`, rather than checking particular Java keywords.

When the caret is between an opening brace and its matching closer with only horizontal whitespace between them, Enter replaces that whitespace with two line breaks: an indented body line and a closing line aligned with the opening line. It leaves the existing brace and surrounding source intact. Classes, methods, constructors, loops, conditionals, try/catch/finally, anonymous classes and nested blocks share this structural rule.

Braces inside strings, character literals, comments and text blocks are not structural. Enter inside an ordinary literal or text block falls back to plain newline insertion; comments inherit whitespace without introducing a false block indent. Escaped quotes and multiline comments are recognized by the lexical helper.

`alignClosingBrace()` acts only on a whitespace-only prefix in code. It finds the active structural opening brace, copies that line's indentation and changes only the current prefix. An immediately adjacent matching `}` is reused rather than duplicated. With no valid opening brace it inserts normally.

The default unit is four spaces. `setTabSize()` controls all newly added indentation and the Backspace boundaries; pasted leading tabs remain supported as whitespace.

## 4. Pairing and ordinary typing

`typeCharacter()` supports `()`, `[]`, `{}`, `""` and `''`; angle brackets remain ordinary characters. It considers lexical state, selection, escaping, identifier adjacency and the next character. Empty pairs are inserted at sensible boundaries such as end-of-document, whitespace or closing punctuation. Ambiguous contexts use ordinary insertion.

In code, a selected range can be surrounded without changing its contents, and the interior remains selected. In literal/comment contexts the ordinary replacement behavior remains. A known unmatched existing bracket closer can be reused without claiming that pre-existing character as automatically inserted.

Typing a closer skips an existing character only when the lexical snapshot identifies a matching opening delimiter before it. Quotes additionally respect escaping. Unmatched closers remain insertable. The editor also permits ordinary entry of triple-quoted text blocks; structural editing inside the block is conservative.

Intentional typing uses a **per-instance unnamed Swing keymap** whose default action calls the smart typing action. This is necessary because `JTextPane` dispatches ordinary characters through that keymap. Navigation bindings are inherited. There is no global key listener or global keymap registration. Ctrl/Meta shortcuts retain the ordinary typed-action modifier handling; AltGr character entry is not treated as a plain Ctrl shortcut.

Paste, template loading, direct document changes, `replaceSelection()` calls, undo/redo and syntax coloring do not feed their characters through the pairing action. The submitted answer is still the unmodified result of the existing `getText()` method.

## 5. Tab, Backspace and comments

- With no multiline selection, Tab inserts one unit of spaces, preserving the existing behavior.
- With a multiline selection, Tab inserts a unit on every affected line; Shift+Tab removes up to one unit of leading indentation from the current/selected lines. A selection ending at the beginning of a later line excludes that later line. Selection direction and endpoints are adjusted after edits.
- Backspace within leading whitespace removes back to the preceding indentation boundary, including mixed pasted tabs/spaces. In source or a selection it delegates to Swing's ordinary deletion action.
- Empty-pair deletion requires a pair tracked as automatically inserted in this editor and still identified as matching. It never claims manually provided or pasted pairs as automatic.
- Ctrl+/ toggles leading `//` markers after indentation. An all-commented selection is uncommented; mixed selections comment only the uncommented nonblank lines. An actual leading marker and at most one following space are removed. Occurrences inside a statement or string are not removed. If a relevant line is protected by a multiline comment or text block, the operation conservatively does nothing.

These editing actions never call quiz timers, navigation, saving or evaluation services.

## 6. Undo, redo and syntax coloring

Each editor owns a Swing `UndoManager` with a 500-logical-edit limit. `CaretEdit`, a small `CompoundEdit`, collects all document modifications belonging to one editor action and stores its before/after caret and selection. Pair insertion, brace expansion, selection indentation/unindentation, comment toggles and selection replacement/paste can therefore undo in one step.

The initial template is loaded before history listeners are attached. Every new coding question already constructs a fresh editor, so history cannot cross question boundaries. Notices and resizes do not replace the existing editor or history.

`highlightSyntax()` retains the existing token-coloring approach. A pending flag coalesces repeated insertion/removal notifications into one deferred pass. Coloring runs under a flag that prevents its attribute edits entering history, and formatting-only document changes are excluded as well. Coloring after undo therefore does not consume redo. The coloring pass reads actual document text/offsets; the public submitted-text API is unchanged.

All editor actions and deferred updates operate on the EDT. Document listeners invalidate lexical caches and schedule visual work; they do not perform source modifications from inside a document notification.

## 7. Visual feedback and layout

Matching delimiters use two owned Swing `Highlighter` tags. Their offsets come from the lexical nesting map, which ignores literals/comments. Only those owned tags are replaced on caret/document changes, preserving the normal selection highlighter. Unmatched delimiters simply have no highlight.

The current line is painted by the editor's highlighter behind normal selection and text, without source or attribute edits. A short document fills spare viewport width so the line background spans the available editing area; long code lines still grow wider and scroll without wrapping. No editor height is fixed or reduced.

During compound undo, Swing can synchronously request painting before its text views finish processing document notifications. The current-line painter handles that transient mapping failure by scheduling a deferred redraw, rather than throwing on the EDT. Live preview checks verify both the restored text and valid model-to-view geometry after undo.

| Theme color | Dark | Light |
| --- | --- | --- |
| `CODE_CURRENT_LINE` | `#33373E` | `#DDE3EC` |
| `CODE_MATCHING_BRACKET` | `#5D4A36` | `#FFE0BD` |

The painters read theme colors during painting. They do not rewrite syntax attributes, alter selection colors or create undo entries. A concise tooltip exposes shortcuts without adding layout height.

- [Dark editor capture](code-editor-evidence/editor-dark.png)
- [Light editor capture](code-editor-evidence/editor-light.png)
- [Advanced OOP preview](code-editor-evidence/preview/preview-ADVANCED-OOP.png)

## 8. Keyboard reference

| Input | Behavior |
| --- | --- |
| Enter | Newline with inherited/block indentation; expands an empty brace pair. |
| Tab / Shift+Tab | Insert or remove indentation; applies to selected lines. |
| Backspace | Ordinary deletion, indentation-boundary removal, or a safely tracked empty pair. |
| Opening bracket/quote | Context-aware pair or selected-text wrapper. |
| Matching closer | Skip a valid existing closer; `}` also aligns a whitespace-only line. |
| Ctrl+Z | Undo. |
| Ctrl+Y / Ctrl+Shift+Z | Redo. |
| Ctrl+/ | Toggle leading single-line comments. |
| Ctrl+A/C/X/V | Existing select/copy/cut/paste behavior. |
| Ctrl+Enter | Existing quiz submission/continuation. |
| Arrows, Home/End, Page Up/Down, selection navigation | Existing Swing bindings. |

Ctrl+Enter has no editor action consuming it; it reaches the quiz's existing `WHEN_IN_FOCUSED_WINDOW` binding. Plain Enter only edits source. Native keyboard checks exercise both routes.

## 9. Verification

Complete source/test compilation succeeded with Temurin JDK 25.0.3 and `--release 21`. An actual JDK 21 runtime is not installed. Full regression logs use `$env:TEMP\javajolt-editor-build`; the final complete compilation and focused editor/native checks also use `$env:TEMP\javajolt-editor-final-build`. Neither uses `out/` or real `saves/`. All application preference tests use `IsolatedPreferencesFactory`.

| Focused check | Result |
| --- | --- |
| `JavaCodeEditorCheck` | **296 passed**: indentation, empty-pair expansion, nested blocks, matching closers/alignment, literal/comment/text-block handling, escaped quotes, selected wrappers, indent/unindent selections and boundaries, Backspace, comments, compound history, coloring/redo, exact insertion, isolated templates, sizes and matching-highlight offsets. Includes confirmation that skipping an already aligned closing brace creates no undo entry. |
| `JavaCodeEditorGuiCheck` | **86 passed**, including native Robot keys in both themes, clipboard preservation/round trip, immediate native pair insertion, skipping/deletion, indentation, comment toggles, both redo bindings, undo after notices/resizing, current-line pixel checks, matching highlights and actual Ctrl+Enter submission/continuation. |
| `QuizStagePreviewCheck` | **293 passed** in the final strict run: Decisions, Loops, Arrays, Exception Handling and OOP at all three difficulties with XP 1000; Beginner XP 0; real timer decrement while editing; notices preserve history; undo restores a drawable template. It fails on any uncaught Swing exception. |
| Existing regression set | **All 19 suites passed, zero failed**, including the focused/native checks above and the existing suites listed below. |

| Existing check | Successful result |
| --- | --- |
| `QuizLayoutCheck` | 713 checks; all previous viewport targets retained. |
| `ProgressConsistencyCheck` | All progression/save checks. |
| `ContentCoverageCheck` | 21 topic/difficulty pairs, 504 questions. |
| `MechanicsCheck` | 491 checks. |
| `TutorialLogicCheck` | 755 checks. |
| `JoltSoundRulesCheck` | 232 checks. |
| `SwingNavigationSmokeCheck` | 61 checks. |
| `SwingTimerFlowCheck` | 54 checks. |
| `EnemyArtworkIntegrationCheck` | All 24 sprites and portrait states. |
| `AchievementBadgeIntegrationCheck` | All 10 badges, both themes, filters and dashboard. |
| `SettingsIntegrationCheck` | 240 checks. |
| `MusicIntegrationCheck` | 197 checks. |
| `MusicNavigationCheck` | 168 checks. |
| `DashboardRefinementCheck` | 255 checks. |
| `CountdownSoundCheck` | 11 checks. |
| `JingleDuckingCheck` | 32 checks. |

Expected failure-injection diagnostics from audio checks are distinct from uncaught exceptions; all final commands returned exit status zero. No graphical checks were skipped.

Native tests temporarily use the system clipboard and restore it in `finally`. They confirm native focus remains inside the test window before sending keys. Screenshots in both themes were visually inspected; this was automated native-key testing, not a separate human typing session. StagePreview saves remain in its existing temporary sandbox.

Representative mechanics cover classes/methods, conditionals, nested blocks/loops, exception blocks, comments, quoted braces, escaped quotes and text blocks. There is no real-time compilation or answer assistance in these checks' player-facing editor. Existing gameplay and timer checks remain responsible for submission/evaluation and tutorial behavior.

Reproduction from the project root:

```powershell
$editorBuild = Join-Path ([System.IO.Path]::GetTempPath()) 'javajolt-editor-final-build'
New-Item -ItemType Directory -Path $editorBuild -Force | Out-Null
$editorSources = @(rg --files src tests -g '*.java')
javac --release 21 -encoding UTF-8 -d $editorBuild $editorSources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp "$editorBuild;src" JavaCodeEditorCheck
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp "$editorBuild;src" JavaCodeEditorGuiCheck progress-documentations/change-reports/code-editor-evidence
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp "$editorBuild;src" QuizStagePreviewCheck progress-documentations/change-reports/code-editor-evidence/preview
```

`RUN_TESTS.bat` registers the two new checks. Existing regressions use the same isolated `java` command with their normal class names and stop on nonzero exit status. The final run also rejects unexpected uncaught-thread exception output, rather than trusting a success banner alone.

## 10. Known limits

- The lexical helper is intentionally not a full Java parser. It does not implement Unicode-escape preprocessing or validate incomplete/invalid programs. Unsupported/ambiguous contexts receive ordinary editing behavior where identified; unmatched delimiters receive no diagnostic.
- Comment toggling is deliberately conservative across multiline comments/text blocks, even if that means no toggle for a mixed selection containing one of those lines.
- Undo/redo clears automatic-pair provenance. Restored or pasted empty pairs therefore use ordinary Backspace unless a fresh automatically inserted pair is safely tracked. Structural closer skipping and matching highlights still work. This avoids deleting pre-existing source based on uncertain ownership.
- Ordinary typing is stored per keystroke; it is not grouped into words or typing-time intervals. Logical automatic operations remain compound edits. History is bounded at 500 entries and is never saved.
- There was no independent human long-session typing assessment or additional display-scaling/keyboard-layout survey. Native US-layout key entry, programmatic character actions, both themes, larger answers/scrolling, and real timed preview sessions were exercised.

## 11. Future tuning

| Concern | Exact owner / adjustment |
| --- | --- |
| Indentation size | `JavaCodeEditor.tabSize` default and public `setTabSize()`. `QuestionScreen` retains its existing `setTabSize(4)` call. |
| Automatic pair catalog | `JavaEditingContext.closingFor()`; insertion/skip policy in `JavaCodeEditor.typeCharacter()`. |
| Enter/block indentation | `insertIndentedLine()` and `alignClosingBrace()`. |
| Tab/unindent/Backspace | `indentLines()`, `indentColumns()`, `smartBackspace()`. |
| Comment policy | `toggleComments()` and `JavaEditingContext.protectsCommentToggle()`. |
| Undo capacity and grouping | `UNDO_HISTORY_LIMIT`, `edit()`, `CaretEdit`, `replay()` and the constructor's history listener. |
| Current-line color | `Theme.CODE_CURRENT_LINE` in both palette methods; `EditorHighlighter.paint()`. |
| Matching-delimiter color | `Theme.CODE_MATCHING_BRACKET`; `refreshBracketHighlight()`. |
| Keyboard shortcuts | `installEditingKeys()` and `bind()`. |
| Syntax coalescing | `scheduleHighlight()`, the `highlightPending`/`coloring` flags. |
| Viewport/layout | Existing `Theme.CODE_EDITOR_ROWS`, `CODE_EDITOR_COLUMNS`, `getPreferredScrollableViewportSize()` and the previous adaptive-layout report. |

## 12. Suggested commit

```text
feat(ui): enhance Java code editor with smart editing features
```

No automatic commit was performed.

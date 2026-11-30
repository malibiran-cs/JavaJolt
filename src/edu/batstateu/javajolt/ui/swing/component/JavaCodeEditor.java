
package edu.batstateu.javajolt.ui.swing.component;

import edu.batstateu.javajolt.ui.swing.Theme;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Insets;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Element;
import javax.swing.text.Position;
import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoManager;

public class JavaCodeEditor extends JTextPane {

    private static final int UNDO_HISTORY_LIMIT = 500;

    private static final Pattern TOKENS = Pattern.compile(
            "(?<comment>//[^\\n]*|/\\*[\\s\\S]*?\\*/)"
            + "|(?<string>\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*')"
            + "|(?<keyword>\\b(?:abstract|assert|boolean|break|byte|case|catch|"
            + "char|class|continue|default|do|double|else|enum|extends|final|"
            + "finally|float|for|if|implements|import|instanceof|int|interface|"
            + "long|new|package|private|protected|public|return|short|static|"
            + "super|switch|this|throw|throws|try|void|while|true|false|null)\\b)"
            + "|(?<number>\\b\\d+(?:\\.\\d+)?\\b)"
    );

    private final SimpleAttributeSet normal =
            color(Theme.TEXT);

    private final SimpleAttributeSet keyword =
            color(Theme.ACCENT);

    private final SimpleAttributeSet string =
            color(new Color(0xA5D6A7));

    private final SimpleAttributeSet comment =
            color(Theme.TEXT_MUTED);

    private final SimpleAttributeSet number =
            color(new Color(0x89B4FA));

    private boolean lineWrap = false;
    private int tabSize = 4;
    private final int visibleRows;
    private final int visibleColumns;
    private final UndoManager history = new UndoManager();
    private final List<AutomaticPair> automaticPairs = new ArrayList<>();
    private final List<Object> bracketHighlights = new ArrayList<>();
    private CaretEdit currentEdit;
    private boolean coloring;
    private boolean replaying;
    private boolean highlightPending;
    private boolean bracketPending;
    private JavaEditingContext context;
    private Action ordinaryTyping;
    private Action ordinaryBackspace;

    public JavaCodeEditor(
            String text,
            int rows,
            int columns) {

        if (rows < 1 || columns < 1) {
            throw new IllegalArgumentException("Editor rows and columns must be positive");
        }
        visibleRows = rows;
        visibleColumns = columns;
        history.setLimit(UNDO_HISTORY_LIMIT);

        setFont(Theme.FONT_CODE);
        setBackground(Theme.INSET);
        setForeground(Theme.TEXT);
        setCaretColor(Theme.ACCENT);

        setText(text);
        installEditingKeys();
        setHighlighter(new EditorHighlighter());
        addCaretListener(event -> scheduleBracketHighlight());
        setToolTipText("Enter: auto-indent | Tab / Shift+Tab: indent | Ctrl+/: comment | Ctrl+Z / Y: undo / redo");

        getDocument().addUndoableEditListener(event -> {
            if (coloring || replaying) return;
            if (event.getEdit() instanceof DocumentEvent change && change.getType() == DocumentEvent.EventType.CHANGE) return;
            if (currentEdit != null) currentEdit.addEdit(event.getEdit());
            else history.addEdit(event.getEdit());
        });

        getDocument().addDocumentListener(
                new DocumentListener() {

                    @Override
                    public void insertUpdate(DocumentEvent e) {
                        textChanged();
                    }

                    @Override
                    public void removeUpdate(DocumentEvent e) {
                        textChanged();
                    }

                    @Override
                    public void changedUpdate(DocumentEvent e) {
                        // Ignore formatting-only changes.
                    }
                }
        );

        scheduleHighlight();
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        FontMetrics metrics = getFontMetrics(getFont());
        Insets padding = getInsets();
        // The scroll pane adds its own border, gutter and scrollbars.
        return new Dimension(visibleColumns * metrics.charWidth('m') + padding.left + padding.right,
                visibleRows * metrics.getHeight() + padding.top + padding.bottom);
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension size = super.getPreferredSize();
        // Fill spare horizontal space without wrapping long source lines.
        if (!lineWrap && getParent() instanceof javax.swing.JViewport viewport) {
            size.width = Math.max(size.width, viewport.getExtentSize().width);
        }
        return size;
    }

    private static SimpleAttributeSet color(Color value) {
        SimpleAttributeSet style = new SimpleAttributeSet();

        StyleConstants.setForeground(style, value);

        return style;
    }

    private void scheduleHighlight() {
        if (highlightPending) return;
        highlightPending = true;
        SwingUtilities.invokeLater(() -> {
            highlightPending = false;
            coloring = true;
            try {
                highlightSyntax();
            } finally {
                coloring = false;
            }
        });
    }

    private void highlightSyntax() {

        StyledDocument document = getStyledDocument();
        String source = sourceText();

        if (source.isEmpty()) {
            return;
        }

        // Reset text to default styling
        document.setCharacterAttributes(
                0,
                source.length(),
                normal,
                true
        );

        Matcher matcher = TOKENS.matcher(source);

        while (matcher.find()) {

            SimpleAttributeSet style;

            if (matcher.group("comment") != null) {
                style = comment;

            } else if (matcher.group("string") != null) {
                style = string;

            } else if (matcher.group("keyword") != null) {
                style = keyword;

            } else {
                style = number;
            }

            document.setCharacterAttributes(
                    matcher.start(),
                    matcher.end() - matcher.start(),
                    style,
                    false
            );
        }
    }

    // Keep compatibility with QuestionScreen
    public int getLineCount() {
        return getDocument()
                .getDefaultRootElement()
                .getElementCount();
    }

    public void setLineWrap(boolean wrap) {
        lineWrap = wrap;
        revalidate();
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return lineWrap
                && super.getScrollableTracksViewportWidth();
    }

    public void setTabSize(int size) {
        tabSize = Math.max(1, size);
    }

    private void installEditingKeys() {
        ordinaryTyping = getActionMap().get(DefaultEditorKit.defaultKeyTypedAction);
        ordinaryBackspace = getActionMap().get(DefaultEditorKit.deletePrevCharAction);
        Action smartTyping = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                String text = event.getActionCommand();
                if (!isEditable() || !isEnabled()) return;
                int modifiers = event.getModifiers();
                boolean shortcut = ((modifiers & ActionEvent.CTRL_MASK) != 0 && (modifiers & ActionEvent.ALT_MASK) == 0)
                        || (modifiers & ActionEvent.META_MASK) != 0;
                if (shortcut || text == null || text.length() != 1 || Character.isISOControl(text.charAt(0))) {
                    ordinaryTyping.actionPerformed(event);
                } else {
                    edit(() -> typeCharacter(text.charAt(0)));
                }
            }
        };
        getActionMap().put(DefaultEditorKit.defaultKeyTypedAction, smartTyping);
        // JTextPane dispatches ordinary typed characters through its keymap's default action.
        // An unnamed child keymap keeps this behavior local to this editor instance.
        javax.swing.text.Keymap typing = javax.swing.text.JTextComponent.addKeymap(null, getKeymap());
        typing.setDefaultAction(smartTyping);
        setKeymap(typing);
        bind(KeyEvent.VK_ENTER, 0, DefaultEditorKit.insertBreakAction, this::insertIndentedLine);
        bind(KeyEvent.VK_TAB, 0, "indent-code", () -> indentLines(false));
        bind(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK, "unindent-code", () -> indentLines(true));
        bind(KeyEvent.VK_BACK_SPACE, 0, DefaultEditorKit.deletePrevCharAction, this::smartBackspace);
        bind(KeyEvent.VK_SLASH, InputEvent.CTRL_DOWN_MASK, "toggle-code-comment", this::toggleComments);
        bind(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK, "undo-code", () -> replay(false));
        bind(KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK, "redo-code", () -> replay(true));
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_Z,
                InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK), "redo-code");
        // Let the owning quiz's WHEN_IN_FOCUSED_WINDOW binding handle Ctrl+Enter.
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), "quiz-shortcut");
    }

    private void bind(int key, int modifiers, String name, Runnable operation) {
        getInputMap().put(KeyStroke.getKeyStroke(key, modifiers), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (isEditable() && isEnabled()) edit(operation);
            }
        });
    }

    private void typeCharacter(char value) {
        String source = sourceText();
        int start = getSelectionStart();
        int end = getSelectionEnd();
        JavaEditingContext lexical = editingContext();
        boolean code = lexical.stateAt(start) == JavaEditingContext.State.CODE;
        if (start == end && value == '}' && code && alignClosingBrace(source, start, lexical)) return;
        if (start == end && start < source.length() && source.charAt(start) == value
                && lexical.matching(start) >= 0 && lexical.matching(start) < start) {
            if (code || ((value == '"' || value == '\'') && !lexical.isEscaped(start))) {
                setCaretPosition(start + 1);
                return;
            }
        }
        char closing = JavaEditingContext.closingFor(value);
        if (closing == 0 || !code || lexical.isEscaped(start)) {
            replaceSelection(Character.toString(value));
            return;
        }
        if (start != end) {
            replaceSelection(value + source.substring(start, end) + closing);
            select(start + 1, end + 1);
            rememberPair(start, end + 1);
            return;
        }
        boolean quote = value == '"' || value == '\'';
        char next = start < source.length() ? source.charAt(start) : 0;
        boolean boundary = next == 0 || Character.isWhitespace(next) || ")]},;".indexOf(next) >= 0;
        boolean identifierBefore = start > 0 && Character.isJavaIdentifierPart(source.charAt(start - 1));
        boolean textBlockStart = value == '"' && start >= 2 && source.startsWith("\"\"", start - 2);
        if (!boundary || (quote && identifierBefore) || textBlockStart) {
            replaceSelection(Character.toString(value));
        } else if (!quote && next == closing && lexical.matching(start) < 0) {
            // Reuse an unmatched existing closer, but never claim it as automatically inserted.
            replaceSelection(Character.toString(value));
        } else {
            replaceSelection("" + value + closing);
            setCaretPosition(start + 1);
            rememberPair(start, start + 1);
        }
    }

    private void insertIndentedLine() {
        String source = sourceText();
        int start = getSelectionStart();
        int lineStart = lineStart(start);
        JavaEditingContext lexical = editingContext();
        JavaEditingContext.State state = lexical.stateAt(start);
        if (state == JavaEditingContext.State.TEXT_BLOCK || state == JavaEditingContext.State.STRING
                || state == JavaEditingContext.State.CHARACTER) {
            replaceSelection("\n");
            return;
        }
        String prefix = source.substring(lineStart, start);
        String indentation = leadingIndent(prefix);
        int opening = start - 1;
        while (opening >= lineStart && JavaEditingContext.isIndent(source.charAt(opening))) opening--;
        boolean block = opening >= lineStart && source.charAt(opening) == '{' && lexical.isCode(opening)
                && state == JavaEditingContext.State.CODE;
        String inner = indentation + (block ? " ".repeat(tabSize) : "");
        int closing = start;
        while (closing < source.length() && JavaEditingContext.isIndent(source.charAt(closing))) closing++;
        if (block && getSelectionStart() == getSelectionEnd() && closing < source.length()
                && source.charAt(closing) == '}' && lexical.matching(opening) == closing) {
            replaceRange(start, closing - start, "\n" + inner + "\n" + indentation);
            setCaretPosition(start + 1 + inner.length());
        } else {
            replaceSelection("\n" + inner);
        }
    }

    private boolean alignClosingBrace(String source, int caret, JavaEditingContext lexical) {
        int line = lineStart(caret);
        if (!leadingIndent(source.substring(line, caret)).equals(source.substring(line, caret))) return false;
        int opening = lexical.openingBraceBefore(caret);
        if (opening < 0) return false;
        String indentation = leadingIndent(source.substring(lineStart(opening), opening));
        boolean existing = caret < source.length() && source.charAt(caret) == '}' && lexical.matching(caret) == opening;
        String replacement = indentation + (existing ? "" : "}");
        if (!source.substring(line, caret).equals(replacement)) replaceRange(line, caret - line, replacement);
        setCaretPosition(line + indentation.length() + 1);
        return true;
    }

    private void indentLines(boolean remove) {
        if (!remove && !hasMultilineSelection()) {
            replaceSelection(" ".repeat(tabSize));
            return;
        }
        String source = sourceText();
        int[] lines = selectedLines();
        int dot = getCaret().getDot();
        int mark = getCaret().getMark();
        int selectedStart = getSelectionStart();
        Element root = getDocument().getDefaultRootElement();
        for (int index = lines[1]; index >= lines[0]; index--) {
            int start = root.getElement(index).getStartOffset();
            int length = 0;
            String added = remove ? "" : " ".repeat(tabSize);
            if (remove) {
                int columns = 0;
                while (start + length < source.length() && JavaEditingContext.isIndent(source.charAt(start + length))
                        && columns < tabSize) {
                    columns += source.charAt(start + length) == '\t' ? tabSize - columns % tabSize : 1;
                    length++;
                }
            }
            replaceRange(start, length, added);
            dot = shifted(dot, start, length, added.length(), selectedStart);
            mark = shifted(mark, start, length, added.length(), selectedStart);
        }
        restoreCaret(dot, mark);
    }

    private void smartBackspace() {
        String source = sourceText();
        int caret = getCaretPosition();
        if (getSelectionStart() == getSelectionEnd() && caret > 0) {
            for (AutomaticPair pair : List.copyOf(automaticPairs)) {
                if (pair.opening().getOffset() == caret - 1 && pair.closing().getOffset() == caret && validPair(pair, source)) {
                    replaceRange(caret - 1, 2, "");
                    automaticPairs.remove(pair);
                    setCaretPosition(caret - 1);
                    return;
                }
            }
            int start = lineStart(caret);
            String prefix = source.substring(start, caret);
            if (!prefix.isEmpty() && leadingIndent(prefix).equals(prefix)) {
                int column = indentColumns(prefix);
                int target = (column - 1) / tabSize * tabSize;
                int keep = prefix.length();
                while (keep > 0 && indentColumns(prefix.substring(0, keep)) > target) keep--;
                replaceRange(start + keep, caret - start - keep, "");
                setCaretPosition(start + keep);
                return;
            }
        }
        ordinaryBackspace.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "Backspace"));
    }

    private void toggleComments() {
        String source = sourceText();
        JavaEditingContext lexical = editingContext();
        int[] lines = selectedLines();
        Element root = getDocument().getDefaultRootElement();
        boolean allCommented = true;
        for (int index = lines[0]; index <= lines[1]; index++) {
            int start = root.getElement(index).getStartOffset();
            int end = Math.min(source.length(), root.getElement(index).getEndOffset() - 1);
            if (lexical.protectsCommentToggle(start, end)) return;
            String line = source.substring(start, end);
            if (!line.isBlank() && !line.substring(leadingIndent(line).length()).startsWith("//")) allCommented = false;
        }
        int dot = getCaret().getDot();
        int mark = getCaret().getMark();
        int selectedStart = getSelectionStart();
        for (int index = lines[1]; index >= lines[0]; index--) {
            int start = root.getElement(index).getStartOffset();
            int end = Math.min(source.length(), root.getElement(index).getEndOffset() - 1);
            String line = source.substring(start, end);
            if (line.isBlank()) continue;
            int offset = start + leadingIndent(line).length();
            boolean commented = source.startsWith("//", offset);
            if (!allCommented && commented) continue;
            int removed = allCommented ? 2 : 0;
            if (allCommented && offset + removed < end && source.charAt(offset + removed) == ' ') removed++;
            String added = allCommented ? "" : "// ";
            replaceRange(offset, removed, added);
            dot = shifted(dot, offset, removed, added.length(), selectedStart);
            mark = shifted(mark, offset, removed, added.length(), selectedStart);
        }
        restoreCaret(dot, mark);
    }

    private String leadingIndent(String line) {
        int length = 0;
        while (length < line.length() && JavaEditingContext.isIndent(line.charAt(length))) length++;
        return line.substring(0, length);
    }

    private int indentColumns(String indentation) {
        int column = 0;
        for (int index = 0; index < indentation.length(); index++) {
            column += indentation.charAt(index) == '\t' ? tabSize - column % tabSize : 1;
        }
        return column;
    }

    private int lineStart(int offset) {
        Element root = getDocument().getDefaultRootElement();
        return root.getElement(root.getElementIndex(offset)).getStartOffset();
    }

    private int[] selectedLines() {
        Element root = getDocument().getDefaultRootElement();
        int start = getSelectionStart();
        int end = getSelectionEnd();
        return new int[]{root.getElementIndex(start), root.getElementIndex(end > start ? end - 1 : start)};
    }

    private boolean hasMultilineSelection() {
        int[] lines = selectedLines();
        return getSelectionStart() != getSelectionEnd() && (lines[0] != lines[1]
                || sourceText().substring(getSelectionStart(), getSelectionEnd()).contains("\n"));
    }

    private int shifted(int offset, int start, int removed, int added, int selectionStart) {
        if (offset < start || (removed == 0 && offset == start && offset == selectionStart)) return offset;
        if (offset >= start + removed) return offset + added - removed;
        return start + added;
    }

    private void replaceRange(int start, int removed, String text) {
        try {
            if (removed > 0) getDocument().remove(start, removed);
            if (!text.isEmpty()) getDocument().insertString(start, text, null);
        } catch (BadLocationException e) {
            throw new IllegalStateException("Unable to edit Java source", e);
        }
    }

    @Override
    public void replaceSelection(String text) {
        if (history == null || currentEdit != null || replaying) super.replaceSelection(text);
        else edit(() -> super.replaceSelection(text));
    }

    private void edit(Runnable operation) {
        if (currentEdit != null) {
            operation.run();
            return;
        }
        CaretEdit group = new CaretEdit();
        currentEdit = group;
        try {
            operation.run();
        } finally {
            currentEdit = null;
            group.finish();
            if (group.changed) history.addEdit(group);
        }
    }

    private void replay(boolean redo) {
        // Replayed edits never enter the current key action's empty history group.
        replaying = true;
        try {
            if (redo && history.canRedo()) history.redo();
            else if (!redo && history.canUndo()) history.undo();
            automaticPairs.clear();
        } finally {
            replaying = false;
        }
    }

    private void restoreCaret(int dot, int mark) {
        int length = getDocument().getLength();
        setCaretPosition(Math.max(0, Math.min(mark, length)));
        moveCaretPosition(Math.max(0, Math.min(dot, length)));
    }

    private String sourceText() {
        try {
            return getDocument().getText(0, getDocument().getLength());
        } catch (BadLocationException e) {
            throw new IllegalStateException("Unable to read Java source", e);
        }
    }

    private JavaEditingContext editingContext() {
        if (context == null) context = JavaEditingContext.of(sourceText());
        return context;
    }

    private void rememberPair(int opening, int closing) {
        try {
            automaticPairs.add(new AutomaticPair(getDocument().createPosition(opening), getDocument().createPosition(closing)));
        } catch (BadLocationException e) {
            throw new IllegalStateException("Unable to track inserted pair", e);
        }
    }

    private boolean validPair(AutomaticPair pair, String source) {
        int opening = pair.opening().getOffset();
        int closing = pair.closing().getOffset();
        return opening >= 0 && closing > opening && closing < source.length()
                && JavaEditingContext.closingFor(source.charAt(opening)) == source.charAt(closing)
                && editingContext().matching(opening) == closing;
    }

    private void textChanged() {
        context = null;
        scheduleHighlight();
        scheduleBracketHighlight();
    }

    private void scheduleBracketHighlight() {
        if (bracketPending) return;
        bracketPending = true;
        SwingUtilities.invokeLater(() -> {
            bracketPending = false;
            refreshBracketHighlight();
            repaint();
        });
    }

    private void refreshBracketHighlight() {
        for (Object tag : bracketHighlights) getHighlighter().removeHighlight(tag);
        bracketHighlights.clear();
        String source = sourceText();
        JavaEditingContext lexical = editingContext();
        int caret = getCaretPosition();
        int beside = caret < source.length() && lexical.isCode(caret) && "()[]{}".indexOf(source.charAt(caret)) >= 0
                ? caret : caret - 1;
        if (beside < 0 || !lexical.isCode(beside) || lexical.matching(beside) < 0) return;
        DefaultHighlighter.DefaultHighlightPainter painter = new DefaultHighlighter.DefaultHighlightPainter(null) {
            @Override
            public Color getColor() { return Theme.CODE_MATCHING_BRACKET; }
        };
        try {
            bracketHighlights.add(getHighlighter().addHighlight(beside, beside + 1, painter));
            int matching = lexical.matching(beside);
            bracketHighlights.add(getHighlighter().addHighlight(matching, matching + 1, painter));
        } catch (BadLocationException e) {
            throw new IllegalStateException("Unable to highlight matching delimiters", e);
        }
    }

    private record AutomaticPair(Position opening, Position closing) {}

    private final class CaretEdit extends CompoundEdit {
        private final int beforeDot = getCaret().getDot();
        private final int beforeMark = getCaret().getMark();
        private int afterDot;
        private int afterMark;
        private boolean changed;

        @Override
        public boolean addEdit(javax.swing.undo.UndoableEdit edit) {
            changed = true;
            return super.addEdit(edit);
        }

        private void finish() {
            afterDot = getCaret().getDot();
            afterMark = getCaret().getMark();
            end();
        }

        @Override
        public void undo() {
            super.undo();
            restoreCaret(beforeDot, beforeMark);
        }

        @Override
        public void redo() {
            super.redo();
            restoreCaret(afterDot, afterMark);
        }
    }

    private final class EditorHighlighter extends DefaultHighlighter {
        @Override
        public void paint(Graphics graphics) {
            try {
                java.awt.geom.Rectangle2D line = modelToView2D(Math.min(getCaretPosition(), getDocument().getLength()));
                if (line != null) {
                    Rectangle visible = getVisibleRect();
                    graphics.setColor(Theme.CODE_CURRENT_LINE);
                    graphics.fillRect(visible.x, (int) line.getY(), visible.width, (int) line.getHeight());
                }
            } catch (BadLocationException e) {
                // Compound undo can repaint before Swing's text view has caught up.
                // Retry after the document/view notifications finish; never alter source here.
                scheduleBracketHighlight();
            }
            super.paint(graphics);
        }
    }
}

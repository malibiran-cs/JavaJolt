import edu.batstateu.javajolt.ui.swing.Theme;
import edu.batstateu.javajolt.ui.swing.component.JavaCodeEditor;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.Action;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.Highlighter;
import javax.swing.text.StyleConstants;

/** Actual Swing actions/documents/caret/history. No window, save, device or clipboard required. */
public class JavaCodeEditorCheck {
    private static JavaCodeEditor editor;
    private static int checks;

    public static void main(String[] args) throws Exception {
        indentation();
        pairs();
        selections();
        backspace();
        comments();
        history();
        matchingHighlights();
        System.out.println("ALL JAVA CODE EDITOR CHECKS PASSED (" + checks + ")");
    }

    private static void indentation() throws Exception {
        enter("¦", "\n¦");
        enter("        int score = 72;¦", "        int score = 72;\n        ¦");
        enter("    if (x > 5) {¦", "    if (x > 5) {\n        ¦");
        enter("    while (true) {  ¦", "    while (true) {  \n        ¦");
        enter("    if (x) {¦}", "    if (x) {\n        ¦\n    }");
        enter("    if (x) {¦   }; next();", "    if (x) {\n        ¦\n    }; next();");
        enter("class Code {\n    void run() {\n        if (x) {¦}\n    }\n}",
                "class Code {\n    void run() {\n        if (x) {\n            ¦\n        }\n    }\n}");
        for (String line : new String[]{"    System.out.println(\"{\");", "    char symbol = '{';",
                "    // This is not a block: {", "    /* block {", "    String s = \"escaped \\\" {\";"}) {
            enter(line + "¦", line + "\n    ¦");
        }
        enter("String s = \"text¦more\";", "String s = \"text\n¦more\";");
        enter("String s = \"\"\"\n  {¦\n\"\"\";", "String s = \"\"\"\n  {\n¦\n\"\"\";");
        at("  if (ok) {¦}");
        onEdt(() -> editor.setTabSize(2));
        key(KeyEvent.VK_ENTER, 0);
        expect("  if (ok) {\n    ¦\n  }");
        at("    if (x) {\n        code();\n        ¦");
        type('}');
        expect("    if (x) {\n        code();\n    }¦");
        at("class Code {\n    // {\n    String s = \"}\";\n        ¦");
        type('}');
        expect("class Code {\n    // {\n    String s = \"}\";\n}¦");
        at("    if (x) {\n        ¦}");
        type('}');
        expect("    if (x) {\n    }¦");
        at("        ¦");
        type('}');
        expect("        }¦");
        at("    if (x) {\n    ¦}");
        type('}');
        undo();
        expect("    if (x) {\n    }¦");
    }

    private static void pairs() throws Exception {
        char[][] pairs = {{'(', ')'}, {'[', ']'}, {'{', '}'}, {'"', '"'}, {'\'', '\''}};
        for (char[] pair : pairs) {
            at("¦");
            type(pair[0]);
            expect("" + pair[0] + '¦' + pair[1]);
            type(pair[1]);
            expect("" + pair[0] + pair[1] + '¦');
            undo();
            expect("¦");
            redo();
            expect("" + pair[0] + '¦' + pair[1]);
        }
        at("System.out.println(\"Hello\"¦)");
        type(')');
        expect("System.out.println(\"Hello\")¦");
        at("¦)"); type(')'); expect(")¦)");
        at("¦)"); type('('); expect("(¦)");
        at("¦name"); type('('); expect("(¦name");
        at("¦"); type('<'); expect("<¦");
        at("\"inside ¦\""); type('{'); expect("\"inside {¦\"");
        at("// comment ¦"); type('('); expect("// comment (¦");
        at("/* comment\n ¦ */"); type('"'); expect("/* comment\n \"¦ */");
        at("\"a\\¦\""); type('"'); expect("\"a\\\"¦\"");
        at("String text = \"\"\"\n ¦\n\"\"\";"); type('{');
        expect("String text = \"\"\"\n {¦\n\"\"\";");
        at("¦"); type('"'); type('"'); type('"');
        expect("\"\"\"¦");
        type('{'); expect("\"\"\"{¦");
        at("¦");
        onEdt(() -> editor.replaceSelection("if (x) {\n    String s = \"{\";\n}\n"));
        onEdt(() -> check(text().equals("if (x) {\n    String s = \"{\";\n}\n"), "Programmatic/pasted insertion is exact"));
        undo(); expect("¦");
    }

    private static void selections() throws Exception {
        for (char opening : new char[]{'(', '[', '{', '"', '\''}) {
            at("¦Hello World");
            onEdt(() -> editor.select(0, 11));
            type(opening);
            char closing = opening == '(' ? ')' : opening == '[' ? ']' : opening == '{' ? '}' : opening;
            onEdt(() -> {
                check(text().equals("" + opening + "Hello World" + closing), "Selected content is wrapped");
                check(editor.getSelectionStart() == 1 && editor.getSelectionEnd() == 12, "Wrapped content remains selected");
            });
            undo();
            onEdt(() -> check(text().equals("Hello World") && editor.getSelectionStart() == 0
                    && editor.getSelectionEnd() == 11, "Wrapping undo restores selection"));
        }
        at("\"¦hello\""); onEdt(() -> editor.select(1, 6)); type('(');
        expect("\"(¦\"");
        at("¦one\ntwo\nthree");
        onEdt(() -> editor.select(0, 8));
        key(KeyEvent.VK_TAB, 0);
        onEdt(() -> check(text().equals("    one\n    two\nthree") && editor.getSelectionStart() == 0
                && editor.getSelectionEnd() == 16, "Tab indents selected lines, excluding next-line boundary"));
        key(KeyEvent.VK_TAB, 0);
        onEdt(() -> check(text().equals("        one\n        two\nthree"), "Selection supports repeated indentation"));
        key(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK);
        onEdt(() -> check(text().equals("    one\n    two\nthree"), "Selected lines unindent together"));
        undo();
        onEdt(() -> check(text().equals("        one\n        two\nthree"), "Multi-line unindent is one undo"));
        at("  ¦abc"); key(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK); expect("¦abc");
        at("    a¦bc"); key(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK); expect("a¦bc");
        at("¦abc"); key(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK); expect("¦abc");
        at("¦a\nb"); onEdt(() -> { editor.setTabSize(2); editor.select(0, 3); });
        key(KeyEvent.VK_TAB, 0);
        onEdt(() -> check(text().equals("  a\n  b"), "Selection indentation uses configured size"));
    }

    private static void backspace() throws Exception {
        at("        ¦code"); key(KeyEvent.VK_BACK_SPACE, 0); expect("    ¦code");
        at("      ¦code"); key(KeyEvent.VK_BACK_SPACE, 0); expect("    ¦code");
        at("    ¦code"); key(KeyEvent.VK_BACK_SPACE, 0); expect("¦code");
        at("\t    ¦code"); key(KeyEvent.VK_BACK_SPACE, 0); expect("\t¦code");
        at("int abc¦;"); key(KeyEvent.VK_BACK_SPACE, 0); expect("int ab¦;");
        at("¦"); key(KeyEvent.VK_BACK_SPACE, 0); expect("¦");
        at("¦"); type('('); type('a'); key(KeyEvent.VK_BACK_SPACE, 0); expect("(¦)");
        key(KeyEvent.VK_BACK_SPACE, 0); expect("¦");
        for (char opening : new char[]{'{', '[', '"', '\''}) {
            at("¦"); type(opening); key(KeyEvent.VK_BACK_SPACE, 0); expect("¦");
            undo();
            onEdt(() -> check(text().length() == 2, "Pair deletion is one undo"));
        }
        at("(¦)"); key(KeyEvent.VK_BACK_SPACE, 0); expect("¦)");
        at("¦selected"); onEdt(() -> editor.select(0, 8)); key(KeyEvent.VK_BACK_SPACE, 0); expect("¦");
    }

    private static void comments() throws Exception {
        at("    System.out.println(\"Hello\");¦");
        comment(); expect("    // System.out.println(\"Hello\");¦");
        comment(); expect("    System.out.println(\"Hello\");¦");
        at("¦a();\n  b();\n\nc();"); onEdt(() -> editor.select(0, 13)); comment();
        onEdt(() -> check(text().equals("// a();\n  // b();\n\nc();"), "Comment selection skips blanks and excludes following line"));
        undo();
        onEdt(() -> check(text().equals("a();\n  b();\n\nc();"), "Comment toggle undoes as a single edit"));
        at("¦// a();\nb();"); onEdt(() -> editor.select(0, editor.getDocument().getLength())); comment();
        onEdt(() -> check(text().equals("// a();\n// b();"), "Mixed comments avoid duplicate markers"));
        comment(); onEdt(() -> check(text().equals("a();\nb();"), "All-commented selection uncomments"));
        at("String url = \"https://example.test\";¦"); comment(); comment();
        expect("String url = \"https://example.test\";¦");
        for (String marked : new String[]{"/* block\n    text¦\n*/", "String s = \"\"\"\n    text¦\n\"\"\";",
                "String s = \"\"\"¦\ntext\n\"\"\";"}) {
            at(marked); String[] before = {null}; onEdt(() -> before[0] = text()); comment();
            onEdt(() -> check(text().equals(before[0]), "Comment toggle conservatively preserves protected contexts"));
        }
        at("¦"); comment(); expect("¦");
    }

    private static void history() throws Exception {
        at("initial template¦"); undo(); expect("initial template¦");
        type('x'); flush();
        undo(); flush(); expect("initial template¦");
        redo(); flush(); expect("initial templatex¦");
        key(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK);
        expect("initial templatex¦");
        at("if (x) {¦}"); key(KeyEvent.VK_ENTER, 0);
        flush(); undo(); flush(); expect("if (x) {¦}");
        redo(); flush(); expect("if (x) {\n    ¦\n}");
        at("¦int n;\nint m;"); onEdt(() -> editor.select(0, editor.getDocument().getLength()));
        key(KeyEvent.VK_TAB, 0); flush(); undo(); flush();
        onEdt(() -> check(text().equals("int n;\nint m;") && editor.getSelectionEnd() == 13,
                "Indent undo restores full original selection after syntax coloring"));
        redo(); flush(); onEdt(() -> check(text().equals("    int n;\n    int m;"), "Syntax coloring preserves redo"));
        at("¦");
        onEdt(() -> editor.replaceSelection("public class Code {\n    int value;\n}"));
        flush();
        onEdt(() -> check(StyleConstants.getForeground(editor.getStyledDocument().getCharacterElement(0).getAttributes())
                .equals(Theme.ACCENT), "Pasted text gets correct syntax colors"));
        undo(); flush(); expect("¦"); redo(); flush();
        onEdt(() -> check(text().startsWith("public class"), "Paste redo survives deferred highlighting"));
        at("next question template¦"); undo(); expect("next question template¦");
        onEdt(() -> {
            check(editor.getPreferredScrollableViewportSize().height > 200, "Adaptive viewport preference is preserved");
            check(editor.getFont().getSize() == 14 && !editor.getScrollableTracksViewportWidth(), "Font and horizontal scrolling preserved");
            Object binding = editor.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK));
            check(editor.getActionMap().get(binding) == null, "Ctrl+Enter is left for the owning quiz");
        });
    }

    private static void matchingHighlights() throws Exception {
        at("call(¦a[0], new int[]{1})"); flush();
        onEdt(() -> {
            Highlighter.Highlight[] highlights = editor.getHighlighter().getHighlights();
            check(highlights.length == 2, "Matching structural delimiters have two highlights");
            check(highlights[0].getStartOffset() == 4 && highlights[1].getStartOffset() == 23,
                    "Matching skips nested bracket types");
            editor.setCaretPosition(1);
        });
        flush(); onEdt(() -> check(editor.getHighlighter().getHighlights().length == 0, "Caret movement removes stale highlights"));
        for (String marked : new String[]{"\"{¦}\"", "/* {¦} */", "// (¦)", "{¦", "\"\"\"\n{¦}\n\"\"\""}) {
            at(marked); flush();
            onEdt(() -> check(editor.getHighlighter().getHighlights().length == 0, "No false matching highlight in literal/comment/unmatched code"));
        }
    }

    private static void enter(String before, String after) throws Exception {
        at(before); key(KeyEvent.VK_ENTER, 0); expect(after);
    }
    private static void at(String marked) throws Exception {
        onEdt(() -> {
            int caret = marked.indexOf('¦');
            editor = new JavaCodeEditor(marked.replace("¦", ""), 12, 70);
            editor.setCaretPosition(caret);
        });
        flush();
    }
    private static void type(char value) throws Exception {
        onEdt(() -> editor.getActionMap().get(DefaultEditorKit.defaultKeyTypedAction)
                .actionPerformed(new ActionEvent(editor, ActionEvent.ACTION_PERFORMED, Character.toString(value))));
    }
    private static void key(int key, int modifiers) throws Exception {
        onEdt(() -> {
            Object name = editor.getInputMap().get(KeyStroke.getKeyStroke(key, modifiers));
            Action action = editor.getActionMap().get(name);
            check(action != null, "Shortcut is installed: " + name);
            action.actionPerformed(new ActionEvent(editor, ActionEvent.ACTION_PERFORMED, name.toString()));
        });
    }
    private static void undo() throws Exception { key(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK); }
    private static void redo() throws Exception { key(KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK); }
    private static void comment() throws Exception { key(KeyEvent.VK_SLASH, InputEvent.CTRL_DOWN_MASK); }
    private static void expect(String marked) throws Exception {
        onEdt(() -> {
            check(text().equals(marked.replace("¦", "")), "Expected text " + marked + ", got " + text());
            check(editor.getCaretPosition() == marked.indexOf('¦'), "Expected caret " + marked.indexOf('¦') + ", got " + editor.getCaretPosition());
        });
    }
    private static String text() {
        try { return editor.getDocument().getText(0, editor.getDocument().getLength()); }
        catch (javax.swing.text.BadLocationException e) { throw new AssertionError(e); }
    }
    private static void flush() throws Exception { onEdt(() -> {}); onEdt(() -> {}); }
    private static void onEdt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}

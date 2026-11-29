package edu.batstateu.javajolt.ui.swing.component;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

// A conservative lexical snapshot for editing, not a Java parser or validator.
final class JavaEditingContext {
    enum State { CODE, STRING, CHARACTER, LINE_COMMENT, BLOCK_COMMENT, TEXT_BLOCK }

    private final String source;
    private final State[] states;
    private final boolean[] structural;
    private final int[] matches;

    private JavaEditingContext(String source) {
        this.source = source;
        states = new State[source.length() + 1];
        structural = new boolean[source.length()];
        matches = new int[source.length()];
        Arrays.fill(matches, -1);
        scan();
    }

    static JavaEditingContext of(String source) {
        return new JavaEditingContext(source);
    }

    State stateAt(int offset) { return states[Math.max(0, Math.min(offset, source.length()))]; }
    boolean isCode(int offset) { return offset >= 0 && offset < structural.length && structural[offset]; }
    int matching(int offset) { return offset >= 0 && offset < matches.length ? matches[offset] : -1; }

    boolean isEscaped(int offset) {
        int slashes = 0;
        for (int index = offset - 1; index >= 0 && source.charAt(index) == '\\'; index--) slashes++;
        return slashes % 2 != 0;
    }

    int openingBraceBefore(int caret) {
        Deque<Integer> braces = new ArrayDeque<>();
        for (int index = 0; index < caret; index++) {
            if (!isCode(index)) continue;
            if (source.charAt(index) == '{') braces.push(index);
            else if (source.charAt(index) == '}' && !braces.isEmpty()) braces.pop();
        }
        return braces.isEmpty() ? -1 : braces.peek();
    }

    boolean protectsCommentToggle(int start, int end) {
        int first = start;
        while (first < end && isIndent(source.charAt(first))) first++;
        State state = stateAt(first);
        if (state == State.BLOCK_COMMENT || state == State.TEXT_BLOCK || state == State.STRING
                || state == State.CHARACTER || source.startsWith("/*", first)) return true;
        for (int index = first; index <= end; index++) if (stateAt(index) == State.TEXT_BLOCK) return true;
        return false;
    }

    static boolean isIndent(char value) { return value == ' ' || value == '\t'; }
    static char closingFor(char opening) {
        return switch (opening) {
            case '(' -> ')';
            case '[' -> ']';
            case '{' -> '}';
            case '"' -> '"';
            case '\'' -> '\'';
            default -> 0;
        };
    }

    private void scan() {
        State state = State.CODE;
        Deque<Integer> brackets = new ArrayDeque<>();
        int literalStart = -1;
        for (int index = 0; index < source.length(); index++) {
            states[index] = state;
            char value = source.charAt(index);
            char next = index + 1 < source.length() ? source.charAt(index + 1) : 0;
            if (state == State.LINE_COMMENT) {
                if (value == '\n') state = State.CODE;
            } else if (state == State.BLOCK_COMMENT) {
                if (value == '*' && next == '/') {
                    states[++index] = State.BLOCK_COMMENT;
                    state = State.CODE;
                }
            } else if (state == State.TEXT_BLOCK) {
                if (source.startsWith("\"\"\"", index) && !isEscaped(index)) {
                    states[++index] = State.TEXT_BLOCK;
                    states[++index] = State.TEXT_BLOCK;
                    state = State.CODE;
                }
            } else if (state == State.STRING || state == State.CHARACTER) {
                char closing = state == State.STRING ? '"' : '\'';
                if (value == '\\' && index + 1 < source.length()) {
                    states[++index] = state;
                } else if (value == closing) {
                    matches[literalStart] = index;
                    matches[index] = literalStart;
                    state = State.CODE;
                } else if (value == '\n') {
                    // An unterminated ordinary literal is ambiguous; leave the new line alone.
                    state = State.CODE;
                }
            } else if (value == '/' && (next == '/' || next == '*')) {
                state = next == '/' ? State.LINE_COMMENT : State.BLOCK_COMMENT;
                states[++index] = state;
            } else if (source.startsWith("\"\"\"", index)) {
                states[++index] = State.TEXT_BLOCK;
                states[++index] = State.TEXT_BLOCK;
                state = State.TEXT_BLOCK;
            } else if (value == '"' || value == '\'') {
                literalStart = index;
                state = value == '"' ? State.STRING : State.CHARACTER;
            } else {
                structural[index] = true;
                if (value == '(' || value == '[' || value == '{') brackets.push(index);
                else if (value == ')' || value == ']' || value == '}') {
                    if (!brackets.isEmpty() && closingFor(source.charAt(brackets.peek())) == value) {
                        int opening = brackets.pop();
                        matches[opening] = index;
                        matches[index] = opening;
                    } else {
                        brackets.clear();
                    }
                }
            }
        }
        states[source.length()] = state;
    }
}

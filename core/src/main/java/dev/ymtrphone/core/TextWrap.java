package dev.ymtrphone.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Width-aware text layout independent of Minecraft's font implementation.
 *
 * <p>Chinese text may break between characters, but closing punctuation stays attached to the
 * preceding character and opening punctuation stays with what follows it. Clauses separated by
 * Chinese punctuation are used as preferred wrap points where they fit. Latin words are not split.
 */
public final class TextWrap {
    private static final String OPENING = "（【《「『〔〈“‘([{";
    private static final String CLOSING = "，。、；：！？）】》」』〕〉”’…)]}";
    private static final String CLAUSE_END = "，。、；：！？";

    private TextWrap() {}

    /**
     * Wraps one paragraph. Explicit line feeds are preserved as hard breaks.
     * A string always produces at least one line, including when it is empty.
     */
    public static List<String> wrap(String text, int maxWidth, ToIntFunction<String> width) {
        if (text == null || text.isEmpty()) {
            return List.of("");
        }
        List<String> result = new ArrayList<>();
        String[] paragraphs = text.split("\n", -1);
        for (String paragraph : paragraphs) {
            result.addAll(wrapParagraph(paragraph, Math.max(1, maxWidth), width));
        }
        return List.copyOf(result);
    }

    /**
     * Packs complete fragments on as few lines as possible, joining fragments on one line with
     * {@code separator}. A fragment is only split internally when it cannot fit on a line itself.
     */
    public static List<String> flow(List<String> fragments, String separator, int maxWidth,
                                    ToIntFunction<String> width) {
        List<String> lines = new ArrayList<>();
        String line = null;
        for (String fragment : fragments) {
            if (fragment == null || fragment.isEmpty()) {
                continue;
            }
            String candidate = line == null ? fragment : line + separator + fragment;
            if (width.applyAsInt(candidate) <= maxWidth) {
                line = candidate;
                continue;
            }
            if (line != null) {
                lines.add(line);
                line = null;
            }
            List<String> inner = width.applyAsInt(fragment) <= maxWidth
                    ? List.of(fragment) : wrap(fragment, maxWidth, width);
            lines.addAll(inner.subList(0, inner.size() - 1));
            line = inner.get(inner.size() - 1);
        }
        if (line != null) {
            lines.add(line);
        }
        return List.copyOf(lines);
    }

    private static List<String> wrapParagraph(String paragraph, int maxWidth, ToIntFunction<String> width) {
        List<Atom> atoms = atoms(paragraph, width, maxWidth);
        if (atoms.isEmpty()) {
            return List.of("");
        }
        List<String> lines = new ArrayList<>();
        List<Atom> current = new ArrayList<>();
        for (Atom atom : atoms) {
            if (current.isEmpty()) {
                current.add(atom);
                continue;
            }
            List<Atom> candidate = new ArrayList<>(current);
            candidate.add(atom);
            if (fits(candidate, maxWidth, width)) {
                current = candidate;
                continue;
            }

            // Prefer the last complete clause already on this line. This both keeps punctuation
            // with its clause and avoids a final line containing only the last character.
            int breakAt = -1;
            for (int i = current.size() - 1; i >= 0; i--) {
                if (current.get(i).breakAfter()) {
                    breakAt = i;
                    break;
                }
            }
            if (breakAt >= 0) {
                List<Atom> prefix = new ArrayList<>(current.subList(0, breakAt + 1));
                List<Atom> carried = new ArrayList<>(current.subList(breakAt + 1, current.size()));
                carried.add(atom);
                if (fits(carried, maxWidth, width)) {
                    lines.add(join(prefix));
                    current = carried;
                    continue;
                }
            }
            lines.add(join(current));
            current = new ArrayList<>();
            current.add(atom);
        }
        if (!current.isEmpty()) {
            lines.add(join(current));
        }
        return lines;
    }

    private static List<Atom> atoms(String text, ToIntFunction<String> width, int maxWidth) {
        List<Atom> atoms = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        StringBuilder opening = new StringBuilder();
        String separator = "";
        int[] codePoints = text.codePoints().toArray();
        for (int index = 0; index < codePoints.length; index++) {
            int cp = codePoints[index];
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
                flushWord(atoms, word, opening, separator, width, maxWidth);
                if (opening.length() == 0) {
                    separator = " ";
                }
                continue;
            }
            if (CLOSING.indexOf(cp) >= 0) {
                flushWord(atoms, word, opening, separator, width, maxWidth);
                String punctuation = new String(Character.toChars(cp));
                if (!atoms.isEmpty()) {
                    Atom previous = atoms.remove(atoms.size() - 1);
                    boolean end = previous.breakAfter() || CLAUSE_END.indexOf(cp) >= 0;
                    atoms.add(new Atom(previous.text() + punctuation, previous.separatorBefore(), end));
                } else {
                    atoms.add(new Atom(punctuation, "", CLAUSE_END.indexOf(cp) >= 0));
                    separator = "";
                }
                continue;
            }
            if (OPENING.indexOf(cp) >= 0) {
                flushWord(atoms, word, opening, separator, width, maxWidth);
                opening.appendCodePoint(cp);
                separator = "";
                continue;
            }
            if (isIdeographic(cp)) {
                flushWord(atoms, word, opening, separator, width, maxWidth);
                addAtom(atoms, opening + new String(Character.toChars(cp)), separator, false, width, maxWidth);
                opening.setLength(0);
                separator = "";
            } else {
                if (word.length() == 0 && opening.length() > 0) {
                    word.append(opening);
                    opening.setLength(0);
                }
                word.appendCodePoint(cp);
            }
        }
        flushWord(atoms, word, opening, separator, width, maxWidth);
        if (opening.length() > 0) {
            addAtom(atoms, opening.toString(), separator, false, width, maxWidth);
        }
        return atoms;
    }

    private static void addAtom(List<Atom> atoms, String value, String separator, boolean breakAfter,
                                ToIntFunction<String> width, int maxWidth) {
        if (width.applyAsInt(value) <= maxWidth || value.codePointCount(0, value.length()) <= 1) {
            atoms.add(new Atom(value, separator, breakAfter));
            return;
        }
        // A single unbreakable word may be wider than the phone. Split it by code point as a last
        // resort; punctuation was already attached by the tokenizer.
        int[] codePoints = value.codePoints().toArray();
        StringBuilder part = new StringBuilder();
        String firstSeparator = separator;
        for (int cp : codePoints) {
            String candidate = part + new String(Character.toChars(cp));
            if (part.length() > 0 && width.applyAsInt(candidate) > maxWidth) {
                atoms.add(new Atom(part.toString(), firstSeparator, false));
                firstSeparator = "";
                part.setLength(0);
            }
            part.appendCodePoint(cp);
        }
        if (part.length() > 0) {
            atoms.add(new Atom(part.toString(), firstSeparator, breakAfter));
        }
    }

    private static void flushWord(List<Atom> atoms, StringBuilder word, StringBuilder opening,
                                  String separator, ToIntFunction<String> width, int maxWidth) {
        if (word.length() == 0) {
            return;
        }
        if (opening.length() > 0) {
            word.insert(0, opening);
            opening.setLength(0);
        }
        addAtom(atoms, word.toString(), separator, false, width, maxWidth);
        word.setLength(0);
    }

    private static boolean fits(List<Atom> atoms, int maxWidth, ToIntFunction<String> width) {
        return width.applyAsInt(join(atoms)) <= maxWidth;
    }

    private static String join(List<Atom> atoms) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < atoms.size(); i++) {
            Atom atom = atoms.get(i);
            if (i > 0) {
                line.append(atom.separatorBefore());
            }
            line.append(atom.text());
        }
        return line.toString();
    }

    private static boolean isIdeographic(int cp) {
        return Character.isIdeographic(cp)
                || Character.UnicodeScript.of(cp) == Character.UnicodeScript.HANGUL;
    }

    private record Atom(String text, String separatorBefore, boolean breakAfter) {}
}

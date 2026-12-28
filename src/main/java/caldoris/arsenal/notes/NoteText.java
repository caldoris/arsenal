package caldoris.arsenal.notes;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

public final class NoteText {
    private NoteText() {}

    public static final int LINES = 14;
    public static final int TEXT_W = 114;
    public static final char SECT = '§';

    public static final class Ln {
        public final int start;
        public final int end;
        public final boolean hard;
        public final String prefix;

        Ln(int start, int end, boolean hard, String prefix) {
            this.start = start;
            this.end = end;
            this.hard = hard;
            this.prefix = prefix;
        }
    }

    public static boolean isCode(char c) {
        return "0123456789abcdefklmnorpABCDEFKLMNORP".indexOf(c) >= 0;
    }

    public static String strip(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == SECT && i + 1 < s.length() && isCode(s.charAt(i + 1))) {
                i++;
                continue;
            }
            b.append(c);
        }
        return b.toString();
    }

    public static final class State {
        char color = 0;
        boolean bold, italic, under, strike, obf;

        State copy() {
            State s = new State();
            s.color = color;
            s.bold = bold;
            s.italic = italic;
            s.under = under;
            s.strike = strike;
            s.obf = obf;
            return s;
        }

        boolean flag(char c) {
            return switch (c) {
                case 'l' -> bold;
                case 'o' -> italic;
                case 'n' -> under;
                case 'm' -> strike;
                default -> obf;
            };
        }

        void setFlag(char c, boolean v) {
            switch (c) {
                case 'l' -> bold = v;
                case 'o' -> italic = v;
                case 'n' -> under = v;
                case 'm' -> strike = v;
                default -> obf = v;
            }
        }

        void apply(char code) {
            char c = Character.toLowerCase(code);
            if (c == 'r') {
                color = 0;
                bold = italic = under = strike = obf = false;
            } else if (c == 'l') bold = true;
            else if (c == 'o') italic = true;
            else if (c == 'n') under = true;
            else if (c == 'm') strike = true;
            else if (c == 'k') obf = true;
            else {
                color = c;
                bold = italic = under = strike = obf = false;
            }
        }

        public String codes() {
            StringBuilder b = new StringBuilder();
            if (color != 0) b.append(SECT).append(color);
            if (bold) b.append(SECT).append('l');
            if (italic) b.append(SECT).append('o');
            if (under) b.append(SECT).append('n');
            if (strike) b.append(SECT).append('m');
            if (obf) b.append(SECT).append('k');
            return b.toString();
        }

        Style style() {
            Style s = Style.EMPTY;
            if (color != 0) {
                if (color == 'p') {
                    s = s.withColor(net.minecraft.network.chat.TextColor.fromRgb(0x7B593D));
                } else {
                    ChatFormatting f = ChatFormatting.getByCode(color);
                    if (f != null) s = s.withColor(f);
                }
            }
            if (bold) s = s.withBold(true);
            if (italic) s = s.withItalic(true);
            if (under) s = s.withUnderlined(true);
            if (strike) s = s.withStrikethrough(true);
            if (obf) s = s.withObfuscated(true);
            return s;
        }
    }

    public static String stateAt(String text, int at) {
        return stateObj(text, at).codes();
    }

    static State stateObj(String text, int at) {
        State st = new State();
        for (int i = 0; i < Math.min(at, text.length()); i++) {
            if (text.charAt(i) == SECT && i + 1 < text.length() && isCode(text.charAt(i + 1))) {
                st.apply(text.charAt(i + 1));
                i++;
            }
        }
        return st;
    }

    public static String[] restyle(String text, int a, int b, char code) {
        char lc = Character.toLowerCase(code);
        State st = stateObj(text, a);
        State start = st.copy();
        State after = stateObj(text, b);
        List<Character> chars = new ArrayList<>();
        List<State> states = new ArrayList<>();
        for (int i = a; i < b; ) {
            char ch = text.charAt(i);
            if (ch == SECT && i + 1 < text.length() && isCode(text.charAt(i + 1))) {
                st.apply(text.charAt(i + 1));
                i += 2;
                continue;
            }
            chars.add(ch);
            states.add(st.copy());
            i++;
        }
        boolean style = "lonmk".indexOf(lc) >= 0;
        boolean on = true;
        if (style) {
            boolean all = !states.isEmpty();
            for (State s : states) if (!s.flag(lc)) all = false;
            on = !all;
        }
        for (State s : states) {
            if (lc == 'r') {
                s.color = 0;
                s.bold = s.italic = s.under = s.strike = s.obf = false;
            } else if (style) s.setFlag(lc, on);
            else s.color = lc;
        }
        StringBuilder out = new StringBuilder();
        State prev = start;
        for (int k = 0; k < chars.size(); k++) {
            State s = states.get(k);
            if (!s.codes().equals(prev.codes())) {
                out.append(SECT).append('r').append(s.codes());
                prev = s;
            }
            out.append(chars.get(k));
        }
        String trailing = prev.codes().equals(after.codes()) ? "" : "" + SECT + 'r' + after.codes();
        return new String[]{out.toString(), trailing};
    }

    public static FormattedCharSequence seq(String s) {
        return sink -> {
            State st = new State();
            Style style = Style.EMPTY;
            int idx = 0;
            for (int i = 0; i < s.length(); ) {
                char c = s.charAt(i);
                if (c == SECT && i + 1 < s.length() && isCode(s.charAt(i + 1))) {
                    st.apply(s.charAt(i + 1));
                    style = st.style();
                    i += 2;
                    continue;
                }
                int cp = s.codePointAt(i);
                if (!sink.accept(idx++, style, cp)) return false;
                i += Character.charCount(cp);
            }
            return true;
        };
    }

    public static int width(Font font, String s) {
        return font.width(seq(s));
    }

    public static List<Ln> wrap(String text) {
        Font font = Minecraft.getInstance().font;
        List<Ln> out = new ArrayList<>();
        State st = new State();
        int n = text.length();
        int ps = 0;
        while (true) {
            int nl = text.indexOf('\n', ps);
            int pe = nl < 0 ? n : nl;
            int s = ps;
            do {
                String prefix = st.codes();
                int e = fit(font, text, s, pe, prefix);
                boolean hard = e >= pe && nl >= 0;
                out.add(new Ln(s, e, hard, prefix));
                advance(st, text, s, e);
                s = e;
            } while (s < pe);
            if (nl < 0) break;
            ps = nl + 1;
        }
        return out;
    }

    private static void advance(State st, String text, int from, int to) {
        for (int i = from; i < to; i++) {
            if (text.charAt(i) == SECT && i + 1 < text.length() && isCode(text.charAt(i + 1))) {
                st.apply(text.charAt(i + 1));
                i++;
            }
        }
    }

    private static int fit(Font font, String text, int s, int pe, String prefix) {
        if (s >= pe) return pe;
        int k = s;
        int lastSpace = -1;
        while (k < pe) {
            int next = k + step(text, k, pe);
            if (width(font, prefix + text.substring(s, next)) > TEXT_W && k > s) {
                if (lastSpace > s) return lastSpace + 1;
                return k;
            }
            if (text.charAt(k) == ' ') lastSpace = k;
            k = next;
        }
        return pe;
    }

    public static int step(String text, int k, int limit) {
        char c = text.charAt(k);
        if (c == SECT && k + 1 < limit && isCode(text.charAt(k + 1))) return 2;
        return Character.charCount(text.codePointAt(k));
    }

    public static int lineOf(List<Ln> lines, int cursor) {
        for (int i = 0; i < lines.size(); i++) {
            Ln l = lines.get(i);
            if (cursor < l.end) return i;
            if (cursor == l.end) {
                if (l.hard || i == lines.size() - 1) return i;
                return i + 1;
            }
        }
        return lines.size() - 1;
    }

    public static String display(String text, Ln l) {
        return l.prefix + text.substring(l.start, l.end);
    }

    public static int indexAt(Font font, String text, Ln l, double x) {
        int best = l.start;
        int k = l.start;
        while (k < l.end) {
            int next = k + step(text, k, l.end);
            int wBefore = width(font, l.prefix + text.substring(l.start, k));
            int wAfter = width(font, l.prefix + text.substring(l.start, next));
            if (x < (wBefore + wAfter) / 2.0) return k;
            k = next;
            best = k;
        }
        return best;
    }

    public static void reflowAll(NoteStore.Note n) {
        for (int i = 0; i < n.pages.size(); i++) {
            NoteStore.Pg p = n.pages.get(i);
            List<Ln> lines = wrap(p.text);
            if (lines.size() <= LINES) continue;
            int cut = lines.get(LINES).start;
            String rest = stateAt(p.text, cut) + p.text.substring(cut);
            p.text = p.text.substring(0, cut);
            if (i + 1 >= n.pages.size()) {
                if (n.pages.size() >= NoteStore.MAX_PAGES) return;
                n.pages.add(new NoteStore.Pg());
            }
            NoteStore.Pg next = n.pages.get(i + 1);
            next.text = next.text.isEmpty() ? rest : rest + "\n" + next.text;
        }
    }
}

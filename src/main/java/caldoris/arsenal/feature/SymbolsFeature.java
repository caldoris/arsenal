package caldoris.arsenal.feature;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SymbolsFeature {
    private SymbolsFeature() {
    }

    public static final Map<String, String> SYMBOLS = new LinkedHashMap<>();

    private static final Pattern CODE = Pattern.compile(":([a-z0-9_+-]+):");
    private static final String[] COMMANDS_WITH_TEXT = {"say ", "msg ", "tell ", "w ", "r ", "me ", "teammsg ", "tm "};

    private static void s(String name, String symbol) {
        SYMBOLS.put(name, symbol);
    }

    static {
        s("heart", "♥"); s("heart_white", "♡"); s("heart_bold", "❤"); s("star", "★");
        s("star_white", "☆"); s("sparkle", "✦"); s("sparkle_white", "✧"); s("asterisk", "✱");
        s("snowflake", "❄"); s("sun", "☀"); s("cloud", "☁"); s("umbrella", "☂");
        s("moon", "☾"); s("comet", "☄"); s("flower", "✿"); s("blossom", "❀");
        s("check", "✔"); s("cross", "✖"); s("x", "✘"); s("tick", "✓");
        s("warning", "⚠"); s("skull", "☠"); s("peace", "☮"); s("yinyang", "☯");
        s("radioactive", "☢"); s("biohazard", "☣"); s("anchor", "⚓"); s("crossed_swords", "⚔");
        s("scales", "⚖"); s("gear", "⚙"); s("flag", "⚑"); s("pencil", "✎");
        s("scissors", "✂"); s("phone", "☎"); s("mail", "✉"); s("hourglass", "⌛");
        s("watch", "⌚"); s("coffee", "☕"); s("bolt", "⚡"); s("fire", "♨");
        s("arrow_right", "→"); s("arrow_left", "←"); s("arrow_up", "↑"); s("arrow_down", "↓");
        s("arrow_lr", "↔"); s("arrow_ud", "↕"); s("arrow_double_right", "⇒"); s("arrow_double_left", "⇐");
        s("arrow_bold_right", "➜"); s("triangle_right", "▶"); s("triangle_left", "◀");
        s("triangle_up", "▲"); s("triangle_down", "▼"); s("return", "↵"); s("cycle", "↻");
        s("circle", "●"); s("circle_white", "○"); s("square", "■"); s("square_white", "□");
        s("diamond", "◆"); s("diamond_white", "◇"); s("bullet", "•"); s("dot", "·");
        s("block", "█"); s("shade", "▒"); s("lozenge", "◊"); s("target", "◎");
        s("spade", "♠"); s("club", "♣"); s("diamond_card", "♦"); s("note", "♪");
        s("notes", "♫"); s("sharp", "♯"); s("flat", "♭"); s("smile", "☺");
        s("frown", "☹"); s("male", "♂"); s("female", "♀"); s("copyright", "©");
        s("registered", "®"); s("trademark", "™"); s("degree", "°"); s("section", "§");
        s("paragraph", "¶"); s("dagger", "†"); s("infinity", "∞"); s("euro", "€");
        s("pound", "£"); s("yen", "¥"); s("cent", "¢");
        s("plusminus", "±"); s("times", "×"); s("divide", "÷"); s("notequal", "≠");
        s("approx", "≈"); s("lte", "≤"); s("gte", "≥"); s("sqrt", "√");
        s("sum", "∑"); s("pi", "π"); s("delta", "Δ"); s("omega", "Ω");
        s("alpha", "α"); s("beta", "β"); s("theta", "θ"); s("mu", "μ");
        s("half", "½"); s("quarter", "¼"); s("squared", "²"); s("cubed", "³");
    }

    public static void register() {
    }

    public static String replace(String text) {
        Matcher m = CODE.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String symbol = SYMBOLS.get(m.group(1));
            m.appendReplacement(out, Matcher.quoteReplacement(symbol != null ? symbol : m.group()));
        }
        m.appendTail(out);
        return out.toString();
    }
}

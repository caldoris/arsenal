package caldoris.arsenal.util;

public record Tail(String color, int amount, String error) {

    public static final int DEFAULT_AMOUNT = 5;

    public static Tail parse(String second, Integer third) {
        String color = null;
        int amount = third != null ? third : DEFAULT_AMOUNT;
        if (second != null) {
            if (second.matches("\\d+")) {
                if (third != null) return new Tail(null, amount, "Put the color before the amount, e.g. red 10.");
                amount = Math.min(500, Math.max(1, Integer.parseInt(second)));
            } else {
                if (HighlightColor.parse(second) == null) return new Tail(null, amount, "Unknown color: " + second + ". Colors: " + HighlightColor.list());
                color = second;
            }
        }
        return new Tail(color, amount, null);
    }
}

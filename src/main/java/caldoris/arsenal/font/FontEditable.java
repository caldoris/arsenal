package caldoris.arsenal.font;

import java.util.function.Function;

public interface FontEditable {
    void arsenal$setConverter(Function<String, String> converter, boolean[] reverseOut);
}

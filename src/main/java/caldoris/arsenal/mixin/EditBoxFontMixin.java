package caldoris.arsenal.mixin;

import caldoris.arsenal.font.FontEditable;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Function;

@Mixin(EditBox.class)
public abstract class EditBoxFontMixin implements FontEditable {
    @Unique
    private Function<String, String> arsenal$converter;
    @Unique
    private boolean[] arsenal$reverseFlag;
    @Unique
    private int arsenal$startCursor = -1;
    @Unique
    private boolean arsenal$reverseNow;

    @Override
    public void arsenal$setConverter(Function<String, String> converter, boolean[] reverseOut) {
        this.arsenal$converter = converter;
        this.arsenal$reverseFlag = reverseOut;
    }

    @ModifyVariable(method = "insertText", at = @At("HEAD"), argsOnly = true, require = 0)
    private String arsenal$convert(String text) {
        this.arsenal$startCursor = -1;
        this.arsenal$reverseNow = false;
        if (arsenal$converter == null) return text;
        String converted = arsenal$converter.apply(text);
        if (converted != null && arsenal$reverseFlag != null && arsenal$reverseFlag[0]) {
            this.arsenal$reverseNow = true;
            if (converted.codePointCount(0, converted.length()) > 1) {
                converted = new StringBuilder(converted).reverse().toString();
            }
            EditBox box = (EditBox) (Object) this;
            this.arsenal$startCursor = box.getCursorPosition();
        }
        return converted == null ? text : converted;
    }

    @Inject(method = "insertText", at = @At("RETURN"), require = 0)
    private void arsenal$afterInsert(String text, CallbackInfo ci) {
        if (arsenal$reverseNow && arsenal$startCursor >= 0) {
            EditBox box = (EditBox) (Object) this;
            box.setCursorPosition(arsenal$startCursor);
            box.setHighlightPos(arsenal$startCursor);
            arsenal$reverseNow = false;
        }
    }
}

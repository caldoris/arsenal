package caldoris.arsenal.panel;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;

import java.util.List;

public abstract class Page {
    public abstract String name();

    public abstract String icon();

    public void renderStrip(GuiGraphicsExtractor g, int bx, int stripY, int mx, int my) {
    }

    public abstract void render(GuiGraphicsExtractor g, int bx, int by, int mx, int my);

    public boolean click(double mx, double my, int button, boolean shift, int bx, int by) {
        return false;
    }

    public boolean scroll(double mx, double my, double amount, int bx, int by) {
        return false;
    }

    public List<AbstractWidget> widgets() {
        return List.of();
    }

    public List<EditBox> textBoxes() {
        return List.of();
    }

    public EditBox pollFocusRequest() {
        return null;
    }

    public void setShown(boolean shown) {
    }

    public void layout(int bx, int by) {
    }
}

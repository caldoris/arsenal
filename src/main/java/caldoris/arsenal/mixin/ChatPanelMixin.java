package caldoris.arsenal.mixin;

import caldoris.arsenal.Features;
import caldoris.arsenal.font.ChatFonts;
import caldoris.arsenal.font.FontEditable;
import caldoris.arsenal.panel.ChatPanel;
import caldoris.arsenal.unicode.UnicodeTableScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatPanelMixin extends Screen {
    @Shadow
    protected EditBox input;

    @Unique
    private ChatPanel arsenal$panel;
    @Unique
    private boolean[] arsenal$reverse;

    protected ChatPanelMixin(Component title) {
        super(title);
    }

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void arsenal$closePanelOnOpen(CallbackInfo ci) {
        ChatPanel.open = false;
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void arsenal$addChatPanel(CallbackInfo ci) {
        if (ChatPanel.pendingText != null) {
            String text = ChatPanel.pendingText;
            ChatPanel.pendingText = null;
            ChatFonts.suppress = true;
            try {
                this.input.setValue(text);
            } finally {
                ChatFonts.suppress = false;
            }
        }

        arsenal$reverse = new boolean[1];
        ((FontEditable) (Object) this.input).arsenal$setConverter(this::arsenal$convert, arsenal$reverse);

        int panelX = this.width - ChatPanel.WIDTH - 2;
        int panelY = this.height - 30 - ChatPanel.HEIGHT;
        ChatPanel panel = new ChatPanel(panelX, panelY,
                symbol -> {
                    ChatFonts.suppress = true;
                    try {
                        this.input.insertText(symbol);
                    } finally {
                        ChatFonts.suppress = false;
                    }
                },
                () -> this.setFocused(this.input),
                () -> {
                    ChatPanel.pendingText = this.input.getValue();
                    Minecraft.getInstance().setScreenAndShow(new UnicodeTableScreen((Screen) (Object) this));
                });
        if (!panel.hasTabs()) return;
        arsenal$panel = panel;
        panel.frameHook = this::arsenal$focusFix;

        Button toggle = Button.builder(Component.literal("☺"), b -> {
            panel.toggle();
            this.setFocused(this.input);
        }).pos(this.width - 16, this.height - 28).size(14, 12).build();

        this.addRenderableWidget(panel);
        for (AbstractWidget w : panel.allWidgets()) this.addRenderableWidget(w);
        this.addRenderableWidget(toggle);
        panel.setOpen(ChatPanel.open);
    }

    @Unique
    private String arsenal$convert(String text) {
        arsenal$reverse[0] = false;
        if (ChatFonts.suppress || Features.isDisabled("fonts")) return text;
        String value = this.input.getValue();
        if (value.startsWith("/") || (value.isEmpty() && text.startsWith("/"))) return text;
        ChatFonts.ConvFont font = ChatFonts.current();
        arsenal$reverse[0] = font.reverse;
        return font.convert(text);
    }

    @Unique
    private void arsenal$focusFix() {
        if (arsenal$panel == null) return;
        EditBox request = arsenal$panel.pollFocusRequest();
        if (request != null) {
            this.setFocused(request);
            return;
        }
        Object focused = this.getFocused();
        if (focused != this.input && !arsenal$panel.ownsFocus(focused)) this.setFocused(this.input);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), require = 0)
    private void arsenal$everyFrame(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float a, CallbackInfo ci) {
        arsenal$focusFix();
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"), require = 0)
    private void arsenal$tip(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float a, CallbackInfo ci) {
        caldoris.arsenal.util.HoverTip.draw(g, mx, my);
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void arsenal$panelScroll(double mouseX, double mouseY, double horizontal, double vertical, CallbackInfoReturnable<Boolean> cir) {
        if (arsenal$panel == null) return;
        if (super.mouseScrolled(mouseX, mouseY, horizontal, vertical)) {
            cir.setReturnValue(true);
        }
    }
}

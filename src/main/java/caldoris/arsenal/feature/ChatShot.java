package caldoris.arsenal.feature;

import caldoris.arsenal.mixin.ChatLinesAccess;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import javax.imageio.ImageIO;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

public final class ChatShot {
    private ChatShot() {
    }

    private static volatile List<GuiMessage.Line> pending;

    public static void request(List<GuiMessage.Line> lines) {
        pending = new ArrayList<>(lines);
    }

    public static List<GuiMessage.Line> messageLines(GuiMessage.Line line) {
        List<GuiMessage.Line> out = new ArrayList<>();
        try {
            List<GuiMessage.Line> all = ((ChatLinesAccess) (Object) Minecraft.getInstance().gui.hud.getChat()).arsenal$trimmedMessages();
            for (GuiMessage.Line l : all) if (l.parent() == line.parent()) out.add(0, l);
        } catch (Throwable ignored) {
        }
        if (out.isEmpty()) out.add(line);
        return out;
    }

    public static void warmUp() {
        if (!windows()) return;
        Thread t = new Thread(() -> {
            try {
                new ProcessBuilder("powershell", "-NoProfile", "-STA", "-Command",
                        "Add-Type -AssemblyName System.Windows.Forms,System.Drawing").redirectErrorStream(true).start().waitFor();
            } catch (Throwable ignored) {
            }
        }, "arsenal-chat-screenshot-warmup");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    public static void tick(Minecraft mc) {
        List<GuiMessage.Line> lines = pending;
        if (lines == null) return;
        pending = null;
        try {
            capture(mc, lines);
        } catch (Throwable t) {
            t.printStackTrace();
            say(mc, "Couldn't copy the screenshot.");
        }
    }

    private static void log(String s) {
        System.out.println("[Arsenal] chat screenshot: " + s);
    }

    private static void say(Minecraft mc, String text) {
        mc.execute(() -> {
            net.minecraft.network.chat.Component msg = caldoris.arsenal.util.Chat.gray(text);
            net.minecraft.client.gui.components.ChatComponent chat = mc.gui.hud.getChat();
            try {
                for (Method m : chat.getClass().getMethods()) {
                    if (m.getName().equals("addClientSystemMessage") && m.getParameterCount() == 1
                            && m.getParameterTypes()[0] == net.minecraft.network.chat.Component.class) {
                        m.invoke(chat, msg);
                        return;
                    }
                }
                caldoris.arsenal.util.Chat.addToChat(chat, msg);
            } catch (Throwable t) {
                log("chat message failed: " + t);
                StringBuilder sb = new StringBuilder("chat methods:");
                for (Method m : chat.getClass().getMethods()) {
                    if (m.getName().toLowerCase(java.util.Locale.ROOT).contains("add")) sb.append(' ').append(m);
                }
                log(sb.toString());
            }
        });
    }

    private static final int PAD = 2, SCALE = 2;

    private static void capture(Minecraft mc, List<GuiMessage.Line> lines) throws Exception {
        int textW = 0;
        for (GuiMessage.Line l : lines) textW = Math.max(textW, mc.font.width(l.content()));
        if (lines.isEmpty() || textW <= 0) {
            say(mc, "There is nothing to copy there.");
            return;
        }
        int width = textW + PAD * 2 + 1, height = lines.size() * 9 + PAD * 2;

        TextureTarget rt = newTarget(width * SCALE, height * SCALE);
        GuiRenderState state = new GuiRenderState();
        GuiGraphicsExtractor g = new GuiGraphicsExtractor(mc, state, 0, 0);
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(rt.getColorTexture(), new Vector4f(0f, 0f, 0f, 0f));
        g.pose().scale((float) mc.getWindow().getGuiScaledWidth() / width, (float) mc.getWindow().getGuiScaledHeight() / height);
        g.fill(0, 0, width, height, 0xFF181818);
        int y = PAD;
        for (GuiMessage.Line l : lines) {
            g.text(mc.font, l.content(), PAD, y, 0xFFFFFFFF, true);
            y += 9;
        }
        flush(mc, state, rt);
        readBack(mc, rt);
    }

    private static TextureTarget newTarget(int w, int h) {
        try {
            TextureTarget rt = new TextureTarget("arsenal_chat_screenshot", w, h, null, GpuFormat.RGBA8_UNORM);
            if (rt.getColorTexture() != null) return rt;
            rt.destroyBuffers();
        } catch (RuntimeException wrongOrder) {
        }
        return new TextureTarget("arsenal_chat_screenshot", w, h, GpuFormat.RGBA8_UNORM, null);
    }

    private static void drawRange(GuiRenderer gr, RenderTarget rt, GpuBufferSlice slice, int from, int to)
            throws ReflectiveOperationException {
        Method exec = null;
        for (Method m : GuiRenderer.class.getDeclaredMethods()) if (m.getName().equals("executeDrawRange")) exec = m;
        if (exec == null) throw new NoSuchMethodException("GuiRenderer.executeDrawRange");
        exec.setAccessible(true);
        Supplier<String> label = () -> "Arsenal chat screenshot";
        Class<?>[] types = exec.getParameterTypes();
        Object[] args = new Object[types.length];
        RenderPass pass = null;
        try {
            int ints = 0;
            for (int i = 0; i < types.length; i++) {
                if (types[i] == Supplier.class) args[i] = label;
                else if (types[i] == RenderTarget.class) args[i] = rt;
                else if (types[i] == GpuBufferSlice.class) args[i] = slice;
                else if (types[i] == int.class) args[i] = ints++ == 0 ? from : to;
                else if (types[i] == RenderPass.class) {
                    pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(label, rt.getColorTextureView(),
                            Optional.empty(), rt.getDepthTextureView(), OptionalDouble.empty());
                    RenderSystem.bindDefaultUniforms(pass);
                    args[i] = pass;
                } else throw new NoSuchMethodException("unexpected parameter in " + exec);
            }
            exec.invoke(gr, args);
        } finally {
            if (pass != null) pass.close();
        }
    }

    private static Field field(String name) throws ReflectiveOperationException {
        Field f = GuiRenderer.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void flush(Minecraft mc, GuiRenderState state, RenderTarget rt) throws ReflectiveOperationException {
        Field fGr = net.minecraft.client.renderer.GameRenderer.class.getDeclaredField("guiRenderer");
        fGr.setAccessible(true);
        GuiRenderer gr = (GuiRenderer) fGr.get(mc.gameRenderer);
        Field fState = field("renderState");
        Object saved = fState.get(gr);
        fState.set(gr, state);
        try {
            Method prepare = GuiRenderer.class.getDeclaredMethod("prepare");
            prepare.setAccessible(true);
            prepare.invoke(gr);
            StagedVertexBuffer vb = (StagedVertexBuffer) field("vertexBuffer").get(gr);
            vb.upload();
            List<?> draws = (List<?>) field("draws").get(gr);
            Field fFirst = field("firstDrawIndexAfterBlur");
            if (!draws.isEmpty()) {
                Projection proj = (Projection) field("guiProjection").get(gr);
                ProjectionMatrixBuffer pmb = (ProjectionMatrixBuffer) field("guiProjectionMatrixBuffer").get(gr);
                WindowRenderState ws = mc.gameRenderer.gameRenderState().windowRenderState;
                proj.setupOrtho(1000.0F, 11000.0F, (float) ws.width / (float) ws.guiScale, (float) ws.height / (float) ws.guiScale, true);
                RenderSystem.setProjectionMatrix(pmb.getBuffer(proj), ProjectionType.ORTHOGRAPHIC);
                GpuBufferSlice slice = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f().setTranslation(0.0F, 0.0F, -11000.0F),
                        new Vector4f(1f, 1f, 1f, 1f), new Vector3f(), new Matrix4f());
                int first = fFirst.getInt(gr);
                if (first > 0) drawRange(gr, rt, slice, 0, Math.min(first, draws.size()));
                if (draws.size() > first) {
                    RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(rt.getDepthTexture(), 1.0D);
                    drawRange(gr, rt, slice, first, draws.size());
                }
            }
            vb.endDraw();
            vb.endFrame();
            draws.clear();
            state.reset();
            fFirst.setInt(gr, Integer.MAX_VALUE);
            Method clear = GuiRenderer.class.getDeclaredMethod("clearUnusedOversizedItemRenderers");
            clear.setAccessible(true);
            clear.invoke(gr);
        } finally {
            fState.set(gr, saved);
        }
    }

    private static void readBack(Minecraft mc, RenderTarget rt) {
        int w = rt.width, h = rt.height;
        GpuTexture tex = rt.getColorTexture();
        int px = tex.getFormat().blockSize();
        GpuDevice device = RenderSystem.getDevice();
        GpuBuffer buffer = device.createBuffer(null, GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, w * h * px);
        CommandEncoder encoder = device.createCommandEncoder();
        encoder.copyTextureToBuffer(tex, buffer, 0, () -> {
                BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            try (GpuBufferSlice.MappedView view = buffer.map(true, false)) {
                for (int k = 0; k < h; k++) {
                    for (int l = 0; l < w; l++) {
                        int abgr = view.data().getInt((l + k * w) * px);
                        int rgb = ((abgr & 0xFF) << 16) | (abgr & 0xFF00) | ((abgr >> 16) & 0xFF);
                        img.setRGB(l, h - k - 1, rgb);
                    }
                }
            } catch (Throwable t) {
                t.printStackTrace();
                say(mc, "Couldn't read the screenshot back.");
                return;
            } finally {
                buffer.close();
                rt.destroyBuffers();
            }
            deliver(mc, img);
        }, 0);
    }

    private static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
    }

    private static boolean viaPowerShell(BufferedImage img) {
        File tmp = null;
        try {
            tmp = File.createTempFile("arsenal-chat-", ".png");
            ImageIO.write(img, "png", tmp);
            String path = tmp.getAbsolutePath().replace("'", "''");
            Process p = new ProcessBuilder("powershell", "-NoProfile", "-STA", "-Command",
                    "Add-Type -AssemblyName System.Windows.Forms,System.Drawing; "
                            + "$i=[System.Drawing.Image]::FromFile('" + path + "'); "
                            + "[System.Windows.Forms.Clipboard]::SetImage($i); $i.Dispose()")
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes());
            boolean ok = p.waitFor(20, java.util.concurrent.TimeUnit.SECONDS) && p.exitValue() == 0;
            if (!ok) log("powershell failed: " + out.trim());
            return ok;
        } catch (Throwable t) {
            log("powershell error: " + t);
            return false;
        } finally {
            if (tmp != null) tmp.delete();
        }
    }

    private static boolean viaAwt(BufferedImage img) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new Transferable() {
                @Override
                public DataFlavor[] getTransferDataFlavors() {
                    return new DataFlavor[]{DataFlavor.imageFlavor};
                }

                @Override
                public boolean isDataFlavorSupported(DataFlavor flavor) {
                    return DataFlavor.imageFlavor.equals(flavor);
                }

                @Override
                public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
                    if (!isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
                    return img;
                }
            }, null);
            return true;
        } catch (Throwable t) {
            log("awt clipboard error: " + t);
            return false;
        }
    }

    private static void deliver(Minecraft mc, BufferedImage img) {
        Thread t = new Thread(() -> {
            boolean ok = (windows() && viaPowerShell(img)) || viaAwt(img);
            if (ok) {
                say(mc, "Copied the chat message as an image.");
                return;
            }
            try {
                File dir = new File(mc.gameDirectory, "screenshots/chat");
                dir.mkdirs();
                File f = new File(dir, LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")) + ".png");
                ImageIO.write(img, "png", f);
                say(mc, "Couldn't reach the clipboard, so it was saved as screenshots/chat/" + f.getName());
            } catch (Throwable e2) {
                say(mc, "Couldn't copy or save the screenshot.");
            }
        }, "arsenal-chat-screenshot");
        t.setDaemon(true);
        t.start();
    }
}

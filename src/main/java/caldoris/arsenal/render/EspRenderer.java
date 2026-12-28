package caldoris.arsenal.render;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTerrainRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import caldoris.arsenal.util.OverlayState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

public final class EspRenderer {
    private EspRenderer() {
    }

    private static final Identifier PIPELINE_ID =
            Identifier.fromNamespaceAndPath("arsenal", "pipeline/highlight_through_walls");

    private static final RenderPipeline HIGHLIGHT_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withDepthStencilState(Optional.empty())
                    .build()
    );

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final StagedVertexBuffer STAGED_BUFFER =
            new StagedVertexBuffer(() -> "Arsenal Highlight Buffer", RenderType.SMALL_BUFFER_SIZE);

    private static StagedVertexBuffer.Draw pendingDraw;

    private record BoxState(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                             float r, float g, float b, float a) {
    }

    private record BarSpec(Vec3 center, float progress) {
    }

    private static volatile List<BoxState> extractedBoxes = List.of();
    private static volatile List<BarSpec> extractedBars = List.of();

    public static volatile Vec3 lastCameraPos = null;

    public static void registerEvents() {
        LevelExtractionEvents.END_EXTRACTION.register(EspRenderer::extract);
        LevelRenderEvents.BEFORE_RENDER_PASS.register(EspRenderer::prepare);
        LevelRenderEvents.AFTER_RENDER_PASS.register(EspRenderer::draw);
        LevelRenderEvents.END_MAIN.register(context -> STAGED_BUFFER.endFrame());
    }

    private static void extract(LevelExtractionContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            extractedBoxes = List.of();
            return;
        }

        List<BoxState> boxes = new ArrayList<>();
        for (OverlayState.Highlight h : OverlayState.highlights()) {
            float r = ((h.color.rgb >> 16) & 0xFF) / 255f;
            float g = ((h.color.rgb >> 8) & 0xFF) / 255f;
            float b = (h.color.rgb & 0xFF) / 255f;
            for (BlockPos p : h.blocks) boxes.add(new BoxState(p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1, r, g, b, 0.9f));
        }

        List<BarSpec> bars = new ArrayList<>();

        extractedBoxes = boxes;
        extractedBars = bars;
    }

    private static void prepare(LevelTerrainRenderContext context) {
        pendingDraw = null;
        List<BoxState> boxes = extractedBoxes;
        List<BarSpec> bars = extractedBars;
        if (boxes.isEmpty() && bars.isEmpty()) return;

        RenderPipeline pipeline = HIGHLIGHT_PIPELINE;
        VertexFormat formatBinding = pipeline.getVertexFormatBinding(0);
        if (formatBinding == null) return;

        PrimitiveTopology primitive = pipeline.getPrimitiveTopology();
        StagedVertexBuffer.Draw draw = STAGED_BUFFER.appendDraw(formatBinding, primitive,
                primitive == PrimitiveTopology.QUADS ? RenderSystem.getProjectionType().vertexSorting() : null);

        Vec3 camera = context.levelState().cameraRenderState.pos;
        Quaternionf cameraOrientation = context.levelState().cameraRenderState.orientation;
        lastCameraPos = camera;

        VertexConsumer builder = STAGED_BUFFER.getVertexBuilder(draw);
        Matrix4fc positionMatrix = new Matrix4f().translate((float) -camera.x, (float) -camera.y, (float) -camera.z);

        int budget = 40000;
        for (BoxState b : boxes) {
            if (budget < 200) break;
            budget -= renderGlowFrame(positionMatrix, builder,
                    (float) b.minX(), (float) b.minY(), (float) b.minZ(),
                    (float) b.maxX(), (float) b.maxY(), (float) b.maxZ(),
                    b.r(), b.g(), b.b());
        }

        if (!bars.isEmpty()) {
            Vector3f right = cameraOrientation.transform(new Vector3f(1, 0, 0));
            Vector3f up = cameraOrientation.transform(new Vector3f(0, 1, 0));
            for (BarSpec bar : bars) {
                renderBillboardBar(positionMatrix, builder, bar.center(), right, up, bar.progress());
            }
        }

        STAGED_BUFFER.upload();
        pendingDraw = draw;
    }

    private static int renderGlowFrame(Matrix4fc m, VertexConsumer buf,
                                        float x0, float y0, float z0, float x1, float y1, float z1,
                                        float r, float g, float b) {
        float e = 0.004f, t = 0.04f;
        x0 -= e; y0 -= e; z0 -= e; x1 += e; y1 += e; z1 += e;
        int used = 0;
        for (int yy = 0; yy < 2; yy++) {
            float ya = yy == 0 ? y0 : y1 - t, yb = yy == 0 ? y0 + t : y1;
            for (int zz = 0; zz < 2; zz++) {
                float za = zz == 0 ? z0 : z1 - t, zb = zz == 0 ? z0 + t : z1;
                renderFilledBox(m, buf, x0, ya, za, x1, yb, zb, r, g, b, 0.9f, 0b110011);
                used += 16;
            }
        }
        for (int xx = 0; xx < 2; xx++) {
            float xa = xx == 0 ? x0 : x1 - t, xb = xx == 0 ? x0 + t : x1;
            for (int zz = 0; zz < 2; zz++) {
                float za = zz == 0 ? z0 : z1 - t, zb = zz == 0 ? z0 + t : z1;
                renderFilledBox(m, buf, xa, y0, za, xb, y1, zb, r, g, b, 0.9f, 0b001111);
                used += 16;
            }
        }
        for (int xx = 0; xx < 2; xx++) {
            float xa = xx == 0 ? x0 : x1 - t, xb = xx == 0 ? x0 + t : x1;
            for (int yy = 0; yy < 2; yy++) {
                float ya = yy == 0 ? y0 : y1 - t, yb = yy == 0 ? y0 + t : y1;
                renderFilledBox(m, buf, xa, ya, z0, xb, yb, z1, r, g, b, 0.9f, 0b111100);
                used += 16;
            }
        }
        return used;
    }

    private static void renderFilledBox(Matrix4fc positionMatrix, VertexConsumer buffer,
                                         float minX, float minY, float minZ, float maxX, float maxY, float maxZ,
                                         float red, float green, float blue, float alpha, int mask) {
        if ((mask & 1) != 0) {
        buffer.addVertex(positionMatrix, minX, minY, maxZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, minY, maxZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, maxY, maxZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, minX, maxY, maxZ).setColor(red, green, blue, alpha);
        }
        if ((mask & 2) != 0) {
        buffer.addVertex(positionMatrix, maxX, minY, minZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, minX, minY, minZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, minX, maxY, minZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, maxY, minZ).setColor(red, green, blue, alpha);
        }
        if ((mask & 4) != 0) {
        buffer.addVertex(positionMatrix, minX, minY, minZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, minX, minY, maxZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, minX, maxY, maxZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, minX, maxY, minZ).setColor(red, green, blue, alpha);
        }
        if ((mask & 8) != 0) {
        buffer.addVertex(positionMatrix, maxX, minY, maxZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, minY, minZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, maxY, minZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, maxY, maxZ).setColor(red, green, blue, alpha);
        }
        if ((mask & 16) != 0) {
        buffer.addVertex(positionMatrix, minX, maxY, maxZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, maxY, maxZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, maxY, minZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, minX, maxY, minZ).setColor(red, green, blue, alpha);
        }
        if ((mask & 32) != 0) {
        buffer.addVertex(positionMatrix, minX, minY, minZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, minY, minZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, maxX, minY, maxZ).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, minX, minY, maxZ).setColor(red, green, blue, alpha);
        }
    }

    private static final long COOLDOWN_TICKS = 6000;

    private static void renderBillboardBar(Matrix4fc positionMatrix, VertexConsumer buffer, Vec3 center,
                                            Vector3f right, Vector3f up, float progress) {
        float halfWidth = 0.4f;
        float halfHeight = 0.05f;

        renderBillboardQuad(positionMatrix, buffer, center, right, up, halfWidth, halfHeight, 0.05f, 0.05f, 0.05f, 0.6f);

        float fillHalfWidth = halfWidth * progress;
        Vector3f fillCenter = new Vector3f((float) center.x, (float) center.y, (float) center.z)
                .sub(right.x * (halfWidth - fillHalfWidth), right.y * (halfWidth - fillHalfWidth), right.z * (halfWidth - fillHalfWidth));
        float r = 1f - 0.8f * progress;
        float g = 0.55f + 0.45f * progress;
        float b = 0.1f + 0.1f * progress;
        renderBillboardQuad(positionMatrix, buffer, new Vec3(fillCenter.x, fillCenter.y, fillCenter.z),
                right, up, Math.max(0.001f, fillHalfWidth), halfHeight, r, g, b, 0.85f);
    }

    private static void renderBillboardQuad(Matrix4fc positionMatrix, VertexConsumer buffer, Vec3 center,
                                             Vector3f right, Vector3f up, float halfWidth, float halfHeight,
                                             float red, float green, float blue, float alpha) {
        float cx = (float) center.x, cy = (float) center.y, cz = (float) center.z;
        float rx = right.x * halfWidth, ry = right.y * halfWidth, rz = right.z * halfWidth;
        float ux = up.x * halfHeight, uy = up.y * halfHeight, uz = up.z * halfHeight;

        buffer.addVertex(positionMatrix, cx - rx - ux, cy - ry - uy, cz - rz - uz).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, cx + rx - ux, cy + ry - uy, cz + rz - uz).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, cx + rx + ux, cy + ry + uy, cz + rz + uz).setColor(red, green, blue, alpha);
        buffer.addVertex(positionMatrix, cx - rx + ux, cy - ry + uy, cz - rz + uz).setColor(red, green, blue, alpha);
    }

    private static void draw(LevelRenderContext context) {
        if (pendingDraw == null) return;
        StagedVertexBuffer.ExecuteInfo info = STAGED_BUFFER.getExecuteInfo(pendingDraw);
        pendingDraw = null;
        if (info == null) return;

        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        RenderTarget mainTarget = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        GpuTextureView colorTexture = mainTarget.getColorTextureView();
        if (colorTexture == null) return;

        try (RenderPass renderPass = RenderSystem.getDevice()
                .createCommandEncoder()
                .createRenderPass(() -> "arsenal highlight rendering", colorTexture, Optional.empty(),
                        mainTarget.getDepthTextureView(), OptionalDouble.empty())) {
            renderPass.setPipeline(RenderSystem.getCompiledPipeline(HIGHLIGHT_PIPELINE));

            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);

            renderPass.setVertexBuffer(0, info.vertexBuffer().slice());
            renderPass.setIndexBuffer(info.indexBuffer(), info.indexType());
            renderPass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
        }
    }
}

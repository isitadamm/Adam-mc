package com.adam.wallfreecam;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.gui.Click;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class WallFreecam implements ClientModInitializer {
    private static KeyBinding menuKey;
    private static boolean espEnabled = true;
    private static boolean tracersEnabled = false;
    private static double maxRange = 256.0;
    private static final Set<String> selectedTypes = new HashSet<>();
    private static final List<String> allTypes = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.playeresp.menu", net.minecraft.client.util.InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyBinding.Category.MISC));
        Registries.ENTITY_TYPE.getIds().stream().map(Identifier::toString)
                .sorted(Comparator.naturalOrder()).forEach(allTypes::add);
        selectedTypes.add("minecraft:player");
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) client.setScreen(new EspScreen());
        });
        WorldRenderEvents.AFTER_ENTITIES.register(context -> renderEsp(context));
    }

    private static void renderEsp(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!espEnabled || client.world == null || client.player == null || selectedTypes.isEmpty()) return;
        if (context.consumers() == null || context.matrices() == null) return;

        VertexConsumer lines = context.consumers().getBuffer(RenderLayers.lines());
        var matrices = context.matrices();
        var entry = matrices.peek();
        Vec3d cameraPos = client.gameRenderer.getCamera().getCameraPos();

        for (Entity entity : client.world.getEntities()) {
            if (entity == client.player || !selectedTypes.contains(Registries.ENTITY_TYPE.getId(entity.getType()).toString())) continue;
            if (client.player.squaredDistanceTo(entity) > maxRange * maxRange) continue;

            Box worldBox = entity.getBoundingBox().expand(0.04);
            Box box = worldBox.offset(-cameraPos.x, -cameraPos.y, -cameraPos.z);
            float red = entity instanceof PlayerEntity ? 1.0f : 0.25f;
            float green = entity instanceof PlayerEntity ? 0.22f : 0.95f;
            float blue = entity instanceof PlayerEntity ? 0.72f : 1.0f;

            drawBox(lines, entry, box, red, green, blue, 0.95f);

            if (tracersEnabled) {
                Vec3d target = entity.getBoundingBox().getCenter().subtract(cameraPos);
                drawLine(lines, entry, 0, 0, 0, (float) target.x, (float) target.y, (float) target.z,
                        red, green, blue, 0.9f);
            }
        }
    }

    private static void drawBox(VertexConsumer consumer, net.minecraft.client.util.math.MatrixStack.Entry entry,
                                Box box, float r, float g, float b, float a) {
        double x1 = box.minX, y1 = box.minY, z1 = box.minZ;
        double x2 = box.maxX, y2 = box.maxY, z2 = box.maxZ;
        drawLine(consumer, entry, (float)x1,(float)y1,(float)z1,(float)x2,(float)y1,(float)z1,r,g,b,a);
        drawLine(consumer, entry, (float)x1,(float)y1,(float)z1,(float)x1,(float)y1,(float)z2,r,g,b,a);
        drawLine(consumer, entry, (float)x2,(float)y1,(float)z1,(float)x2,(float)y1,(float)z2,r,g,b,a);
        drawLine(consumer, entry, (float)x1,(float)y1,(float)z2,(float)x2,(float)y1,(float)z2,r,g,b,a);
        drawLine(consumer, entry, (float)x1,(float)y2,(float)z1,(float)x2,(float)y2,(float)z1,r,g,b,a);
        drawLine(consumer, entry, (float)x1,(float)y2,(float)z1,(float)x1,(float)y2,(float)z2,r,g,b,a);
        drawLine(consumer, entry, (float)x2,(float)y2,(float)z1,(float)x2,(float)y2,(float)z2,r,g,b,a);
        drawLine(consumer, entry, (float)x1,(float)y2,(float)z2,(float)x2,(float)y2,(float)z2,r,g,b,a);
        drawLine(consumer, entry, (float)x1,(float)y1,(float)z1,(float)x1,(float)y2,(float)z1,r,g,b,a);
        drawLine(consumer, entry, (float)x2,(float)y1,(float)z1,(float)x2,(float)y2,(float)z1,r,g,b,a);
        drawLine(consumer, entry, (float)x1,(float)y1,(float)z2,(float)x1,(float)y2,(float)z2,r,g,b,a);
        drawLine(consumer, entry, (float)x2,(float)y1,(float)z2,(float)x2,(float)y2,(float)z2,r,g,b,a);
    }

    private static void drawLine(VertexConsumer consumer, net.minecraft.client.util.math.MatrixStack.Entry entry,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 float r, float g, float b, float a) {
        consumer.vertex(entry, x1, y1, z1).color(r, g, b, a).normal(entry, 0, 1, 0);
        consumer.vertex(entry, x2, y2, z2).color(r, g, b, a).normal(entry, 0, 1, 0);
    }

    private static final class EspScreen extends Screen {
        private int scroll = 0;
        private static final int PANEL_W = 430;
        private static final int PANEL_H = 330;

        protected EspScreen() { super(Text.literal("NEXUS // ENTITY ESP")); }

        @Override
        public boolean shouldPause() { return false; }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            renderBackground(ctx, mouseX, mouseY, delta);
            int x = (width - PANEL_W) / 2;
            int y = (height - PANEL_H) / 2;
            ctx.fill(x - 2, y - 2, x + PANEL_W + 2, y + PANEL_H + 2, 0xff35d7ff);
            ctx.fill(x, y, x + PANEL_W, y + PANEL_H, 0xff101522);
            ctx.fill(x, y, x + PANEL_W, y + 52, 0xff192438);
            ctx.fill(x, y + 51, x + PANEL_W, y + 53, 0xff35d7ff);
            ctx.drawTextWithShadow(textRenderer, Text.literal("N E X U S").styled(s -> s.withColor(0xff42ddff).withBold(true)), x + 18, y + 12, 0xff42ddff);
            ctx.drawTextWithShadow(textRenderer, Text.literal("ENTITY ESP  /  CLIENT CONTROL PANEL"), x + 18, y + 29, 0xffaab8cc);
            ctx.drawTextWithShadow(textRenderer, Text.literal("RIGHT SHIFT  •  CLOSE"), x + PANEL_W - 150, y + 20, 0xff8494aa);

            int left = x + 18;
            int top = y + 68;
            drawToggle(ctx, left, top, "ENTITY HIGHLIGHT", espEnabled, "Draw outlines through walls");
            drawToggle(ctx, left + 208, top, "TRACERS", tracersEnabled, "Draw a line to each target");

            ctx.drawTextWithShadow(textRenderer, Text.literal("MAX DETECTION RANGE"), left, y + 151, 0xffdce8f7);
            ctx.drawTextWithShadow(textRenderer, Text.literal((int) maxRange + " blocks"), x + PANEL_W - 92, y + 151, 0xff42ddff);
            int barX = left, barY = y + 169, barW = PANEL_W - 36;
            ctx.fill(barX, barY, barX + barW, barY + 5, 0xff344256);
            int fill = (int) (barW * ((maxRange - 64.0) / 960.0));
            ctx.fill(barX, barY, barX + fill, barY + 5, 0xff35d7ff);
            int knob = barX + fill;
            ctx.fill(knob - 3, barY - 3, knob + 4, barY + 8, 0xffeafaff);

            ctx.drawTextWithShadow(textRenderer, Text.literal("ENTITY FILTER  •  CLICK TO SELECT"), left, y + 190, 0xffdce8f7);
            ctx.drawTextWithShadow(textRenderer, Text.literal(selectedTypes.size() + " selected"), x + PANEL_W - 94, y + 190, 0xff42ddff);
            ctx.fill(left, y + 207, x + PANEL_W - 18, y + 208, 0xff344256);

            int rowY = y + 218;
            int rows = 5;
            for (int i = 0; i < rows && i + scroll < allTypes.size(); i++) {
                String id = allTypes.get(i + scroll);
                boolean selected = selectedTypes.contains(id);
                int ry = rowY + i * 19;
                ctx.fill(left, ry - 2, x + PANEL_W - 18, ry + 15, selected ? 0xff18394a : 0xff151e2c);
                ctx.fill(left + 4, ry + 2, left + 12, ry + 10, selected ? 0xff35d7ff : 0xff526176);
                ctx.drawTextWithShadow(textRenderer, Text.literal(id), left + 20, ry + 1, selected ? 0xffe7faff : 0xffaab8cc);
            }

            ctx.fill(x, y + PANEL_H - 27, x + PANEL_W, y + PANEL_H, 0xff192438);
            ctx.drawTextWithShadow(textRenderer, Text.literal("NEXUS ESP  •  1.21.11 FABRIC"), x + 18, y + PANEL_H - 17, 0xff7f91a8);
            ctx.drawTextWithShadow(textRenderer, Text.literal("SCROLL TO BROWSE ENTITY TYPES"), x + PANEL_W - 205, y + PANEL_H - 17, 0xff42ddff);
            super.render(ctx, mouseX, mouseY, delta);
        }

        private void drawToggle(DrawContext ctx, int x, int y, String title, boolean enabled, String subtitle) {
            ctx.fill(x, y, x + 194, y + 62, 0xff182335);
            ctx.drawTextWithShadow(textRenderer, Text.literal(title), x + 9, y + 9, 0xffe7f2ff);
            ctx.drawTextWithShadow(textRenderer, Text.literal(subtitle), x + 9, y + 28, 0xff91a2b9);
            int c = enabled ? 0xff1cbd91 : 0xff48566a;
            ctx.fill(x + 151, y + 9, x + 184, y + 25, c);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(enabled ? "ON" : "OFF"), x + 167, y + 13, 0xffffffff);
        }

        @Override
        public boolean mouseClicked(Click click, boolean doubled) {
            double mouseX = click.x();
            double mouseY = click.y();
            int button = click.button();
            if (button != 0) return super.mouseClicked(click, doubled);
            int x = (width - PANEL_W) / 2, y = (height - PANEL_H) / 2;
            int top = y + 68;
            if (inside(mouseX, mouseY, x + 18, top, 194, 62)) { espEnabled = !espEnabled; return true; }
            if (inside(mouseX, mouseY, x + 226, top, 194, 62)) { tracersEnabled = !tracersEnabled; return true; }
            int barX = x + 18, barY = y + 166, barW = PANEL_W - 36;
            if (inside(mouseX, mouseY, barX, barY - 5, barW, 17)) {
                double pct = Math.max(0, Math.min(1, (mouseX - barX) / barW));
                maxRange = 64 + pct * 960;
                return true;
            }
            int listY = y + 216;
            if (inside(mouseX, mouseY, x + 18, listY, PANEL_W - 36, 97)) {
                int index = scroll + (int) ((mouseY - listY) / 19);
                if (index >= 0 && index < allTypes.size()) {
                    String id = allTypes.get(index);
                    if (!selectedTypes.remove(id)) selectedTypes.add(id);
                }
                return true;
            }
            return super.mouseClicked(click, doubled);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
            int x = (width - PANEL_W) / 2, y = (height - PANEL_H) / 2;
            if (inside(mouseX, mouseY, x + 18, y + 210, PANEL_W - 36, 105)) {
                scroll = Math.max(0, Math.min(Math.max(0, allTypes.size() - 5), scroll - (int) Math.signum(verticalAmount)));
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }

        private boolean inside(double mx, double my, int x, int y, int w, int h) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }
}

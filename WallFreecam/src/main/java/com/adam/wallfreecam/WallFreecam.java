package com.adam.wallfreecam;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class WallFreecam implements ClientModInitializer {
    private static KeyBinding toggleKey;
    private static KeyBinding fasterKey;
    private static KeyBinding upKey;
    private static KeyBinding downKey;
    private static ArmorStandEntity camera;
    private static boolean enabled;
    private static Vec3d playerStart;

    @Override
    public void onInitializeClient() {
        toggleKey = register("toggle", GLFW.GLFW_KEY_F6);
        fasterKey = register("fast", GLFW.GLFW_KEY_LEFT_CONTROL);
        upKey = register("up", GLFW.GLFW_KEY_SPACE);
        downKey = register("down", GLFW.GLFW_KEY_LEFT_SHIFT);
        ClientTickEvents.END_CLIENT_TICK.register(WallFreecam::tick);
    }

    private static KeyBinding register(String name, int key) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.wallfreecam." + name, InputUtil.Type.KEYSYM, key,
                KeyBinding.Category.MISC));
    }

    private static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;

        while (toggleKey.wasPressed()) {
            if (enabled) disable(client); else enable(client);
        }
        if (!enabled || camera == null) return;

        client.player.setPosition(playerStart);
        client.player.setVelocity(Vec3d.ZERO);
        client.player.fallDistance = 0;

        camera.setYaw(client.player.getYaw());
        camera.setPitch(client.player.getPitch());

        float yaw = client.player.getYaw();
        Vec3d forward = Vec3d.fromPolar(0, yaw).normalize();
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        Vec3d movement = Vec3d.ZERO;
        if (client.options.forwardKey.isPressed()) movement = movement.add(forward);
        if (client.options.backKey.isPressed()) movement = movement.subtract(forward);
        if (client.options.rightKey.isPressed()) movement = movement.add(right);
        if (client.options.leftKey.isPressed()) movement = movement.subtract(right);
        if (upKey.isPressed()) movement = movement.add(0, 1, 0);
        if (downKey.isPressed()) movement = movement.add(0, -1, 0);

        if (movement.lengthSquared() > 0) {
            double speed = fasterKey.isPressed() ? 1.25 : 0.35;
            camera.setPosition(camera.getPos().add(movement.normalize().multiply(speed)));
        }
    }

    private static void enable(MinecraftClient client) {
        Entity created = EntityType.ARMOR_STAND.create(client.world);
        if (!(created instanceof ArmorStandEntity stand)) return;
        camera = stand;
        playerStart = client.player.getPos();
        camera.setNoGravity(true);
        camera.noClip = true;
        camera.setInvisible(true);
        camera.setPosition(client.player.getX(), client.player.getEyeY(), client.player.getZ());
        camera.setYaw(client.player.getYaw());
        camera.setPitch(client.player.getPitch());
        client.setCameraEntity(camera);
        enabled = true;
        client.player.sendMessage(Text.literal("§aWall Freecam enabled §7(F6 to exit)"), true);
    }

    private static void disable(MinecraftClient client) {
        client.setCameraEntity(client.player);
        if (camera != null) camera.discard();
        camera = null;
        playerStart = null;
        enabled = false;
        client.player.sendMessage(Text.literal("§cWall Freecam disabled"), true);
    }
}

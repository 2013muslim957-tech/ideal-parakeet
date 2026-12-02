package com.bytecompanion.client;

import com.bytecompanion.ByteCompanionMod;
import com.bytecompanion.entity.ByteEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class ByteCompanionClient implements ClientModInitializer {
    private static KeyBinding commandKey;
    @Override public void onInitializeClient() {
        EntityRendererRegistry.register(ByteCompanionMod.BYTE, ByteRenderer::new);
        commandKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bytecompanion.commands", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R,
                "key.categories.bytecompanion"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (commandKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) client.setScreen(new ByteCommandScreen());
            }
        });
    }

    private static class ByteRenderer extends MobEntityRenderer<ByteEntity, PlayerEntityModel<ByteEntity>> {
        private static final Identifier TEXTURE = Identifier.of(ByteCompanionMod.MOD_ID, "textures/entity/byte_skin.png");
        ByteRenderer(EntityRendererFactory.Context context) {
            super(context, new PlayerEntityModel<>(context.getPart(EntityModelLayers.PLAYER), false), 0.5f);
        }
        @Override public Identifier getTexture(ByteEntity entity) { return TEXTURE; }
    }
}

package com.bytecompanion.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class ByteCommandScreen extends Screen {
    public ByteCommandScreen() { super(Text.literal("Команды Чепушило")); }
    @Override protected void init() {
        int w = 170, x = (width - w) / 2, y = height / 2 - 48;
        addDrawableChild(ButtonWidget.builder(Text.literal("Следуй за мной"), b -> send("follow")).dimensions(x,y,w,20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Стой на месте"), b -> send("stay")).dimensions(x,y+25,w,20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Режим охраны"), b -> send("guard")).dimensions(x,y+50,w,20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Добывай ресурсы"), b -> send("mine")).dimensions(x,y+75,w,20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Инвентарь"), b -> send("inventory")).dimensions(x,y+100,w,20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close()).dimensions(x,y+125,w,20).build());
    }
    private void send(String command) {
        if (client != null && client.player != null) client.player.networkHandler.sendChatCommand("byte " + command);
        close();
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, "ЧЕПУШИЛО — ПРИКАЗЫ", width/2, height/2-85, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
    @Override public boolean shouldPause() { return false; }
}

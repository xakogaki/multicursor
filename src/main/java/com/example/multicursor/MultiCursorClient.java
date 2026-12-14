package com.example.multicursor;

import com.example.multicursor.mixin.HandledScreenAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;

public class MultiCursorClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof HandledScreen<?> handled)) return;
            ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, delta) ->
                    render(handled, context, mouseX, mouseY));
            ScreenEvents.remove(screen).register(s -> DragState.reset());
        });
    }

    private static void render(HandledScreen<?> screen, DrawContext context, int mouseX, int mouseY) {
        if (!DragState.isActive(screen)) return;
        HandledScreenAccessor pos = (HandledScreenAccessor) screen;
        var textRenderer = MinecraftClient.getInstance().textRenderer;

        context.getMatrices().push();
        context.getMatrices().translate(0, 0, 500);

        int shown = 0;
        for (int id : DragState.selected()) {
            Slot slot = screen.getScreenHandler().slots.get(id);
            int sx = pos.multicursor$getX() + slot.x;
            int sy = pos.multicursor$getY() + slot.y;
            context.fill(sx, sy, sx + 16, sy + 16, 0x6040FF40);

            // カーソルの右下に6列で最大18個まで表示
            if (shown < 18) {
                int ix = mouseX + 4 + (shown % 6) * 17;
                int iy = mouseY + 4 + (shown / 6) * 17;
                context.drawItem(slot.getStack(), ix, iy);
                context.drawItemInSlot(textRenderer, slot.getStack(), ix, iy);
            }
            shown++;
        }
        if (shown > 18) {
            context.drawTextWithShadow(textRenderer, "+" + (shown - 18), mouseX + 4, mouseY + 57, 0xFFFFFF);
        }
        context.getMatrices().pop();
    }
}

package com.example.multicursor;

import com.example.multicursor.mixin.HandledScreenAccessor;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.screen.slot.Slot;

import java.util.LinkedHashSet;
import java.util.Set;

/** クライアント側: アイテムは動かさず、なぞったスロット番号だけを覚える。 */
public final class DragState {
    private static final Set<Integer> SELECTED = new LinkedHashSet<>();
    private static HandledScreen<?> active;
    private static boolean collectShulkers;
    private static double lastX, lastY;

    private DragState() {}

    public static boolean isActive(Screen screen) {
        return active != null && active == screen;
    }

    public static boolean isDragging() {
        return active != null && active == MinecraftClient.getInstance().currentScreen;
    }

    public static Set<Integer> selected() {
        return SELECTED;
    }

    public static void reset() {
        active = null;
        SELECTED.clear();
    }

    /** ドラッグを開始できたら true(クリックを他に渡さない)。 */
    public static boolean start(double x, double y) {
        reset();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getOverlay() != null || client.player == null || client.player.isSpectator()) return false;
        if (!(client.currentScreen instanceof HandledScreen<?> screen)) return false;
        if (screen instanceof CreativeInventoryScreen) return false;
        if (!screen.getScreenHandler().getCursorStack().isEmpty()) return false;

        Slot slot = slotAt(screen, x, y);
        if (slot == null) return false;

        active = screen;
        // シュルカーから始めたときだけ、シュルカー自体もまとめて運ぶ
        collectShulkers = MultiCursor.isShulker(slot.getStack());
        lastX = x;
        lastY = y;
        collect(slot);
        return true;
    }

    public static void moveTo(double x, double y) {
        if (!isDragging()) return;
        if (Screen.hasAltDown()) {
            // 速く動かしてもスロットを飛ばさないよう、前回位置との間を補間する
            int steps = Math.max(1, (int) (Math.hypot(x - lastX, y - lastY) / 8));
            for (int i = 1; i <= steps; i++) {
                Slot slot = slotAt(active, lastX + (x - lastX) * i / steps, lastY + (y - lastY) * i / steps);
                // 線の終点がシュルカーでも収集されないので、そこで放せば収納になる
                if (slot != null) collect(slot);
            }
        }
        lastX = x;
        lastY = y;
    }

    public static void release(double x, double y) {
        if (!isDragging()) {
            reset();
            return;
        }
        Slot target = slotAt(active, x, y);
        if (target != null && !SELECTED.isEmpty() && !SELECTED.contains(target.id)) {
            PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
            buf.writeVarInt(active.getScreenHandler().syncId);
            buf.writeVarInt(target.id);
            buf.writeIntArray(SELECTED.stream().mapToInt(Integer::intValue).toArray());
            ClientPlayNetworking.send(MultiCursor.MOVE_PACKET, buf);
        }
        reset();
    }

    private static void collect(Slot slot) {
        if (SELECTED.contains(slot.id)) return;
        var player = MinecraftClient.getInstance().player;
        if (!slot.hasStack() || !slot.canTakeItems(player) || !slot.canInsert(slot.getStack())) return;
        if (!collectShulkers && MultiCursor.isShulker(slot.getStack())) return;
        SELECTED.add(slot.id);
    }

    private static Slot slotAt(HandledScreen<?> screen, double x, double y) {
        return ((HandledScreenAccessor) screen).multicursor$getSlotAt(x, y);
    }
}

package com.example.multicursor.mixin;

import com.example.multicursor.DragState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 画面より手前のマウス入力で受け取る。priority を小さくして先に処理し、
 * Alt+左ドラッグ中の操作が Mouse Tweaks / Easy Shulker Boxes に届かないようにする。
 */
@Mixin(value = Mouse.class, priority = 500)
public abstract class MouseMixin {
    @Shadow private double x;
    @Shadow private double y;

    /** true の間は、左ボタンの「離す」もこのMODが受け取る。 */
    private boolean multicursor$ownsLeft;

    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void multicursor$button(long window, int button, int action, int mods, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (window != client.getWindow().getHandle()) return;

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (action == GLFW.GLFW_PRESS) {
                multicursor$ownsLeft = Screen.hasAltDown()
                        && DragState.start(multicursor$scaledX(x), multicursor$scaledY(y));
                if (multicursor$ownsLeft) ci.cancel();
            } else if (action == GLFW.GLFW_RELEASE && multicursor$ownsLeft) {
                multicursor$ownsLeft = false;
                DragState.release(multicursor$scaledX(x), multicursor$scaledY(y));
                ci.cancel();
            }
        } else if (DragState.isDragging()) {
            // ドラッグ中の右クリックはキャンセル。他のボタンも通さない
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && action == GLFW.GLFW_PRESS) DragState.reset();
            ci.cancel();
        }
    }

    @Inject(method = "onCursorPos", at = @At("HEAD"))
    private void multicursor$move(long window, double newX, double newY, CallbackInfo ci) {
        // ドラッグしていない時は座標計算もしない
        if (!DragState.isDragging() || window != MinecraftClient.getInstance().getWindow().getHandle()) return;
        DragState.moveTo(multicursor$scaledX(newX), multicursor$scaledY(newY));
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void multicursor$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (DragState.isDragging()) ci.cancel();
    }

    private static double multicursor$scaledX(double raw) {
        Window w = MinecraftClient.getInstance().getWindow();
        return raw * w.getScaledWidth() / w.getWidth();
    }

    private static double multicursor$scaledY(double raw) {
        Window w = MinecraftClient.getInstance().getWindow();
        return raw * w.getScaledHeight() / w.getHeight();
    }
}

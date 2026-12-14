package com.example.multicursor.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("x")
    int multicursor$getX();

    @Accessor("y")
    int multicursor$getY();

    @Invoker("getSlotAt")
    Slot multicursor$getSlotAt(double x, double y);
}

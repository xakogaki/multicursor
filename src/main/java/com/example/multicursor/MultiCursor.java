package com.example.multicursor;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.DefaultedList;

import java.util.LinkedHashSet;
import java.util.Set;

/** サーバー側: 実際のアイテム移動はすべてここで行う。動かせなかった分は元のスロットに残る。 */
public class MultiCursor implements ModInitializer {
    public static final Identifier MOVE_PACKET = new Identifier("multicursor", "move");

    @Override
    public void onInitialize() {
        ServerPlayNetworking.registerGlobalReceiver(MOVE_PACKET, (server, player, handler, buf, sender) -> {
            int syncId = buf.readVarInt();
            int targetId = buf.readVarInt();
            int[] sources = buf.readIntArray(256);
            server.execute(() -> move(player, syncId, targetId, sources));
        });
    }

    /** バニラのシュルカーボックス(1個)だけを収納先として扱う。 */
    public static boolean isShulker(ItemStack stack) {
        return stack.getCount() == 1
                && Block.getBlockFromItem(stack.getItem()) instanceof ShulkerBoxBlock
                && Registries.ITEM.getId(stack.getItem()).getNamespace().equals("minecraft");
    }

    private static void move(ServerPlayerEntity player, int syncId, int targetId, int[] sourceIds) {
        ScreenHandler handler = player.currentScreenHandler;
        if (handler.syncId != syncId || player.isSpectator() || !handler.canUse(player)) return;
        if (!handler.getCursorStack().isEmpty() || !valid(handler, targetId)) return;

        Set<Integer> sources = new LinkedHashSet<>();
        for (int id : sourceIds) {
            if (valid(handler, id)) sources.add(id);
        }
        if (sources.contains(targetId)) return;

        Slot target = handler.slots.get(targetId);
        if (isShulker(target.getStack())) {
            intoShulker(player, handler, target, sources);
        } else if (!target.hasStack()) {
            intoEmptySlots(player, handler, target, sources);
        }
        handler.sendContentUpdates();
    }

    private static boolean valid(ScreenHandler handler, int id) {
        return id >= 0 && id < handler.slots.size();
    }

    private static boolean canMoveFrom(ServerPlayerEntity player, Slot slot) {
        // canInsert が false の枠(クラフト結果・かまどの出力・取引結果など)は対象外
        return slot.hasStack() && slot.canTakeItems(player) && slot.canInsert(slot.getStack());
    }

    private static void intoEmptySlots(ServerPlayerEntity player, ScreenHandler handler,
                                       Slot target, Set<Integer> sources) {
        int next = target.id;
        for (int id : sources) {
            Slot source = handler.slots.get(id);
            if (!canMoveFrom(player, source)) continue;

            for (int i = next; i < handler.slots.size(); i++) {
                Slot dest = handler.slots.get(i);
                if (dest.inventory != target.inventory || sources.contains(i)) continue;
                // 防具・オフハンド枠には自動で流し込まない(直接放した場合は除く)
                if (dest != target && dest.inventory instanceof PlayerInventory && dest.getIndex() >= 36) continue;
                if (dest.hasStack() || !dest.isEnabled() || !dest.canInsert(source.getStack())) continue;

                int count = Math.min(source.getStack().getCount(), dest.getMaxItemCount(source.getStack()));
                ItemStack taken = source.takeStack(count);
                source.onTakeItem(player, taken);
                dest.setStack(taken);
                dest.markDirty();
                next = i + 1;
                break;
            }
        }
    }

    private static void intoShulker(ServerPlayerEntity player, ScreenHandler handler,
                                    Slot target, Set<Integer> sources) {
        if (!target.canTakeItems(player)) return;
        ItemStack box = target.getStack();
        NbtCompound tag = box.getSubNbt("BlockEntityTag");
        // 未生成の戦利品ボックスや鍵付きは触らない
        if (tag != null && (tag.contains("LootTable") || tag.contains("Lock"))) return;

        DefaultedList<ItemStack> contents = DefaultedList.ofSize(27, ItemStack.EMPTY);
        if (tag != null) Inventories.readNbt(tag, contents);
        boolean changed = false;

        for (int id : sources) {
            Slot source = handler.slots.get(id);
            if (!canMoveFrom(player, source) || !source.getStack().getItem().canBeNested()) continue;

            ItemStack rest = source.getStack().copy();
            int before = rest.getCount();
            insert(contents, rest);
            int moved = before - rest.getCount();
            if (moved == 0) continue;

            changed = true;
            ItemStack taken = source.takeStack(moved);
            source.onTakeItem(player, taken);
            source.markDirty();
        }
        if (!changed) return;
        // NBTの書き込みは全部入れ終わってから1回だけ
        Inventories.writeNbt(box.getOrCreateSubNbt("BlockEntityTag"), contents);
        target.markDirty();
    }

    /** stack を contents に入れ、入った分だけ stack を減らす。 */
    private static void insert(DefaultedList<ItemStack> contents, ItemStack stack) {
        for (ItemStack existing : contents) {
            if (stack.isEmpty()) return;
            if (!existing.isEmpty() && ItemStack.canCombine(existing, stack)) {
                int n = Math.min(stack.getCount(), existing.getMaxCount() - existing.getCount());
                if (n > 0) {
                    existing.increment(n);
                    stack.decrement(n);
                }
            }
        }
        for (int i = 0; i < contents.size() && !stack.isEmpty(); i++) {
            if (contents.get(i).isEmpty()) {
                contents.set(i, stack.split(stack.getMaxCount()));
            }
        }
    }
}

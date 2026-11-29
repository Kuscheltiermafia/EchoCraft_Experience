package club.selbsthilfe.kuscheltiermafia.servermod;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

public class CosmeticMenuV2 extends AbstractContainerMenu {
    private final ServerPlayer player;
    private final SimpleContainer container;
    private final HashMap<String, Boolean> entries;
    private final List<String> keys;
    private final EquippedStateUpdater updateEquippedState;
    private final HashMap<ServerPlayer, Boolean> soulTrailsMovementOnly;
    private final int cosmeticsPerPage;
    private final boolean hasMultiplePages;
    private final int menuSize;
    private int page;

    @FunctionalInterface
    public interface EquippedStateUpdater {
        boolean update(ServerPlayer player, String key, boolean equipped);
    }

    public CosmeticMenuV2(int syncId, Inventory inventory, ServerPlayer player, HashMap<String, Boolean> entries,
                          int cosmeticsPerPage, EquippedStateUpdater updateEquippedState,
                          HashMap<ServerPlayer, Boolean> soulTrailsMovementOnly) {
        super(entries.size() > cosmeticsPerPage ? MenuType.GENERIC_9x4 : MenuType.GENERIC_9x3, syncId);
        this.player = player;
        this.hasMultiplePages = entries.size() > cosmeticsPerPage;
        this.menuSize = hasMultiplePages ? cosmeticsPerPage + 9 : cosmeticsPerPage;
        this.container = new SimpleContainer(menuSize);
        this.entries = entries;
        this.cosmeticsPerPage = cosmeticsPerPage;
        this.updateEquippedState = updateEquippedState;
        this.soulTrailsMovementOnly = soulTrailsMovementOnly;
        List<String> keys = new ArrayList<>(entries.keySet());
        Collections.sort(keys);
        this.keys = keys;
        container.startOpen(player);
        for (int row = 0; row < menuSize / 9; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(container, column + row * 9, 8 + column * 18, 18 + row * 18));
            }
        }
        addStandardInventorySlots(inventory, 8, hasMultiplePages ? 103 : 85);
        refreshItems();
    }

    private void refreshItems() {
        int start = page * cosmeticsPerPage;
        for (int slot = 0; slot < cosmeticsPerPage; slot++) {
            if (start + slot >= keys.size()) {
                slots.get(slot).set(ItemStack.EMPTY);
                continue;
            }
            String key = keys.get(start + slot);
            boolean equipped = Boolean.TRUE.equals(entries.get(key));
            ItemStack stack = new ItemStack(itemFor(key));
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(displayName(key)).append(
                    Component.translatableWithFallback(equipped ? "servermod.cosmetic.status.active" : "servermod.cosmetic.status.inactive",
                            equipped ? " (Aktiv)" : " (Deaktiviert)"))
                    .withStyle(equipped ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            if ("soultrails".equals(key)) {
                boolean movementOnly = Boolean.TRUE.equals(soulTrailsMovementOnly.get(player));
                stack.set(DataComponents.LORE, new ItemLore(List.of(
                        Component.translatableWithFallback(
                                movementOnly ? "servermod.cosmetic.soultrails.movement_only.on" : "servermod.cosmetic.soultrails.movement_only.off",
                                movementOnly ? "Rechtsklick: Nur bei Bewegung (An)" : "Rechtsklick: Nur bei Bewegung (Aus)")
                                .withStyle(ChatFormatting.GRAY))));
            }
            slots.get(slot).set(stack);
        }
        if (hasMultiplePages) {
            slots.get(cosmeticsPerPage).set(page > 0
                    ? pageItem(Items.ARROW, "servermod.cosmetic.page.previous", "Vorherige Seite") : ItemStack.EMPTY);
            slots.get(cosmeticsPerPage + 4).set(pageItem(Items.PAPER, "servermod.cosmetic.page.number",
                    "Seite %s/%s", page + 1, pageCount()));
            slots.get(cosmeticsPerPage + 8).set(page + 1 < pageCount()
                    ? pageItem(Items.ARROW, "servermod.cosmetic.page.next", "Nächste Seite") : ItemStack.EMPTY);
        }
    }

    private int pageCount() {
        return (keys.size() + cosmeticsPerPage - 1) / cosmeticsPerPage;
    }

    private static ItemStack pageItem(Item item, String key, String fallback, Object... arguments) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.translatableWithFallback(key, fallback, arguments)
                .withStyle(ChatFormatting.YELLOW));
        return stack;
    }

    @Override
    public void clicked(int slot, int button, ContainerInput clickType, Player clickedBy) {
        if (hasMultiplePages && slot >= cosmeticsPerPage && slot < menuSize) {
            if (clickType == ContainerInput.PICKUP && button == CONTAINER_CLICK_PRIMARY) {
                if (slot == cosmeticsPerPage && page > 0) page--;
                else if (slot == cosmeticsPerPage + 8 && page + 1 < pageCount()) page++;
                else return;
                refreshItems();
                broadcastChanges();
            }
            return;
        }
        if (slot >= 0 && slot < cosmeticsPerPage) {
            int index = page * cosmeticsPerPage + slot;
            if (index >= keys.size() || clickType != ContainerInput.PICKUP) return;
            String key = keys.get(index);
            if (button == CONTAINER_CLICK_PRIMARY) {
                boolean equipped = !Boolean.TRUE.equals(entries.get(key));
                if (updateEquippedState.update(player, key, equipped)) {
                    refreshItems();
                    broadcastChanges();
                }
            } else if (button == CONTAINER_CLICK_SECONDARY && "soultrails".equals(key)) {
                soulTrailsMovementOnly.put(player, !Boolean.TRUE.equals(soulTrailsMovementOnly.get(player)));
                refreshItems();
                broadcastChanges();
            }
            return;
        }
        super.clicked(slot, button, clickType, clickedBy);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player == this.player && player.isAlive();
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    private static Item itemFor(String key) {
        return "soultrails".equals(key) ? Items.SOUL_SOIL : Items.PAPER;
    }

    private static String displayName(String key) {
        return "soultrails".equals(key) ? "Soul Trails" : key;
    }
}

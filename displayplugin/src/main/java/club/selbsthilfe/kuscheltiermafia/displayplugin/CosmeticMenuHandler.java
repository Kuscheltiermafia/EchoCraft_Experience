package club.selbsthilfe.kuscheltiermafia.displayplugin;

import club.selbsthilfe.kuscheltiermafia.CosmeticRepository;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;
import java.util.*;

public class CosmeticMenuHandler implements Listener {
    private static final int MENU_SIZE = 27;
    private static final int PAGED_MENU_SIZE = 36;
    private static final int PREVIOUS_PAGE_SLOT = 27;
    private static final int PAGE_NUMBER_SLOT = 31;
    private static final int NEXT_PAGE_SLOT = 35;

    private final JavaPlugin plugin;
    private final CosmeticRepository cosmeticRepository;
    private final HashMap<UUID, CosmeticManager> cosmeticManagers;

    public CosmeticMenuHandler(JavaPlugin plugin, CosmeticRepository cosmeticRepository,
                               HashMap<UUID, CosmeticManager> cosmeticManagers) {
        this.plugin = plugin;
        this.cosmeticRepository = cosmeticRepository;
        this.cosmeticManagers = cosmeticManagers;
    }

    public void open(Player player) {
        HashMap<String, Boolean> entries;
        try {
            entries = cosmeticRepository.loadWardrobe(player.getUniqueId());
        } catch (SQLException e) {
            player.sendMessage(localized(player, Component.translatable()
                    .key("cosmetic.menu.error.load")
                    .fallback("Die Cosmetics konnten nicht geladen werden.")
                    .color(NamedTextColor.RED)
                    .build()));
            plugin.getLogger().severe("Could not load cosmetics for " + player.getName() + ": " + e.getMessage());
            return;
        }

        CosmeticManager manager = cosmeticManagers.computeIfAbsent(player.getUniqueId(), id -> new CosmeticManager(player));
        manager.cosmetics.clear();
        manager.cosmetics.putAll(entries);
        CosmeticMenuHolder holder = new CosmeticMenuHolder(manager);
        Inventory inventory = Bukkit.createInventory(holder, holder.hasMultiplePages() ? PAGED_MENU_SIZE : MENU_SIZE, localized(player, Component.translatable()
                .key("cosmetic.menu.title")
                .fallback("Cosmetics")
                .build()));
        holder.setInventory(inventory);
        refresh(inventory, holder);
        player.openInventory(inventory);
    }

    @EventHandler
    private void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getView().getTopInventory().getHolder(false) instanceof CosmeticMenuHolder holder)) return;

        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (holder.hasMultiplePages() && event.getClick() == ClickType.LEFT) {
            if (slot == PREVIOUS_PAGE_SLOT && holder.page > 0) {
                holder.page--;
                refresh(event.getView().getTopInventory(), holder);
                return;
            }
            if (slot == NEXT_PAGE_SLOT && holder.page + 1 < holder.pageCount()) {
                holder.page++;
                refresh(event.getView().getTopInventory(), holder);
                return;
            }
        }
        if (slot < 0 || slot >= MENU_SIZE || slot >= holder.visibleKeys().size()) return;

        String key = holder.visibleKeys().get(slot);
        if (event.getClick() == ClickType.RIGHT && "soultrails".equals(key)) {
            holder.manager.options.put(CosmeticManager.SOULTRAILS_MOVEMENT_ONLY,
                    !Boolean.TRUE.equals(holder.manager.options.get(CosmeticManager.SOULTRAILS_MOVEMENT_ONLY)));
            refresh(event.getView().getTopInventory(), holder);
            return;
        }
        if (event.getClick() != ClickType.LEFT) return;

        boolean equipped = !Boolean.TRUE.equals(holder.manager.cosmetics.get(key));
        try {
            if (!cosmeticRepository.updateEquippedstate(player.getUniqueId(), key, equipped)) return;
        } catch (SQLException e) {
            player.sendMessage(localized(player, Component.translatable()
                    .key("cosmetic.menu.error.save")
                    .fallback("Der Cosmetic-Status konnte nicht gespeichert werden.")
                    .color(NamedTextColor.RED)
                    .build()));
            plugin.getLogger().severe("Could not update cosmetic " + key + ": " + e.getMessage());
            return;
        }

        holder.manager.cosmetics.put(key, equipped);
        refresh(event.getView().getTopInventory(), holder);
    }

    private void refresh(Inventory inventory, CosmeticMenuHolder holder) {
        inventory.clear();
        List<String> visibleKeys = holder.visibleKeys();
        for (int slot = 0; slot < visibleKeys.size(); slot++) {
            String key = visibleKeys.get(slot);
            boolean equipped = Boolean.TRUE.equals(holder.manager.cosmetics.get(key));
            Material material = "soultrails".equals(key) ? Material.SOUL_SOIL : Material.PAPER;
            ItemStack item = new ItemStack(material);
            ItemMeta meta = item.getItemMeta();
            meta.displayName(localized(holder.manager.serverPlayer, Component.translatable()
                    .key(equipped ? "cosmetic.menu.status.active" : "cosmetic.menu.status.inactive")
                    .fallback(equipped ? "{0} (Aktiv)" : "{0} (Deaktiviert)")
                    .arguments(Component.text(displayName(key)))
                    .color(equipped ? NamedTextColor.GREEN : NamedTextColor.GRAY)
                    .build()));
            if ("soultrails".equals(key)) {
                boolean movementOnly = Boolean.TRUE.equals(holder.manager.options.get(CosmeticManager.SOULTRAILS_MOVEMENT_ONLY));
                meta.lore(List.of(localized(holder.manager.serverPlayer, Component.translatable()
                        .key(movementOnly ? "cosmetic.menu.soultrails.movement_only.on" : "cosmetic.menu.soultrails.movement_only.off")
                        .fallback(movementOnly ? "Rechtsklick: Nur bei Bewegung (An)" : "Rechtsklick: Nur bei Bewegung (Aus)")
                        .color(NamedTextColor.GRAY)
                        .build())));
            }
            item.setItemMeta(meta);
            inventory.setItem(slot, item);
        }
        if (holder.hasMultiplePages()) {
            if (holder.page > 0) inventory.setItem(PREVIOUS_PAGE_SLOT, pageItem(Material.ARROW, holder.manager.serverPlayer,
                    "cosmetic.menu.page.previous", "Vorherige Seite"));
            inventory.setItem(PAGE_NUMBER_SLOT, pageItem(Material.PAPER, holder.manager.serverPlayer,
                    "cosmetic.menu.page.number", "Seite {0}/{1}", holder.page + 1, holder.pageCount()));
            if (holder.page + 1 < holder.pageCount()) inventory.setItem(NEXT_PAGE_SLOT, pageItem(Material.ARROW, holder.manager.serverPlayer,
                    "cosmetic.menu.page.next", "Nächste Seite"));
        }
    }

    private static ItemStack pageItem(Material material, Player player, String key, String fallback, Object... arguments) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(localized(player, Component.translatable()
                .key(key).fallback(fallback)
                .arguments(Arrays.stream(arguments).map(value -> Component.text(String.valueOf(value))).toList())
                .color(NamedTextColor.YELLOW).build()));
        item.setItemMeta(meta);
        return item;
    }

    private static String displayName(String key) {
        return "soultrails".equals(key) ? "Soul Trails" : key;
    }

    private static Component localized(Player player, Component component) {
        return GlobalTranslator.render(component, player.locale());
    }

    private static final class CosmeticMenuHolder implements InventoryHolder {
        private final List<String> keys;
        private final CosmeticManager manager;
        private int page;
        private Inventory inventory;

        private CosmeticMenuHolder(CosmeticManager manager) {
            this.manager = manager;
            List<String> keys = new ArrayList<>(manager.cosmetics.keySet());
            Collections.sort(keys);
            this.keys = keys;
        }

        private boolean hasMultiplePages() {
            return keys.size() > MENU_SIZE;
        }

        private int pageCount() {
            return (keys.size() + MENU_SIZE - 1) / MENU_SIZE;
        }

        private List<String> visibleKeys() {
            int start = page * MENU_SIZE;
            return keys.subList(start, Math.min(start + MENU_SIZE, keys.size()));
        }

        private void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}

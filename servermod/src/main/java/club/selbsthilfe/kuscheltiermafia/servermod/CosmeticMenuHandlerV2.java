package club.selbsthilfe.kuscheltiermafia.servermod;

import club.selbsthilfe.kuscheltiermafia.CosmeticRepository;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.ChatFormatting;

import java.sql.SQLException;
import java.util.HashMap;


public class CosmeticMenuHandlerV2 {
    private static final int COSMETICS_PER_PAGE = 27;


    private final CosmeticRepository cosmeticRepository;
    private final HashMap<ServerPlayer, HashMap<String, Boolean>> cosmeticManagerV2;
    private final HashMap<ServerPlayer, Boolean> soulTrailsMovementOnly;

    public CosmeticMenuHandlerV2(CosmeticRepository cosmeticRepository, HashMap<ServerPlayer, HashMap<String, Boolean>> cosmeticManagerV2,
                                 HashMap<ServerPlayer, Boolean> soulTrailsMovementOnly) {
        this.cosmeticRepository = cosmeticRepository;
        this.cosmeticManagerV2 = cosmeticManagerV2;
        this.soulTrailsMovementOnly = soulTrailsMovementOnly;
    }

    public void open(ServerPlayer player){
        HashMap<String, Boolean> entries = loadCosmetics(player);
        if (entries == null) return;
        cosmeticManagerV2.put(player, entries);
        player.openMenu(new SimpleMenuProvider(
                (syncId, inventory, ignored) -> new CosmeticMenuV2(syncId, inventory, player, entries, COSMETICS_PER_PAGE,
                        this::updateEquippedState, soulTrailsMovementOnly),
                Component.translatableWithFallback("servermod.cosmetic.menu.title", "Cosmetics")
        ));
    }

    public HashMap<String, Boolean> loadCosmetics(ServerPlayer player) {
        try {
            return cosmeticRepository.loadWardrobe(player.getUUID());
        } catch (SQLException e) {
            player.sendSystemMessage(Component.translatableWithFallback("servermod.cosmetic.error.load", "Die Cosmetics konnten nicht geladen werden.").withStyle(ChatFormatting.RED));
            System.err.println("Could not load cosmetics for " + player.getName());
            e.printStackTrace();
        }
        return null;
    }

    private boolean updateEquippedState(ServerPlayer player, String key, boolean equipped) {
        try {
            if (!cosmeticRepository.updateEquippedstate(player.getUUID(), key, equipped)) {
                player.sendSystemMessage(Component.translatableWithFallback("servermod.cosmetic.error.save", "Der Cosmetic-Status konnte nicht gespeichert werden.").withStyle(ChatFormatting.RED));
                return false;
            }
            // The menu and the tick loop share this player's wardrobe map.
            cosmeticManagerV2.get(player).put(key, equipped);
            return true;
        } catch (SQLException e) {
            player.sendSystemMessage(Component.translatableWithFallback("servermod.cosmetic.error.save", "Der Cosmetic-Status konnte nicht gespeichert werden.").withStyle(ChatFormatting.RED));
            e.printStackTrace();
            return false;
        }
    }
}

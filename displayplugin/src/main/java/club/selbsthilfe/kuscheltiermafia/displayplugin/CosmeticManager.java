package club.selbsthilfe.kuscheltiermafia.displayplugin;

import org.bukkit.entity.Player;
import org.bukkit.Location;

import java.util.HashMap;

public class CosmeticManager {
    public static final String SOULTRAILS_MOVEMENT_ONLY = "soultrails.movement_only";
    public final Player serverPlayer;
    public final HashMap<String, Boolean> cosmetics = new HashMap<>();
    public final HashMap<String, Boolean> options = new HashMap<>();
    public Location previousPosition;

    public CosmeticManager(Player serverPlayer) {
        this.serverPlayer = serverPlayer;
    }
}

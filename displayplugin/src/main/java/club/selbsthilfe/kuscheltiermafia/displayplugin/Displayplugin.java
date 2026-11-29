package club.selbsthilfe.kuscheltiermafia.displayplugin;

import club.selbsthilfe.kuscheltiermafia.displayplugin.events.JoinEvent;
import club.selbsthilfe.kuscheltiermafia.DatabaseManager;
import club.selbsthilfe.kuscheltiermafia.CosmeticRepository;
import club.selbsthilfe.kuscheltiermafia.Configuration;
import club.selbsthilfe.kuscheltiermafia.displayplugin.events.LeftEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.UUID;

public final class Displayplugin extends JavaPlugin {

    public DatabaseManager databaseManager;
    public CosmeticRepository cosmeticRepository;
    public final HashMap<UUID, CosmeticManager> cosmeticManagers = new HashMap<>();
    @Override
    public void onEnable() {
        // Plugin startup logic
        saveDefaultConfig();
        Configuration.registerTranslations();
        databaseManager = new DatabaseManager(getConfig().getString("database.host"), getConfig().getString("database.port"), getConfig().getString("database.database"), getConfig().getString("database.username"), getConfig().getString("database.password"));
        cosmeticRepository = new CosmeticRepository(databaseManager);

        PluginManager pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(new JoinEvent(this), this);
        pluginManager.registerEvents(new LeftEvent(this), this);
        CosmeticMenuHandler cosmeticMenuHandler = new CosmeticMenuHandler(this, cosmeticRepository, cosmeticManagers);
        pluginManager.registerEvents(cosmeticMenuHandler, this);
        startCosmeticTick();

        registerCommand("cosmetics", (source, args) -> {
            if (source.getSender() instanceof Player player) {
                cosmeticMenuHandler.open(player);
            } else {
                source.getSender().sendMessage("Dieser Befehl kann nur von einem Spieler verwendet werden.");
            }
        });

        registerCommand("test", (source, args) -> {
            source.getSender().sendMessage("Hello!");
            CosmeticManager cosmeticManager = new CosmeticManager(Bukkit.getPlayer(source.getSender().getName()));
            //cosmeticManager.cosmetics.add("flame");
            cosmeticManager.cosmetics.put("soultrails", true);
            cosmeticManagers.put(Bukkit.getPlayer(source.getSender().getName()).getUniqueId(), cosmeticManager);
        });
    }

    public void startCosmeticTick(){
        new BukkitRunnable(){
            @Override
            public void run() {
                for (CosmeticManager cosmeticManager : cosmeticManagers.values()) {
                    tickEquippedCosmetics(cosmeticManager);
                }
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    public void tickEquippedCosmetics(CosmeticManager cosmeticManager) {
        Player player = cosmeticManager.serverPlayer;
        Location position = player.getLocation();
        Location previousPosition = cosmeticManager.previousPosition;
        boolean moving = previousPosition != null
                && previousPosition.getWorld().equals(position.getWorld())
                && previousPosition.distanceSquared(position) > 1.0E-4D;
        cosmeticManager.previousPosition = position;
        for (var cosmetic : cosmeticManager.cosmetics.entrySet()) {
            if ("soultrails".equals(cosmetic.getKey()) && Boolean.TRUE.equals(cosmetic.getValue())) {
                if (Boolean.TRUE.equals(cosmeticManager.options.get(CosmeticManager.SOULTRAILS_MOVEMENT_ONLY)) && !moving) return;
                if (cosmeticManager.serverPlayer.isInvisible()){
                    return;
                }else if (cosmeticManager.serverPlayer.getGameMode() == GameMode.SPECTATOR){
                    return;
                }else {
                    spawnParticles(cosmeticManager.serverPlayer, Particle.SOUL, cosmeticManager.serverPlayer.getX(), cosmeticManager.serverPlayer.getY(), cosmeticManager.serverPlayer.getZ(), 2, 0.01f, 0.005f, 0.01f, 0.02f);
                }
            }
        }
    }

    public void spawnParticles(Player player, Particle particle, double x, double y, double z, int count, float xDist, float yDist, float zDist, float speed){
        player.getWorld().spawnParticle(particle, x,y,z,count,xDist,yDist,zDist,speed);
    }

    @Override
    public void onDisable() {
        // Plugin shutdown logic
    }
}

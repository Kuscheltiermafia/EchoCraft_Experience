package club.selbsthilfe.kuscheltiermafia.servermod;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import club.selbsthilfe.kuscheltiermafia.DatabaseManager;
import club.selbsthilfe.kuscheltiermafia.CosmeticRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;

public class Servermod implements ModInitializer {
    private int ticks = 0;
    DatabaseManager databaseManager;
    private CosmeticRepository cosmeticRepository;
    private CosmeticMenuHandlerV2 cosmeticMenuHandler;

    private final HashMap<ServerPlayer, HashMap<String, Boolean>> cosmeticManagerV2 = new HashMap<>();
    private final HashMap<ServerPlayer, Boolean> soulTrailsMovementOnly = new HashMap<>();
    private final HashMap<ServerPlayer, Vec3> previousPositions = new HashMap<>();

    @Override
    public void onInitialize() {
        ConfigManager.load();

        databaseManager = new DatabaseManager(ConfigManager.config.Host , ConfigManager.config.Port, ConfigManager.config.Database, ConfigManager.config.Username, ConfigManager.config.Password);
        try (Connection connection = databaseManager.getConnection()) {
            System.out.println("Connected to PostgreSQL!");
        } catch (SQLException e) {
            System.err.println("Could not connect to PostgreSQL:");
            e.printStackTrace();
        }

        cosmeticRepository = new CosmeticRepository(databaseManager);
        cosmeticMenuHandler = new CosmeticMenuHandlerV2(cosmeticRepository, cosmeticManagerV2, soulTrailsMovementOnly);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                join(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            cosmeticManagerV2.remove(handler.player);
            soulTrailsMovementOnly.remove(handler.player);
            previousPositions.remove(handler.player);
        });

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {
                    dispatcher.register(
                            Commands.literal("cosmetics")
                                    .executes(context -> {
                                        ServerPlayer player = context.getSource().getPlayerOrException();
                                        cosmeticMenuHandler.open(player);
                                        return Command.SINGLE_SUCCESS;
                                    })
                    );
                }
        );

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var wardrobe : cosmeticManagerV2.entrySet()) {
                ServerPlayer player = wardrobe.getKey();
                Vec3 previousPosition = previousPositions.put(player, player.position());
                boolean moving = previousPosition != null && previousPosition.distanceToSqr(player.position()) > 1.0E-4D;
                tickEquippedCosmeticsV2(player, wardrobe.getValue(), moving);
            }
        });

    }

    private void join(ServerPlayer player){
        try {
            cosmeticManagerV2.put(player, cosmeticRepository.loadWardrobe(player.getUUID()));
        } catch (SQLException e) {
            System.err.println("Could not load equipped cosmetics for " + player.getName());
            e.printStackTrace();
        }
    }

    private void tickEquippedCosmeticsV2(ServerPlayer player, HashMap<String, Boolean> wardrobe, boolean moving) {
        for (var cosmetic : wardrobe.entrySet()) {
            if ("soultrails".equals(cosmetic.getKey()) && Boolean.TRUE.equals(cosmetic.getValue())) {
                if (Boolean.TRUE.equals(soulTrailsMovementOnly.get(player)) && !moving) return;
                if (player.isInvisible()) {
                    return;
                } else if (!player.gameMode().isSurvival() && !player.gameMode().isCreative()) {
                    return;
                } else {
                    spawnParticles(player, ParticleTypes.SOUL, player.getX(), player.getY(), player.getZ(), 2, 0.01f, 0.005f, 0.01f, 0.02f);
                }
            }
        }
    }




    private void spawnParticles(ServerPlayer player, SimpleParticleType particleTypes,double x, double y, double z, int count, float xDist, float yDist, float zDist, float speed) {
        ServerLevel world = (ServerLevel) player.level();

        world.sendParticles(
                particleTypes,
                x,
                y,
                z,
                count,
                xDist,
                yDist,
                zDist,
                speed
        );
    }
}

package com.ucal.astrofazzi;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.command.argument.MessageArgumentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class AstroFazziMod implements ModInitializer {
    public static final String MOD_ID = "astrofazzi";
    private static int botCounter = 0;
    private static final Map<Integer, UUID> activeBots = new HashMap<>();
    private static int tickTimer = 0;
    private static final Random random = new Random();

    @Override
    public void onInitialize() {
        // 1. Komandalar:
        // /astro_fazzi_yekəbaşları code rucalafy +<say>
        // /afyekəbaşı sil№<nomre>
        // /tpme afyekəbaşı№<nomre>
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            // Klonlama əmri
            dispatcher.register(CommandManager.literal("astro_fazzi_yekəbaşları")
                .then(CommandManager.literal("code")
                    .then(CommandManager.literal("rucalafy")
                        .then(CommandManager.argument("count", MessageArgumentType.message())
                            .executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayer();
                                if (player == null) return 0;
                                String raw = MessageArgumentType.getMessage(ctx, "count").getString().trim();
                                if (raw.startsWith("+")) {
                                    raw = raw.substring(1);
                                }
                                try {
                                    int count = Integer.parseInt(raw);
                                    if (count > 0 && count <= 50) {
                                        spawnBots(player, count);
                                        return 1;
                                    }
                                } catch (NumberFormatException ignored) {}
                                player.sendMessage(Text.literal("§cDüzgün say yazın! Məsələn: +8"), false);
                                return 0;
                            })
                        )
                    )
                )
            );

            // Silmə əmri: /afyekəbaşı sil№8
            dispatcher.register(CommandManager.literal("afyekəbaşı")
                .then(CommandManager.argument("target", MessageArgumentType.message())
                    .executes(ctx -> {
                        ServerPlayerEntity player = ctx.getSource().getPlayer();
                        if (player == null) return 0;
                        String arg = MessageArgumentType.getMessage(ctx, "target").getString().trim();
                        if (arg.startsWith("sil№")) {
                            try {
                                int num = Integer.parseInt(arg.replace("sil№", ""));
                                removeBot(player.getServerWorld(), num, player.getServer());
                                return 1;
                            } catch (NumberFormatException ignored) {}
                        }
                        player.sendMessage(Text.literal("§cİstifadə: /afyekəbaşı sil№8"), false);
                        return 0;
                    })
                )
            );

            // Yanına çağırma əmri: /tpme afyekəbaşı№8
            dispatcher.register(CommandManager.literal("tpme")
                .then(CommandManager.argument("botname", MessageArgumentType.message())
                    .executes(ctx -> {
                        ServerPlayerEntity player = ctx.getSource().getPlayer();
                        if (player == null) return 0;
                        String arg = MessageArgumentType.getMessage(ctx, "botname").getString().trim();
                        if (arg.startsWith("afyekəbaşı№")) {
                            try {
                                int num = Integer.parseInt(arg.replace("afyekəbaşı№", ""));
                                teleportBotToPlayer(player, num);
                                return 1;
                            } catch (NumberFormatException ignored) {}
                        }
                        player.sendMessage(Text.literal("§cİstifadə: /tpme afyekəbaşı№8"), false);
                        return 0;
                    })
                )
            );
        });

        // 2. Çatda Söhbət və Hərəkət Əmrləri (!gəl, !dayan, salam)
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            String text = message.getContent().getString().trim();
            String lower = text.toLowerCase();
            MinecraftServer server = sender.getServer();
            ServerWorld world = sender.getServerWorld();

            if (activeBots.isEmpty()) return;

            if (lower.contains("salam")) {
                server.execute(() -> {
                    for (Integer num : activeBots.keySet()) {
                        broadcast(server, "§b<af yekəbaşı№" + num + "> §fSalam Ucal Master! Əmrini gözləyirəm!");
                    }
                });
            } else if (lower.equals("!gəl")) {
                server.execute(() -> {
                    for (Map.Entry<Integer, UUID> entry : activeBots.entrySet()) {
                        Entity e = world.getEntity(entry.getValue());
                        if (e != null) {
                            e.teleport(world, sender.getX(), sender.getY(), sender.getZ(), java.util.Set.of(), sender.getYaw(), sender.getPitch());
                            broadcast(server, "§a<af yekəbaşı№" + entry.getKey() + "> §fYanına gəldim, Master!");
                        }
                    }
                });
            } else if (lower.equals("!dayan")) {
                server.execute(() -> {
                    for (Map.Entry<Integer, UUID> entry : activeBots.entrySet()) {
                        Entity e = world.getEntity(entry.getValue());
                        if (e instanceof ZombieEntity z) {
                            z.setAiDisabled(true);
                        }
                    }
                    broadcast(server, "§e[Ordu]: §fBütün botlar yerində dayandı!");
                });
            } else if (lower.equals("!dağıl")) {
                server.execute(() -> {
                    for (Map.Entry<Integer, UUID> entry : activeBots.entrySet()) {
                        Entity e = world.getEntity(entry.getValue());
                        if (e instanceof ZombieEntity z) {
                            z.setAiDisabled(false);
                        }
                    }
                    broadcast(server, "§a[Ordu]: §fBotlar sərbəst hərəkətə keçdi!");
                });
            }
        });

        // 3. Həmişə açıq Təhlükə Radarı və Canavarlara Hücum AI (Hər 3 saniyədən bir)
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickTimer++;
            if (tickTimer < 60) return;
            tickTimer = 0;

            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                ServerWorld world = player.getServerWorld();
                // Ölmüş/silinmiş botları təmizlə
                Iterator<Map.Entry<Integer, UUID>> it = activeBots.entrySet().iterator();
                while (it.hasNext()) {
                    Entity e = world.getEntity(it.next().getValue());
                    if (e == null || !e.isAlive()) {
                        it.remove();
                    }
                }

                if (activeBots.isEmpty()) continue;

                Box area = player.getBoundingBox().expand(14.0);
                List<HostileEntity> monsters = world.getEntitiesByClass(HostileEntity.class, area, m -> !activeBots.containsValue(m.getUuid()));

                if (!monsters.isEmpty()) {
                    HostileEntity danger = monsters.get(0);
                    // Botları düşmənə yönəlt
                    for (UUID botId : activeBots.values()) {
                        Entity botEntity = world.getEntity(botId);
                        if (botEntity instanceof ZombieEntity botZombie) {
                            botZombie.setAiDisabled(false);
                            botZombie.setTarget(danger);
                        }
                    }
                    // Təsadüfi bir bot çatda xəbər verir
                    Integer[] keys = activeBots.keySet().toArray(new Integer[0]);
                    int chosenNum = keys[random.nextInt(keys.length)];
                    String mobName = danger.getType().getName().getString();
                    broadcast(server, "§c<af yekəbaşı№" + chosenNum + "> §eDİQQƏT Ucal Master! Yaxınlıqda təhlükə var: §l" + mobName + "!");
                }
            }
        });
    }

    private void spawnBots(ServerPlayerEntity player, int count) {
        ServerWorld world = player.getServerWorld();
        MinecraftServer server = player.getServer();

        for (int i = 0; i < count; i++) {
            botCounter++;
            String botName = "af yekəbaşı№" + botCounter;
            ZombieEntity bot = new ZombieEntity(EntityType.ZOMBIE, world);
            bot.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), player.getYaw(), 0);
            bot.setCustomName(Text.literal("§b" + botName));
            bot.setCustomNameVisible(true);
            bot.setPersistent();

            // 10,000 Can və Güc
            if (bot.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH) != null) {
                bot.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(10000.0);
                bot.setHealth(10000.0f);
            }
            if (bot.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE) != null) {
                bot.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(20.0);
            }
            if (bot.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED) != null) {
                bot.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(0.32);
            }

            world.spawnEntity(bot);
            activeBots.put(botCounter, bot.getUuid());

            broadcast(server, "§e" + botName + " oyuna qoşuldu");
            broadcast(server, "§b<" + botName + "> §fSalam Ucal Master! Mən " + botCounter + "-ci klonam, əmrini gözləyirəm!");
        }
    }

    private void removeBot(ServerWorld world, int num, MinecraftServer server) {
        UUID id = activeBots.remove(num);
        if (id != null) {
            Entity e = world.getEntity(id);
            if (e != null) {
                e.discard();
            }
            broadcast(server, "§caf yekəbaşı№" + num + " oyundan çıxdı (silindi).");
        }
    }

    private void teleportBotToPlayer(ServerPlayerEntity player, int num) {
        UUID id = activeBots.get(num);
        if (id != null) {
            Entity e = player.getServerWorld().getEntity(id);
            if (e != null) {
                e.teleport(player.getServerWorld(), player.getX(), player.getY(), player.getZ(), java.util.Set.of(), player.getYaw(), player.getPitch());
                broadcast(player.getServer(), "§a<af yekəbaşı№" + num + "> §fBirbaşa yanına gəldim, Ucal Master!");
                return;
            }
        }
        player.sendMessage(Text.literal("§cBu nömrəli bot tapılmadı: af yekəbaşı№" + num), false);
    }

    private void broadcast(MinecraftServer server, String msg) {
        if (server != null) {
            server.getPlayerManager().broadcast(Text.literal(msg), false);
        }
    }
}

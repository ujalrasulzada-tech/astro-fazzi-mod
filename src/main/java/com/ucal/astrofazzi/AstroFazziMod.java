package com.ucal.astrofazzi;

import com.google.gson.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public class AstroFazziMod implements ModInitializer {
    public static class AfBotEntity extends PathAwareEntity {
        public AfBotEntity(EntityType<? extends PathAwareEntity> type, World world) { super(type, world); }
    }

    public static final EntityType<AfBotEntity> AF_BOT = Registry.register(
        Registries.ENTITY_TYPE, Identifier.of("astrofazzi", "af_bot"),
        EntityType.Builder.create(AfBotEntity::new, SpawnGroup.CREATURE).dimensions(0.6f, 1.8f).build()
    );

    private static final String GROQ_KEY = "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";
    private static final Map<Integer, UUID> BOTS = new LinkedHashMap<>();
    private static final Map<Integer, List<ItemStack>> INV = new HashMap<>();
    private static String mode = "FOLLOW";
    private static int tick = 0;

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(AF_BOT, PathAwareEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 100000.0).add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.4));

        CommandRegistrationCallback.EVENT.register((d, r, e) -> {
            d.register(CommandManager.literal("astro_fazzi_yekəbaşları").then(CommandManager.literal("code").then(CommandManager.literal("rucalafy")
                .then(CommandManager.argument("say", IntegerArgumentType.integer(1, 50)).executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                    if (p == null) return 0;
                    int count = IntegerArgumentType.getInteger(ctx, "say");
                    for (int i = 1; i <= count; i++) {
                        int id = 1; while (BOTS.containsKey(id)) id++;
                        AfBotEntity b = new AfBotEntity(AF_BOT, p.getServerWorld());
                        b.refreshPositionAndAngles(p.getX() + (i % 3) - 1, p.getY() + 1, p.getZ() + (i / 3) + 1, p.getYaw(), 0);
                        b.setCustomName(Text.literal("af yekəbaşı№" + id).formatted(Formatting.AQUA));
                        b.setCustomNameVisible(true); b.setPersistent(); b.setInvulnerable(true); b.setNoGravity(true);
                        p.getServerWorld().spawnEntity(b);
                        BOTS.put(id, b.getUuid()); INV.put(id, new ArrayList<>());
                        say(p.getServer(), id, "Salam Ucal Master! Öz skinim və real AI beynimlə hazıram!");
                    }
                    return count;
                })))));

            d.register(CommandManager.literal("afyekəbaşı").then(CommandManager.argument("act", StringArgumentType.greedyString()).executes(ctx -> {
                ServerPlayerEntity p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                String arg = StringArgumentType.getString(ctx, "act").toLowerCase();
                int id = parseId(arg);
                if (arg.contains("sil") && BOTS.containsKey(id)) {
                    AfBotEntity b = getBot(p.getServer(), id);
                    if (b != null) b.discard();
                    BOTS.remove(id); INV.remove(id);
                }
                return 1;
            })));
        });

        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            if (BOTS.isEmpty()) return;
            MinecraftServer srv = sender.getServer();
            String userText = message.getContent().getString();
            int tid = parseId(userText);
            int speakerId = (tid != -1 && BOTS.containsKey(tid)) ? tid : BOTS.keySet().iterator().next();

            CompletableFuture.runAsync(() -> {
                String aiReply = askAI(userText);
                srv.execute(() -> {
                    String cleanText = aiReply;
                    if (aiReply.contains("[FOLLOW]")) {
                        mode = "FOLLOW";
                        BOTS.forEach((id, u) -> { if (tid == -1 || id == tid) { AfBotEntity b = getBot(srv, id); if (b != null) b.teleport(sender.getServerWorld(), sender.getX() + 1, sender.getY() + 1, sender.getZ() + 1, Set.of(), sender.getYaw(), 0); }});
                        cleanText = cleanText.replace("[FOLLOW]", "");
                    }
                    if (aiReply.contains("[STAY]")) { mode = "STAY"; cleanText = cleanText.replace("[STAY]", ""); }
                    if (aiReply.contains("[DUPE]")) {
                        ItemStack h = sender.getMainHandStack();
                        if (!h.isEmpty()) { ItemStack c = h.copy(); c.setCount(h.getMaxCount()); sender.getServerWorld().spawnEntity(new ItemEntity(sender.getServerWorld(), sender.getX(), sender.getY() + 1, sender.getZ(), c)); }
                        cleanText = cleanText.replace("[DUPE]", "");
                    }
                    if (aiReply.contains("[MINE]")) {
                        List<ItemStack> list = INV.computeIfAbsent(speakerId, k -> new ArrayList<>());
                        BlockPos c = sender.getBlockPos();
                        for (int x = -3; x <= 3; x++) for (int y = 0; y <= 3; y++) for (int z = -3; z <= 3; z++) {
                            BlockPos p = c.add(x, y, z); BlockState s = sender.getServerWorld().getBlockState(p);
                            if (!s.isAir() && s.getBlock() != Blocks.BEDROCK) { list.add(new ItemStack(s.getBlock().asItem(), 1)); sender.getServerWorld().setBlockState(p, Blocks.AIR.getDefaultState()); }
                        }
                        cleanText = cleanText.replace("[MINE]", "");
                    }
                    if (aiReply.contains("[GIVE]")) {
                        for (var e : INV.entrySet()) if (tid == -1 || e.getKey() == tid) {
                            for (ItemStack s : e.getValue()) sender.getServerWorld().spawnEntity(new ItemEntity(sender.getServerWorld(), sender.getX(), sender.getY() + 1, sender.getZ(), s.copy()));
                            e.getValue().clear();
                        }
                        cleanText = cleanText.replace("[GIVE]", "");
                    }
                    if (aiReply.contains("[FOOD]")) {
                        sender.getServerWorld().spawnEntity(new ItemEntity(sender.getServerWorld(), sender.getX(), sender.getY() + 1, sender.getZ(), new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 16)));
                        cleanText = cleanText.replace("[FOOD]", "");
                    }
                    say(srv, speakerId, cleanText.trim());
                });
            });
        });
        ServerTickEvents.END_SERVER_TICK.register(srv -> {
            tick++; if (BOTS.isEmpty()) return;
            ServerPlayerEntity m = srv.getPlayerManager().getPlayerList().stream().findFirst().orElse(null);
            if (m == null) return; ServerWorld w = m.getServerWorld(); int idx = 0;
            for (var e : BOTS.entrySet()) {
                int id = e.getKey(); AfBotEntity b = getBot(srv, id); if (b == null) continue;
                b.setHealth(100000.0f); b.setInvulnerable(true); b.setNoGravity(true);
                if ("FOLLOW".equals(mode)) {
                    double tx = m.getX() + Math.cos(idx * 1.2) * 2.5, ty = m.getY() + 1.5, tz = m.getZ() + Math.sin(idx * 1.2) * 2.5;
                    double dx = tx - b.getX(), dy = ty - b.getY(), dz = tz - b.getZ(), d2 = dx*dx + dy*dy + dz*dz;
                    if (d2 > 400) b.teleport(w, tx, ty, tz, Set.of(), m.getYaw(), 0);
                    else if (d2 > 0.5) { b.setVelocity(dx * 0.25, dy * 0.25, dz * 0.25); b.velocityModified = true; }
                    else b.setVelocity(0, 0, 0);
                } else b.setVelocity(0, 0, 0);
                if (tick % 10 == 0) {
                    for (HostileEntity en : w.getEntitiesByClass(HostileEntity.class, b.getBoundingBox().expand(10.0), x -> true)) {
                        b.teleport(w, en.getX(), en.getY() + 0.5, en.getZ(), Set.of(), b.getYaw(), 0); en.kill();
                    }
                }
                idx++;
            }
        });
    }

    private static String askAI(String userMsg) {
        try {
            String sys = "Sen Minecraft oyununda Ucal Master-in sadiq, super guclu botusan. Azerbaycan dilinde qisa, semimi ve agilli cavab ver. Eger Ucal yanina gelmeyini isteyirse cavabin sonuna [FOLLOW], dayanmagini isteyirse [STAY], esyani coxaltmaq/dyup isteyirse [DUPE], etrafi qazmaq/qirmaq isteyirse [MINE], yigdigin esyalari vermek isteyirse [GIVE], acdigini veya yemek istediyini deyirse [FOOD] teqini elave et.";
            JsonObject body = new JsonObject();
            body.addProperty("model", "llama-3.3-70b-versatile");
            JsonArray msgs = new JsonArray();
            JsonObject m1 = new JsonObject(); m1.addProperty("role", "system"); m1.addProperty("content", sys); msgs.add(m1);
            JsonObject m2 = new JsonObject(); m2.addProperty("role", "user"); m2.addProperty("content", userMsg); msgs.add(m2);
            body.add("messages", msgs);

            HttpRequest req = HttpRequest.newBuilder().uri(URI.create("https://api.groq.com/openai/v1/chat/completions"))
                .header("Authorization", "Bearer " + GROQ_KEY).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();

            HttpResponse<String> res = HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString());
            JsonObject json = JsonParser.parseString(res.body()).getAsJsonObject();
            return json.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
        } catch (Exception e) { return "Baglanti xetasi oldu, Ucal Master!"; }
    }

    private static int parseId(String t) { String d = t.replaceAll("[^0-9]", ""); return d.isEmpty() ? -1 : Integer.parseInt(d); }
    private static AfBotEntity getBot(MinecraftServer s, int id) { UUID u = BOTS.get(id); if (u == null) return null; for (ServerWorld w : s.getWorlds()) if (w.getEntity(u) instanceof AfBotEntity h) return h; return null; }
    private static void say(MinecraftServer s, int id, String m) { s.getPlayerManager().broadcast(Text.literal("<af yekəbaşı№" + id + "> ").formatted(Formatting.AQUA).append(Text.literal(m).formatted(Formatting.WHITE)), false); }
}

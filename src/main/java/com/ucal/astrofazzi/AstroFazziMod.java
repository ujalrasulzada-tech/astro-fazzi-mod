package com.ucal.astrofazzi;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.*;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.*;
import java.util.*;

public class AstroFazziMod implements ModInitializer {
    private static final Map<Integer, UUID> BOTS = new LinkedHashMap<>();
    private static final Map<Integer, List<ItemStack>> INV = new HashMap<>();
    private static String mode = "FOLLOW";
    private static int tick = 0;

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((d, r, e) -> {
            d.register(CommandManager.literal("astro_fazzi_yekəbaşları").then(CommandManager.literal("code").then(CommandManager.literal("rucalafy")
                .then(CommandManager.argument("say", IntegerArgumentType.integer(1, 50)).executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                    if (p == null) return 0;
                    int count = IntegerArgumentType.getInteger(ctx, "say");
                    for (int i = 1; i <= count; i++) {
                        int id = 1; while (BOTS.containsKey(id)) id++;
                        HuskEntity b = new HuskEntity(EntityType.HUSK, p.getServerWorld());
                        b.refreshPositionAndAngles(p.getX() + (i % 3) - 1, p.getY() + 1, p.getZ() + (i / 3) + 1, p.getYaw(), 0);
                        b.setCustomName(Text.literal("af yekəbaşı№" + id).formatted(Formatting.AQUA));
                        b.setCustomNameVisible(true); b.setPersistent(); b.setInvulnerable(true); b.setNoGravity(true);
                        if (b.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH) != null) {
                            b.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(100000.0);
                            b.setHealth(100000.0f);
                        }
                        p.getServerWorld().spawnEntity(b);
                        BOTS.put(id, b.getUuid()); INV.put(id, new ArrayList<>());
                        say(p.getServer(), id, "Salam Ucal Master! Uçuram, ölümsüzəm, X-Ray və dyup hazırdır!");
                    }
                    return count;
                })))));

            d.register(CommandManager.literal("afyekəbaşı").then(CommandManager.argument("act", StringArgumentType.greedyString()).executes(ctx -> {
                ServerPlayerEntity p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                String arg = StringArgumentType.getString(ctx, "act").toLowerCase();
                int id = parseId(arg);
                if (arg.contains("sil") && BOTS.containsKey(id)) {
                    HuskEntity b = getBot(p.getServer(), id);
                    if (b != null) b.discard();
                    BOTS.remove(id); INV.remove(id);
                    p.getServer().getPlayerManager().broadcast(Text.literal("af yekəbaşı№" + id + " çıxdı").formatted(Formatting.YELLOW), false);
                }
                return 1;
            })));
        });

        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            MinecraftServer srv = sender.getServer();
            ServerWorld w = sender.getServerWorld();
            String msg = message.getContent().getString().toLowerCase(Locale.ROOT);
            int tid = parseId(msg);

            if (msg.contains("gəl bura") || msg.contains("gel bura") || msg.contains("yanıma") || msg.contains("tp")) {
                mode = "FOLLOW";
                BOTS.forEach((id, u) -> { if (tid == -1 || id == tid) { HuskEntity b = getBot(srv, id); if (b != null) b.teleport(w, sender.getX() + 1, sender.getY() + 1, sender.getZ() + 1, Set.of(), sender.getYaw(), 0); }});
                reply(srv, tid, "Uçub gəldik yanına, Ucal Master!");
            } else if (msg.contains("dayan") || msg.contains("dur")) {
                mode = "STAY"; reply(srv, tid, "Havada dayandıq, Ucal Master!");
            } else if (msg.contains("dyup") || msg.contains("çoxalt")) {
                ItemStack h = sender.getMainHandStack();
                if (!h.isEmpty()) { ItemStack c = h.copy(); c.setCount(h.getMaxCount()); w.spawnEntity(new ItemEntity(w, sender.getX(), sender.getY() + 1, sender.getZ(), c)); reply(srv, tid, "Əlindəkini dyup etdim!"); }
                else reply(srv, tid, "Əlinə əşya götür, Ucal Master!");
            } else if (msg.contains("xray") || msg.contains("x-ray") || msg.contains("almaz") || msg.contains("tap")) {
                BlockPos c = sender.getBlockPos(); List<String> f = new ArrayList<>();
                for (int x = -15; x <= 15 && f.size() < 5; x++)
                    for (int y = -15; y <= 15 && f.size() < 5; y++)
                        for (int z = -15; z <= 15 && f.size() < 5; z++) {
                            Block b = w.getBlockState(c.add(x, y, z)).getBlock();
                            if (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE || b == Blocks.GOLD_ORE || b == Blocks.IRON_ORE || b == Blocks.ANCIENT_DEBRIS)
                                f.add(b.getName().getString() + " [" + (c.getX()+x) + "," + (c.getY()+y) + "," + (c.getZ()+z) + "]");
                        }
                reply(srv, tid, f.isEmpty() ? "15 blok yaxınlıqda filiz yoxdur!" : "X-Ray tapdı: " + String.join(" | ", f));
            } else if (msg.contains("qaz") || msg.contains("qır")) {
                if (BOTS.isEmpty()) return;
                int bid = (tid != -1) ? tid : BOTS.keySet().iterator().next();
                List<ItemStack> list = INV.computeIfAbsent(bid, k -> new ArrayList<>());
                BlockPos c = sender.getBlockPos(); int br = 0;
                for (int x = -3; x <= 3; x++) for (int y = 0; y <= 3; y++) for (int z = -3; z <= 3; z++) {
                    BlockPos p = c.add(x, y, z); BlockState s = w.getBlockState(p);
                    if (!s.isAir() && s.getBlock() != Blocks.BEDROCK) { list.add(new ItemStack(s.getBlock().asItem(), 1)); w.setBlockState(p, Blocks.AIR.getDefaultState()); br++; }
                }
                reply(srv, bid, "1 vuruşla " + br + " blok qırıb limitsiz çantama yığdım! (Cəmi: " + list.size() + ")");
            } else if (msg.contains("əşyaları ver") || msg.contains("esyaları ver") || msg.contains("qaytar")) {
                int tot = 0;
                for (var e : INV.entrySet()) if (tid == -1 || e.getKey() == tid) {
                    for (ItemStack s : e.getValue()) { w.spawnEntity(new ItemEntity(w, sender.getX(), sender.getY() + 1, sender.getZ(), s.copy())); tot += s.getCount(); }
                    e.getValue().clear();
                }
                reply(srv, tid, "Limitsiz çantadakı bütün " + tot + " əşyanı qarşına tökdüm!");
            } else if (msg.contains("salam")) {
                reply(srv, tid, "Salam Ucal Master! Əmrini gözləyirik!");
            } else {
                reply(srv, tid, "Başa düşdüm Ucal Master: " + message.getContent().getString());
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(srv -> {
            tick++;
            if (BOTS.isEmpty()) return;
            ServerPlayerEntity m = srv.getPlayerManager().getPlayerList().stream().findFirst().orElse(null);
            if (m == null) return;
            ServerWorld w = m.getServerWorld();
            int idx = 0;
            for (var e : BOTS.entrySet()) {
                int id = e.getKey(); HuskEntity b = getBot(srv, id);
                if (b == null) continue;
                b.setHealth(100000.0f); b.setInvulnerable(true); b.setNoGravity(true);
                if ("FOLLOW".equals(mode)) {
                    double tx = m.getX() + Math.cos(idx * 1.2) * 2.5, ty = m.getY() + 1.5, tz = m.getZ() + Math.sin(idx * 1.2) * 2.5;
                    double dx = tx - b.getX(), dy = ty - b.getY(), dz = tz - b.getZ(), d2 = dx*dx + dy*dy + dz*dz;
                    if (d2 > 400) b.teleport(w, tx, ty, tz, Set.of(), m.getYaw(), 0);
                    else if (d2 > 0.5) { b.setVelocity(dx * 0.25, dy * 0.25, dz * 0.25); b.velocityModified = true; }
                    else b.setVelocity(0, 0, 0);
                } else b.setVelocity(0, 0, 0);
                if (tick % 10 == 0) {
                    for (HostileEntity en : w.getEntitiesByClass(HostileEntity.class, b.getBoundingBox().expand(10.0), x -> !(x instanceof HuskEntity h && BOTS.containsValue(h.getUuid())))) {
                        if (tick % 60 == 0) say(srv, id, "TƏHLÜKƏ! " + en.getName().getString() + " — 1 vuruşla RIP!");
                        b.teleport(w, en.getX(), en.getY() + 0.5, en.getZ(), Set.of(), b.getYaw(), 0); en.kill();
                    }
                }
                idx++;
            }
        });
    }

    private static int parseId(String t) { String d = t.replaceAll("[^0-9]", ""); return d.isEmpty() ? -1 : Integer.parseInt(d); }
    private static HuskEntity getBot(MinecraftServer s, int id) { UUID u = BOTS.get(id); if (u == null) return null; for (ServerWorld w : s.getWorlds()) if (w.getEntity(u) instanceof HuskEntity h) return h; return null; }
    private static void reply(MinecraftServer s, int tid, String r) { for (int id : BOTS.keySet()) if (tid == -1 || id == tid) { say(s, id, r); if (tid == -1) break; } }
private static void say(MinecraftServer s, int id, String m) { s.getPlayerManager().broadcast(Text.literal("<af yekəbaşı№" + id + "> ").formatted(Formatting.AQUA).append(Text.literal(m).formatted(Formatting.WHITE)), false); }
}

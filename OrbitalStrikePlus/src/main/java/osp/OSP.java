package osp;

import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public class OSP implements ModInitializer {
    public record Open() implements CustomPayload {
        public static final Id<Open> ID = new Id<>(Identifier.of("orbitalstrikeplus", "open"));
        public static final PacketCodec<RegistryByteBuf, Open> CODEC = PacketCodec.unit(new Open());
        public Id<Open> getId() { return ID; }
    }

    public record Ask() implements CustomPayload {
        public static final Id<Ask> ID = new Id<>(Identifier.of("orbitalstrikeplus", "ask"));
        public static final PacketCodec<RegistryByteBuf, Ask> CODEC = PacketCodec.unit(new Ask());
        public Id<Ask> getId() { return ID; }
    }

    record Saved(ServerWorld world, BlockPos pos, BlockState state, NbtCompound nbt) {}
    static final Map<String, Saved> DAMAGE = new LinkedHashMap<>();
    public static boolean breakBlocks = true;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("osp-break.txt");

    /** Keeps the oldest copy of each block, so repeat hits still restore the original. */
    public static void remember(ServerWorld world, List<BlockPos> positions) {
        for (BlockPos p : positions) {
            BlockState s = world.getBlockState(p);
            Extras.dirty = true;
            if (s.isAir() || s.isOf(Blocks.TNT) || s.isOf(Blocks.FIRE)) continue;
            BlockEntity be = world.getBlockEntity(p);
            DAMAGE.putIfAbsent(world.getRegistryKey().getValue() + "|" + p.asLong(),
                new Saved(world, p.toImmutable(), s,
                    be == null ? null : be.createNbtWithIdentifyingData(world.getRegistryManager())));
        }
    }

    private static int restore(ServerCommandSource src) {
        List<Saved> list = new ArrayList<>(DAMAGE.values());
        list.sort(Comparator.comparingInt(b -> b.pos().getY()));
        int flags = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
        for (Saved b : list) {
            b.world().setBlockState(b.pos(), b.state(), flags);
            if (b.nbt() != null) {
                BlockEntity be = BlockEntity.createFromNbt(b.pos(), b.state(), b.nbt(), b.world().getRegistryManager());
                if (be != null) b.world().addBlockEntity(be);
            }
        }
        for (ServerWorld w : src.getServer().getWorlds()) {
            for (var p : w.getPlayers()) {
                if (p.isSpectator() || w.isSpaceEmpty(p)) continue;
                for (int dy = 1; dy <= 384; dy++) {
                    if (w.isSpaceEmpty(p, p.getBoundingBox().offset(0, dy, 0))) {
                        p.requestTeleport(p.getX(), p.getY() + dy, p.getZ());
                        break;
                    }
                }
            }
        }
        DAMAGE.clear();
        Extras.dirty = true;
        Extras.save(src.getServer());
        src.sendFeedback(() -> Text.literal("Restored " + list.size() + " blocks"), false);
        return list.size();
    }

    private static int dump(ServerCommandSource src, com.mojang.brigadier.CommandDispatcher<ServerCommandSource> d) {
        StringBuilder out = new StringBuilder();
        for (String root : new String[]{"orbital", "oconfig"}) {
            var node = d.getRoot().getChild(root);
            if (node == null) continue;
            for (String usage : d.getAllUsage(node, src, false)) out.append(root).append(' ').append(usage).append('\n');
        }
        try { Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("osp-commands.txt"), out); }
        catch (Exception e) { return 0; }
        src.sendFeedback(() -> Text.literal("Saved config/osp-commands.txt"), false);
        return 1;
    }

    private static int setBreak(ServerCommandSource src, boolean on) {
        breakBlocks = on;
        try { Files.writeString(FILE, String.valueOf(on)); } catch (Exception ignored) {}
        src.sendFeedback(() -> Text.literal("TNT block damage: " + (on ? "ON" : "OFF")), false);
        return 1;
    }

    @Override
    public void onInitialize() {
        Extras.init();
        try { if (Files.exists(FILE)) breakBlocks = Boolean.parseBoolean(Files.readString(FILE).trim()); }
        catch (Exception ignored) {}
        PayloadTypeRegistry.playS2C().register(Open.ID, Open.CODEC);
        PayloadTypeRegistry.playS2C().register(Ask.ID, Ask.CODEC);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> DAMAGE.clear());
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
            for (String name : new String[]{"orbitalstrikeplus", "osp"}) {
                dispatcher.register(CommandManager.literal(name)
                    .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                    .then(CommandManager.literal("config").executes(c -> {
                        ServerPlayNetworking.send(c.getSource().getPlayerOrThrow(), new Open());
                        return 1;
                    }))
                    .then(CommandManager.literal("restoreorbitaldamage")
                        .executes(c -> {
                            ServerPlayNetworking.send(c.getSource().getPlayerOrThrow(), new Ask());
                            return 1;
                        })
                        .then(CommandManager.literal("yes").executes(c -> {
                            for (ServerWorld w : c.getSource().getServer().getWorlds()) {
                                w.getEntitiesByType(net.minecraft.util.TypeFilter.instanceOf(net.minecraft.entity.ItemEntity.class), e -> true)
                                    .forEach(net.minecraft.entity.Entity::discard);
                            }
                            return restore(c.getSource());
                        }))
                        .then(CommandManager.literal("no").executes(c -> restore(c.getSource()))))
                    .then(CommandManager.literal("dumpcommands").executes(c -> dump(c.getSource(), dispatcher)))
                    .then(CommandManager.literal("restoredata")
                        .then(CommandManager.literal("on").executes(c -> { Extras.setSaving(true); return 1; }))
                        .then(CommandManager.literal("off").executes(c -> { Extras.setSaving(false); return 1; }))
                        .then(CommandManager.literal("now").executes(c -> { Extras.save(c.getSource().getServer()); return 1; }))
                        .then(CommandManager.literal("clear").executes(c -> {
                            DAMAGE.clear();
                            Extras.save(c.getSource().getServer());
                            return 1;
                        })))
                    .then(CommandManager.literal("breakblocks")
                        .then(CommandManager.literal("on").executes(c -> setBreak(c.getSource(), true)))
                        .then(CommandManager.literal("off").executes(c -> setBreak(c.getSource(), false)))));
            }
        });
    }
}

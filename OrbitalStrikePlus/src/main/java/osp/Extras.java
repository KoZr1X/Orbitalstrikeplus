package osp;

import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.*;
import net.minecraft.nbt.*;
import net.minecraft.registry.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;

/** Items, creative tab and restore data saving. */
public class Extras {
    public static final String[] RODS = {"stab","nuke","railgun","wolf","wither","boss","stasis","mafia","thorns","nullTotem","stasisTotem"};
    public static final Map<Item, String> TOKENS = new LinkedHashMap<>();
    public static Item WAND;
    static boolean dirty = false;
    private static int ticks = 0;
    private static final Path OFF = FabricLoader.getInstance().getConfigDir().resolve("osp-nosave");

    private static Item item(String name) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of("orbitalstrikeplus", name));
        return Registry.register(Registries.ITEM, key, new Item(new Item.Settings().registryKey(key).maxCount(1)));
    }

    static void init() {
        WAND = item("target_wand");
        for (String type : RODS) TOKENS.put(item("rod_" + type.toLowerCase(Locale.ROOT)), type);
        Registry.register(Registries.ITEM_GROUP, Identifier.of("orbitalstrikeplus", "main"),
            FabricItemGroup.builder().icon(() -> new ItemStack(WAND))
                .displayName(Text.literal("OrbitalStrikePlus"))
                .entries((ctx, entries) -> {
                    entries.add(WAND);
                    TOKENS.keySet().forEach(entries::add);
                }).build());
        ServerLifecycleEvents.SERVER_STARTED.register(Extras::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(Extras::save);
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            if (++ticks % 100 == 0 && dirty) save(s);
        });
    }

    private static Path file(MinecraftServer s) { return s.getSavePath(WorldSavePath.ROOT).resolve("osp-restore.nbt"); }

    static void setSaving(boolean on) {
        try { if (on) Files.deleteIfExists(OFF); else Files.writeString(OFF, "off"); } catch (Exception ignored) {}
        dirty = true;
    }

    static void save(MinecraftServer server) {
        if (Files.exists(OFF)) return;
        NbtList list = new NbtList();
        for (OSP.Saved b : OSP.DAMAGE.values()) {
            NbtCompound e = new NbtCompound();
            e.putString("w", b.world().getRegistryKey().getValue().toString());
            e.putLong("p", b.pos().asLong());
            e.put("s", NbtHelper.fromBlockState(b.state()));
            if (b.nbt() != null) e.put("n", b.nbt());
            list.add(e);
        }
        NbtCompound root = new NbtCompound();
        root.put("blocks", list);
        try { NbtIo.writeCompressed(root, file(server)); dirty = false; }
        catch (Exception e) { System.err.println("OSP could not save restore data: " + e); }
    }

    static void load(MinecraftServer server) {
        if (!Files.exists(file(server))) return;
        try {
            NbtList list = NbtIo.readCompressed(file(server), NbtSizeTracker.ofUnlimitedBytes()).getListOrEmpty("blocks");
            var blocks = server.getRegistryManager().getOrThrow(RegistryKeys.BLOCK);
            for (int i = 0; i < list.size(); i++) {
                NbtCompound e = list.getCompoundOrEmpty(i);
                String id = e.getString("w").orElse("");
                BlockPos pos = BlockPos.fromLong(e.getLong("p").orElse(0L));
                for (ServerWorld w : server.getWorlds()) {
                    if (w.getRegistryKey().getValue().toString().equals(id))
                        OSP.DAMAGE.put(w.getRegistryKey().getValue() + "|" + pos.asLong(), new OSP.Saved(w, pos,
                            NbtHelper.toBlockState(blocks, e.getCompoundOrEmpty("s")), e.getCompound("n").orElse(null)));
                }
            }
        } catch (Exception e) { System.err.println("OSP could not load restore data: " + e); }
    }
}

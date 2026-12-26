package osp;

import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.particle.*;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;

/** Client side: marking targets, rod items and the preview rings. */
public class Wand {
    static final List<BlockPos> MARKS = new ArrayList<>();
    private static int ticks = 0;

    static void init() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient() || !player.getStackInHand(hand).isOf(Extras.WAND)) return ActionResult.PASS;
            BlockPos p = hit.getBlockPos().toImmutable();
            if (!MARKS.contains(p)) MARKS.add(p);
            player.sendMessage(Text.literal("Target " + MARKS.size() + ": " + p.toShortString()), true);
            return ActionResult.SUCCESS;
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            String type = Extras.TOKENS.get(player.getStackInHand(hand).getItem());
            if (!world.isClient() || type == null) return ActionResult.PASS;
            OSPClient.run("orbital give " + player.getNameForScoreboard() + " " + type);
            return ActionResult.SUCCESS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.world == null) { MARKS.clear(); return; }
            if (!BookScreen.data.preview || ++ticks % 5 != 0) return;
            ParticleEffect fx = switch (BookScreen.data.style) {
                case 1 -> ParticleTypes.FLAME;
                case 2 -> ParticleTypes.SOUL_FIRE_FLAME;
                default -> ParticleTypes.END_ROD;
            };
            int r = BookScreen.data.radius;
            for (BlockPos p : MARKS) {
                for (int i = 0; i < 48; i++) {
                    double a = i * Math.PI / 24;
                    mc.world.addParticleClient(fx, true, true, p.getX() + 0.5 + r * Math.cos(a), p.getY() + 1.2,
                        p.getZ() + 0.5 + r * Math.sin(a), 0, 0, 0);
                }
                for (int h = 1; h <= 12; h++)
                    mc.world.addParticleClient(fx, true, true, p.getX() + 0.5, p.getY() + h, p.getZ() + 0.5, 0, 0, 0);
            }
        });
    }

    static void fire(String type) {
        if (MARKS.isEmpty()) return;
        StringBuilder c = new StringBuilder(MARKS.size() == 1 ? "orbital strike" : "orbital strike sequence");
        for (BlockPos p : MARKS) c.append(' ').append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ());
        OSPClient.run(c.append(' ').append(type).toString());
        if (BookScreen.data.clearAfter) MARKS.clear();
    }
}

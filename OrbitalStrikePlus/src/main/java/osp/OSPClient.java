package osp;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;

public class OSPClient implements ClientModInitializer {
    static final Deque<String> QUEUE = new ArrayDeque<>();
    static int delay = 20, wait = 0;

    static void run(String command) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && !command.isBlank())
            send(mc, command.trim().replaceFirst("^/", ""));
    }

    private static void send(MinecraftClient mc, String cmd) {
        String other = cmd.contains(" systems ") ? cmd.replace(" systems ", " system ") : cmd.replace(" system ", " systems ");
        for (String c : new String[]{cmd, other}) {
            if (exists(mc, c)) { mc.player.networkHandler.sendChatCommand(c); return; }
        }
        mc.player.sendMessage(net.minecraft.text.Text.literal("Your Orbital+ has no command: /" + cmd), false);
    }

    private static boolean exists(MinecraftClient mc, String cmd) {
        com.mojang.brigadier.tree.CommandNode<?> node = mc.player.networkHandler.getCommandDispatcher().getRoot();
        for (String word : cmd.split(" ")) {
            com.mojang.brigadier.tree.CommandNode<?> next = node.getChild(word);
            if (next == null) {
                for (var child : node.getChildren())
                    if (child instanceof com.mojang.brigadier.tree.ArgumentCommandNode) { next = child; break; }
            }
            if (next == null) return node.getRedirect() != null || node.getChildren().isEmpty();
            node = next;
        }
        return true;
    }

    @Override
    public void onInitializeClient() {
        Wand.init();
        ClientPlayNetworking.registerGlobalReceiver(OSP.Open.ID,
            (payload, ctx) -> ctx.client().setScreen(new BookScreen()));
        ClientPlayNetworking.registerGlobalReceiver(OSP.Ask.ID, (payload, ctx) ->
            ctx.client().setScreen(new net.minecraft.client.gui.screen.ConfirmScreen(
                yes -> {
                    ctx.client().setScreen(null);
                    run("osp restoreorbitaldamage " + (yes ? "yes" : "no"));
                },
                net.minecraft.text.Text.literal("Kill all items on the ground?"),
                net.minecraft.text.Text.literal("The ground is restored either way."))));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) { QUEUE.clear(); return; }
            if (wait > 0) wait--;
            else if (!QUEUE.isEmpty()) { run(QUEUE.poll()); wait = delay; }
        });
    }
}

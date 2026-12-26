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
            mc.player.networkHandler.sendChatCommand(command.trim().replaceFirst("^/", ""));
    }

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(OSP.Open.ID,
            (payload, ctx) -> ctx.client().setScreen(new BookScreen()));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) { QUEUE.clear(); return; }
            if (wait > 0) wait--;
            else if (!QUEUE.isEmpty()) { run(QUEUE.poll()); wait = delay; }
        });
    }
}

package osp;

import com.google.gson.Gson;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class BookScreen extends Screen {
    static class Data { String[] scenes = {"", "", "", "", ""}; String[] delays = {"1", "1", "1", "1", "1"};
        boolean preview = true, clearAfter = false; int radius = 10, style = 0; }
    static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("osp-scenes.json");
    static Data data = load();
    static int page = 0;
    static final String OSC = "orbital settings systems osc ";

    private record Label(String text, int x, int y) {}
    private final List<Label> labels = new ArrayList<>();
    private int left, top;
    private String title2 = "";

    BookScreen() { super(Text.literal("OrbitalStrikePlus")); }

    static Data load() {
        try { Data d = new Gson().fromJson(Files.readString(FILE), Data.class); if (d != null) return d; }
        catch (Exception ignored) {}
        return new Data();
    }
    static void save() {
        try { Files.writeString(FILE, new Gson().toJson(data)); } catch (Exception ignored) {}
    }

    private void button(String text, int x, int y, int w, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(text), b -> action.run())
            .dimensions(left + x, top + y, w, 20).build());
    }
    private void label(String text, int x, int y) { labels.add(new Label(text, left + x, top + y)); }
    private TextFieldWidget field(String value, int x, int y, int w) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, left + x, top + y, w, 18, Text.literal("input"));
        f.setMaxLength(2000);
        f.setText(value);
        return addDrawableChild(f);
    }
    private void number(String name, String command, int y) {
        label(name, 16, y + 6);
        TextFieldWidget f = field("", 140, y + 1, 70);
        button("Set", 220, y, 60, () -> {
            if (f.getText().matches("\\d+")) OSPClient.run(command + " " + f.getText());
        });
    }
    private void choices(String command, int y, String... options) {
        int w = 268 / options.length;
        for (int i = 0; i < options.length; i++) {
            String o = options[i];
            button(o, 16 + i * w, y, w - 2, () -> OSPClient.run(command + " " + o));
        }
    }
    private void rods(String... types) {
        for (int i = 0; i < types.length; i++) {
            String t = types[i];
            button("Get " + t, 70, 40 + i * 24, 160,
                () -> OSPClient.run("orbital give " + client.player.getNameForScoreboard() + " " + t));
        }
    }

    @Override
    protected void init() {
        labels.clear();
        left = width / 2 - 150;
        top = height / 2 - 110;
        switch (page) {
            case 0 -> { title2 = "Strike Rods"; rods("stab", "nuke", "railgun"); }
            case 1 -> { title2 = "Mob Rods"; rods("wolf", "wither", "boss"); }
            case 2 -> { title2 = "Utility Rods"; rods("stasis", "mafia", "thorns", "nullTotem", "stasisTotem"); }
            case 3 -> {
                title2 = "Stab Settings";
                choices(OSC + "stab type", 40, "default", "square", "circle", "star");
                number("Depth (max 276)", OSC + "stab depth", 70);
                number("Delay", OSC + "stab delay", 96);
            }
            case 4 -> {
                title2 = "Nuke Settings";
                choices(OSC + "nuke type", 40, "default", "mushroom", "compressed", "redstone");
                number("Size (max 31)", OSC + "nuke size", 70);
                number("Delay", OSC + "nuke delay", 96);
            }
            case 5 -> {
                title2 = "Railgun and Wolf";
                number("Arrow amount", "orbital settings system railgun amount", 40);
                number("Railgun delay", "orbital settings system railgun delay", 66);
                number("Wolf amount", "orbital settings system wolf amount", 92);
                number("Wolf delay", "orbital settings system wolf delay", 118);
            }
            case 6 -> {
                title2 = "Stasis, Boss, Rod Mode";
                number("Stasis delay", "orbital settings systems stasis delay", 40);
                choices("orbital settings systems boss type", 70, "wither", "warden", "creaking");
                number("Boss amount", "orbital settings systems boss amount", 96);
                choices("oconfig rod", 126, "vanilla", "unstable");
            }
            case 7 -> {
                title2 = "World Damage";
                label("TNT breaks blocks", 16, 46);
                button("ON", 140, 40, 68, () -> OSPClient.run("osp breakblocks on"));
                button("OFF", 212, 40, 68, () -> OSPClient.run("osp breakblocks off"));
                button("Restore orbital damage", 70, 70, 160, () -> OSPClient.run("orbitalstrikeplus restoreorbitaldamage"));
                label("Performance mode", 16, 102);
                button("On", 140, 96, 68, () -> OSPClient.run("oconfig performanceMode enabled"));
                button("Off", 212, 96, 68, () -> OSPClient.run("oconfig performanceMode disabled"));
                label("Nether/End strikes", 16, 128);
                button("On", 140, 122, 68, () -> OSPClient.run(OSC + "multi-dimensional enabled"));
                button("Off", 212, 122, 68, () -> OSPClient.run(OSC + "multi-dimensional disabled"));
            }
            case 8 -> {
                title2 = "Single Strike";
                label("X Y Z", 16, 46);
                var p = client.player.getBlockPos();
                TextFieldWidget f = field(p.getX() + " " + p.getY() + " " + p.getZ(), 70, 41, 210);
                button("Fire Stab", 16, 70, 130, () -> OSPClient.run("orbital strike " + f.getText() + " stab"));
                button("Fire Nuke", 154, 70, 130, () -> OSPClient.run("orbital strike " + f.getText() + " nuke"));
            }
            case 9 -> {
                title2 = "Sequence Strike";
                label("All coordinates: x y z x y z ...", 16, 40);
                TextFieldWidget f = field("", 16, 54, 268);
                button("Stab all", 16, 80, 130, () -> OSPClient.run("orbital strike sequence " + f.getText() + " stab"));
                button("Nuke all", 154, 80, 130, () -> OSPClient.run("orbital strike sequence " + f.getText() + " nuke"));
            }
            case 10, 11, 12, 13, 14 -> {
                int n = page - 10;
                title2 = "Scene " + (n + 1);
                label("Commands, separated by ;", 16, 40);
                TextFieldWidget c = field(data.scenes[n], 16, 54, 268);
                c.setChangedListener(s -> { data.scenes[n] = s; save(); });
                label("Seconds between", 16, 86);
                TextFieldWidget d = field(data.delays[n], 140, 81, 50);
                d.setChangedListener(s -> { data.delays[n] = s; save(); });
                button("ACTION!", 16, 110, 130, () -> {
                    OSPClient.QUEUE.clear();
                    OSPClient.delay = d.getText().matches("\\d{1,4}") ? Integer.parseInt(d.getText()) * 20 : 20;
                    OSPClient.wait = 40;
                    for (String s : c.getText().split(";")) OSPClient.QUEUE.add(s);
                    close();
                });
                button("Stop", 154, 110, 130, OSPClient.QUEUE::clear);
            }
            case 15 -> {
                title2 = "Target Wand";
                label("Marked targets: " + Wand.MARKS.size(), 16, 40);
                button("Fire Stab", 16, 56, 130, () -> { Wand.fire("stab"); close(); });
                button("Fire Nuke", 154, 56, 130, () -> { Wand.fire("nuke"); close(); });
                button("Get wand", 70, 84, 160, () -> OSPClient.run("give " + client.player.getNameForScoreboard() + " orbitalstrikeplus:target_wand"));
            }
            case 16 -> {
                title2 = "Wand Settings";
                button("Clear after firing: " + (data.clearAfter ? "ON" : "OFF"), 50, 44, 200, () -> { data.clearAfter = !data.clearAfter; refresh(); });
                button("Remove last target", 50, 70, 200, () -> { if (!Wand.MARKS.isEmpty()) Wand.MARKS.remove(Wand.MARKS.size() - 1); refresh(); });
                button("Clear all targets", 50, 96, 200, () -> { Wand.MARKS.clear(); refresh(); });
            }
            case 17 -> {
                title2 = "Strike Preview";
                button("Preview: " + (data.preview ? "ON" : "OFF"), 50, 44, 200, () -> { data.preview = !data.preview; refresh(); });
                label("Ring radius: " + data.radius, 16, 82);
                button("-", 140, 76, 68, () -> { data.radius = Math.max(1, data.radius - 1); refresh(); });
                button("+", 212, 76, 68, () -> { data.radius = Math.min(31, data.radius + 1); refresh(); });
            }
            case 18 -> {
                title2 = "Preview Style";
                String[] names = {"White beam", "Fire", "Soul fire"};
                for (int i = 0; i < 3; i++) {
                    int s = i;
                    button((data.style == s ? "> " : "") + names[s], 70, 44 + s * 26, 160, () -> { data.style = s; refresh(); });
                }
            }
            default -> {
                title2 = "Restore Data";
                label("Keep after closing", 16, 46);
                button("ON", 140, 40, 68, () -> OSPClient.run("osp restoredata on"));
                button("OFF", 212, 40, 68, () -> OSPClient.run("osp restoredata off"));
                button("Save now", 70, 70, 160, () -> OSPClient.run("osp restoredata now"));
                button("Restore damage", 70, 96, 160, () -> OSPClient.run("orbitalstrikeplus restoreorbitaldamage"));
                button("Forget saved damage", 70, 122, 160, () -> OSPClient.run("osp restoredata clear"));
            }
        }
        button("<", 16, 190, 40, () -> turn(-1));
        button(">", 244, 190, 40, () -> turn(1));
    }

    private void refresh() { save(); clearAndInit(); }

    private void turn(int by) {
        page = Math.floorMod(page + by, 20);
        clearAndInit();
    }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0xA0000000);
        g.fillGradient(left - 4, top - 4, left + 304, top + 220, 0xFF00E5FF, 0xFFB000FF);
        g.fillGradient(left, top, left + 300, top + 216, 0xFF151229, 0xFF07060F);
        int pulse = 120 + (int) (100 * Math.sin(System.currentTimeMillis() / 300.0));
        g.fill(left + 20, top + 32, left + 280, top + 33, pulse << 24 | 0x00E5FF);
        g.drawCenteredTextWithShadow(textRenderer, "✦ ORBITALSTRIKE+ ✦", left + 150, top + 8, 0xFF00E5FF);
        g.drawCenteredTextWithShadow(textRenderer, title2, left + 150, top + 20, 0xFFD9A8FF);
        g.drawCenteredTextWithShadow(textRenderer, "Page " + (page + 1) + " / 20", left + 150, top + 196, 0xFF9A96B8);
        for (Label l : labels) g.drawTextWithShadow(textRenderer, l.text(), l.x(), l.y(), 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() { return false; }
}

package dev.feintclient.client;

import java.util.*;
import java.nio.file.Files;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphics;

public final class VisualOptions extends Screen {
    static final Map<String,String> values = new HashMap<>();
    private static final Map<String,List<String>> presets = Map.ofEntries(
        Map.entry("korblox", List.of("Right", "Left", "Both", "Headless only", "Spike only")),
        Map.entry("self_visuals", List.of("Prism and comets", "Prism", "Comets")),
        Map.entry("stretched_res", List.of("1.33", "1.50", "1.78", "2.00")),
        Map.entry("zoom", List.of("4", "2", "8", "12")),
        Map.entry("custom_sky", List.of("Feint", "Nebula", "Ocean")),
        Map.entry("particles", List.of("Sparkles and comets", "Sparkles", "Comets", "Ash")),
        Map.entry("chams", List.of("Ruby", "Ice", "Prism")),
        Map.entry("hide_armour", List.of("Self", "Everyone")),
        Map.entry("jump_fx", List.of("Both", "Jump", "Land")),
        Map.entry("kill_fx", List.of("Soul burst", "Firework", "Lightning sparks")),
        Map.entry("hud", List.of("Full", "Performance", "Equipment", "Modules")));
    private static final Map<String,String> fields = Map.of("name_changer","Display name", "skin_changer","Skin filename or online player", "appearance","Online player");
    final Screen parent;
    final ClientSettings.Module module;
    VisualOptions(Screen parent, ClientSettings.Module module) {
        super(Component.literal(module.name())); this.parent = parent; this.module = module;
    }
    static void load(Properties p) {
        for (String k : p.stringPropertyNames()) if (k.startsWith("visual.")) values.put(k.substring(7),p.getProperty(k));
    }
    public static String get(String id) {
        var choices = presets.get(id);
        String value = values.getOrDefault(id, id.equals("name_changer") ? "Feint" : "");
        return choices == null || choices.contains(value) ? value : choices.getFirst();
    }
    static boolean configurable(String id) { return presets.containsKey(id) || fields.containsKey(id); }
    /** The preset choices for a module, or null when it has none. */
    public static List<String> presets(String id) { return presets.get(id); }
    /** The label of a module's text field, or null when it has none. */
    public static String field(String id) { return fields.get(id); }
    public static void set(String id, String value) { values.put(id, value); ClientSettings.save(); }
    @Override protected void init() {
        int x = width / 2 - 95, y = height / 2;
        String id = module.id();
        if (fields.containsKey(id)) {
            var field = new EditBox(font,x,y-10,190,20,Component.literal(fields.get(id)));
            field.setMaxLength(80); field.setValue(get(id)); addRenderableWidget(field);
            addRenderableWidget(new FeintButton(x,y+17,190,20,Component.literal("Save"), b -> {
                values.put(id,field.getValue().trim()); ClientSettings.save(); onClose();
            }));
        } else {
            addRenderableWidget(new FeintButton(x,y-10,190,20,Component.literal(get(id)), b -> {
                var choices=presets.get(id);
                values.put(id, choices.get((choices.indexOf(get(id))+1)%choices.size()));
                ClientSettings.save(); rebuildWidgets();
            }));
        }
        addRenderableWidget(new FeintButton(x,y+42,190,20,Component.literal("Back"), b -> onClose()));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        g.fill(0,0,width,height,0xff080809);
        g.drawCenteredString(font,title,width/2,height/2-48,0xffffffff);
        g.drawCenteredString(font,fields.getOrDefault(module.id(),"Select a preset"),width/2,height/2-29,0xffaaaab2);
        if (module.id().equals("skin_changer")) g.drawCenteredString(font,"PNG files go in config/feint-skins",width/2,height/2+70,0xffaaaab2);
        super.render(g,mx,my,dt);
    }
    @Override public void onClose() { minecraft.setScreen(parent); }
}

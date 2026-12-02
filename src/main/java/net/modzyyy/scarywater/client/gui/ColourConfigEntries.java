package net.modzyyy.scarywater.client.gui;

import net.minecraft.client.gui.components.EditBox;
import net.neoforged.neoforge.client.gui.ConfigurationScreen.ConfigurationSectionScreen.Context;
import net.neoforged.neoforge.client.gui.ConfigurationScreen.ConfigurationSectionScreen.Element;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

public final class ColourConfigEntries {
    private static final Set<String> COLOUR_KEYS = Set.of("staminaColor", "shallowWaterColor", "deepWaterColor");

    private ColourConfigEntries() {
    }

    @Nullable
    public static Element filter(Context context, String key, @Nullable Element original) {
        if (original == null || !COLOUR_KEYS.contains(key) || !(original.widget() instanceof EditBox box)) {
            return original;
        }

        return new Element(original.name(), original.tooltip(), new ColourField(box, original.name()), original.undoable());
    }
}

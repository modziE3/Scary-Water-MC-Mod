package net.modzyyy.scarywater;

import net.modzyyy.scarywater.client.gui.ColourConfigEntries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = ScaryWater.MODID, dist = Dist.CLIENT)
public class ScaryWaterClientSetup {
    public ScaryWaterClientSetup(ModContainer container) {
        container.registerExtensionPoint(
                IConfigScreenFactory.class,
                (modContainer, parent) -> new ConfigurationScreen(modContainer, parent, ColourConfigEntries::filter)
        );
    }
}

package net.modzyyy.scarywater;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class StartupConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue STAMINA_ATTRIBUTES =
            BUILDER
                    .comment(
                            "Register the scarywater:max_swim_stamina, swim_stamina_drain and swim_stamina_regen attributes,",
                            "so gear, effects and datapacks can change swim stamina.",
                            "Turn this off on a server where players may join WITHOUT Scary Water installed: NeoForge",
                            "disconnects clients that are missing a server's registered attributes. Stamina still works,",
                            "using the values in scarywater-common.toml. Needs a restart."
                    )
                    .define("swimStaminaAttributes", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    private StartupConfig() {
    }
}

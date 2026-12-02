<p align="center">
  <img width="160" height="160" alt="Scary Water" src="src/main/resources/logo.png" />
</p>

Scary Water!
=======

This mod makes Minecraft scarier with more realistic water and swimming. Built for NeoForge 1.21.1.

## Murky water

Water is no longer crystal clear. The deeper it gets, the more it fades into a dark deep-water colour, so you
can't see what's down there. Shallows stay bright and see-through, and underwater fog closes in, darker at
night and the deeper you go. Waves roll in to the shore and leave foam behind, foam drifts on open water, and
the sides of water get foam along their edges.

Works with Sodium and Distant Horizons. With an Iris or OptiFine shader pack on, the effect switches off by
default and the shader pack's water is used.

## Low treading

When you bob up and down in the water it's not just your toes touching the water! The default height has you
treading with your head and shoulders above the water. This height is configurable too! Here is what it looks like:

<img width="1473" height="729" alt="image" src="https://github.com/user-attachments/assets/9499e84a-d441-4d98-8f92-b2ac447270de" />

## Swimming stamina

Players can't swim forever! If you run out of stamina while in water you sink down and can no longer sprint
swim. You are still able to climb out of the water on blocks. This makes you more cautious when swimming from
island to island!

- Stamina comes back out of the water, and slowly while standing on the bottom.
- **Aqua Affinity** lets you get stamina back while floating still.
- **Respiration** makes stamina drain more slowly.
- **Dolphin's Grace** gives a quick boost of stamina.
- **Conduit Power** and a **Create diving helmet** (with air in your backtank) mean no stamina is used underwater.
- The **Artifacts** mod's Flippers make swimming easier, and its Snorkel makes treading water easier.

## Boats

Boats are a little slower on water by default, so other ways of travelling, like Create Aeronautics boats,
are worth building. Speed on water and on land/ice can each be set in the config.

## For modpacks and other mods

**Attributes:** swim stamina can be changed by gear, effects, datapacks or commands with these attributes:

| Attribute | What it does |
| --- | --- |
| `scarywater:max_swim_stamina` | How much stamina a player has (its base is the `maxStamina` config) |
| `scarywater:swim_stamina_drain` | Multiplies how fast stamina drains (1 = normal) |
| `scarywater:swim_stamina_regen` | Multiplies how fast stamina comes back (1 = normal) |

For example: `/attribute @s scarywater:max_swim_stamina modifier add mypack:big_lungs 50 add_value`

**Item tags:** worn items in these tags change stamina. Armour slots count, and so do Curios and Accessories
slots when those mods are installed.

| Tag | Effect |
| --- | --- |
| `scarywater:diving_helmets` | No stamina used with your head underwater |
| `scarywater:easier_swimming` | Swimming drains less |
| `scarywater:easier_treading` | Treading water drains less |
| `scarywater:no_swim_stamina` | No stamina used in water at all |

## Config

Everything can be changed in game from the mod's config screen, including the water colours and the stamina
bar colour, which have a colour picker.

## License

MIT

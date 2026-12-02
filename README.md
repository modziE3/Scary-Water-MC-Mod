<p align="center">
  <img width="160" height="160" alt="Scary Water" src="https://github.com/user-attachments/assets/254f0581-39d6-4dd1-96a8-c7efe8a71d65" />
</p>

Scary Water!
=======
<img width="1003" height="280" alt="minecraft_title" src="https://github.com/user-attachments/assets/bc466357-d7d5-4ff0-b36c-e394c5548a2c" />

This mod makes Minecraft scarier with more realistic water and swimming mechanics! Built for NeoForge 1.21.1.

## Low treading

When you bob up and down in the water, it's not just your toes touching the water! The default height has you
treading with your head and shoulders above the water. This height is configurable too! Here is what it looks like:

<img width="1473" height="729" alt="Low treading" src="https://github.com/user-attachments/assets/9499e84a-d441-4d98-8f92-b2ac447270de" />

## Swimming stamina

Players can't swim forever! If you run out of stamina while in water, you sink down and can no longer sprint
swim. You are still able to climb out of the water on blocks. This makes you more cautious when swimming from
island to island!

There are also some ways to get your stamina back or make it last longer:

- **Standing on the bottom** slowly gives you stamina back.
- **Aqua Affinity** lets you get stamina back while floating still.
- **Respiration** makes your stamina drain slower.
- **Dolphin's Grace** gives you a quick boost of stamina.
- **Conduit Power** means you don't use stamina at all.
- A **Create diving helmet** (with air in your backtank) means you don't use stamina underwater.
- **Flippers** from the Artifacts mod make swimming easier, and the **Snorkel** makes treading water easier.

You can also change the colour of the stamina bar to whatever you like, and it picks up the exact colour now.

## Dark, murky water

Water is no longer crystal clear! The deeper it gets, the darker it fades, so you can't always see the bottom.
Shallow water stays bright and see-through, and the fog underwater gets darker at night and the deeper you go.

The water colours can be changed in the config, and there's a colour picker so you don't have to type in hex codes.
<img width="1920" height="1080" alt="2026-12-03_00 00 28" src="https://github.com/user-attachments/assets/d43b77e7-2d9c-4f52-9823-c93e0d0f5ed9" />

## Waves and foam

Waves roll in to the shore and leave foam behind on the sand, foam drifts around on open water, and the sides
of water get foam along their edges. It's all pixel art, so it fits in with vanilla.
<img width="1920" height="1080" alt="2026-12-03_00 03 17" src="https://github.com/user-attachments/assets/d68a9b48-2c41-45dc-865e-e7b79b46164c" />

## Slower boats

Vanilla boats are a little slower on water by default. Boat speed on water and on land/ice can each be changed
in the config.

## Why?

The main goal of this project is to encourage players to use more unique transportation methods when crossing
bodies of water. For example, I really enjoy Create: Aeronautics! But I felt like there wasn't much reason to
make boats/ships. With murky water, limited stamina and slower vanilla boats, building a proper ship is now
worth it!

## Compatibility

- Works with **Sodium** and **Distant Horizons**.
- With an **Iris** or **OptiFine** shader pack on, the water effects turn off by default so the shader pack's
  water is used. You can turn them back on in the config.
- Needs to be installed on both the client and the server.

## For modpack makers

Swim stamina can be changed with attributes, so it works with gear, effects, datapacks and commands:

| Attribute | What it does |
| --- | --- |
| `scarywater:max_swim_stamina` | How much stamina a player has (its base is the `maxStamina` config) |
| `scarywater:swim_stamina_drain` | How fast stamina drains (1 = normal) |
| `scarywater:swim_stamina_regen` | How fast stamina comes back (1 = normal) |

Example: `/attribute @s scarywater:max_swim_stamina modifier add mypack:big_lungs 50 add_value`

Items worn in these item tags also change stamina (armour, Curios and Accessories slots all count):

| Tag | Effect |
| --- | --- |
| `scarywater:diving_helmets` | No stamina used with your head underwater |
| `scarywater:easier_swimming` | Swimming drains less |
| `scarywater:easier_treading` | Treading water drains less |
| `scarywater:no_swim_stamina` | No stamina used in water at all |

## Config

Everything can be changed in game from the mod's config screen!

## License

MIT

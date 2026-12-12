# Texture sources

Two texture pipelines live here:

- **HUD bars:** `generate_bar_textures.py` draws the five 256×16 bar textures directly
  (`bar_bg/red/blue/yellow/gold.png`). They are not grid specs.
- **Items / effects:** `tools/textures/*.json` are editable pixel grids rendered with the
  `deterministic-pixel-art` skill. The blue-heart grids are legacy (the old heart HUD was replaced
  by the bar HUD and those PNGs are no longer shipped), kept only as edit history.

Render one spec with the DSH `deterministic-pixel-art` skill:

```bash
python3 -B <skill>/scripts/pixel_art.py render \
  --spec tools/textures/blue_heart.json \
  --out src/main/resources/assets/blueshield/textures/gui/blue_heart.png \
  --preview /tmp/blue_heart-preview.png \
  --preview-background 172033 --scale 8 --max-colors 8 --binary-alpha
```

| Spec | Output | Size |
| --- | --- | --- |
| `shield_regeneration.json` | `textures/mob_effect/shield_regeneration.png` | 18×18 |
| `shield_boost.json` | `textures/mob_effect/shield_boost.png` | 18×18 |
| `fracture.json` | `textures/mob_effect/fracture.png` | 18×18 |
| `iron_apple.json` | `textures/item/iron_apple.png` | 16×16 |
| `diamond_apple.json` | `textures/item/diamond_apple.png` | 16×16 |
| `blue_heart*.json` | legacy, not shipped | 9×9 |

## Palette

| Role | Colour |
| --- | --- |
| Heart body | `#2166FF` |
| Heart shadow | `#1A44C8` |
| Heart highlight | `#C2DAFF` |
| Container outline | `#000000` |
| Container fill | `#1B2547` |
| Effect deep shadow | `#122E92` |
| Effect outline | `#091436` |
| Effect mid tone | `#3E58D8` |

## Provenance

The shapes are the vanilla 1.20.1 GUI sprites (`icons.png` heart at u=52/61/16, v=0) and the
vanilla `regeneration.png` / `health_boost.png` effect icons, with the red hues remapped to the blue
palette above. `tools/generate_texture_specs.py` performs the crop + remap and rewrites these JSON
files from a 1.20.1 `client.jar`.

These are recolours of Mojang assets: fine for personal/learning use, but check the licence before
publishing a mod that contains them.

No `.png.mcmeta` files are needed — the textures are static, and effect icons are stitched into
`minecraft:mob_effects` automatically by the vanilla directory source.

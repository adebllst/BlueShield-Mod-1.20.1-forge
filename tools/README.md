# Texture sources

Two texture pipelines live here.

## 1. HUD bars

`generate_bar_textures.py` draws the five 256×16 bar textures directly:

```bash
python3 tools/generate_bar_textures.py
```

Output: `src/main/resources/assets/blueshield/textures/gui/bar_{bg,red,blue,yellow,gold}.png`.

## 2. Items / effects

`tools/textures/*.json` are editable pixel grids rendered with the DSH
`deterministic-pixel-art` skill:

```bash
python3 -B <skill>/scripts/pixel_art.py render \
  --spec tools/textures/iron_apple.json \
  --out src/main/resources/assets/blueshield/textures/item/iron_apple.png \
  --preview /tmp/iron_apple-preview.png \
  --preview-background 172033 --scale 12 --max-colors 12 --binary-alpha
```

| Spec | Output | Size |
| --- | --- | --- |
| `shield_regeneration.json` | `textures/mob_effect/shield_regeneration.png` | 18×18 |
| `shield_boost.json` | `textures/mob_effect/shield_boost.png` | 18×18 |
| `fracture.json` | `textures/mob_effect/fracture.png` | 18×18 |
| `iron_apple.json` | `textures/item/iron_apple.png` | 16×16 |
| `diamond_apple.json` | `textures/item/diamond_apple.png` | 16×16 |

`generate_texture_specs.py` rebuilds the apple and effect specs from a vanilla 1.20.1 `client.jar`
(the fracture grid is hand-edited after recolouring the regeneration heart):

```bash
python3 tools/generate_texture_specs.py --client-jar /path/to/1.20.1/client.jar
```

## Palette

| Role | Colour |
| --- | --- |
| Heart / shield blue | `#2166FF` |
| Heart shadow | `#1A44C8` |
| Heart highlight | `#C2DAFF` |
| Effect deep shadow | `#122E92` |
| Effect outline | `#091436` |
| Effect mid tone | `#3E58D8` |

## Provenance

The item and effect shapes are recolours of the vanilla 1.20.1 golden apple and the vanilla
`regeneration.png` / `health_boost.png` icons. `icon_armor.png` / `icon_toughness.png` are the
vanilla iron/diamond chestplate item textures copied from the 1.20.1 client jar. These are Mojang assets: fine for personal/learning
use, but check the licence before publishing.

No `.png.mcmeta` files are needed — all textures are static; effect icons are stitched into
`minecraft:mob_effects` automatically by the vanilla directory source.

# Texture sources

Two texture pipelines live here.

## 1. HUD bars

`generate_bar_textures.py` draws the five 256×16 bar textures directly:

```bash
python3 tools/generate_bar_textures.py
```

Output: `src/main/resources/assets/blueshield/textures/gui/bar_{bg,red,blue,yellow,gold}.png`.

## 2. Items / effects

`tools/textures/*.json` are editable pixel grids rendered by `render_texture_spec.py`, which lives
in this repository (stdlib + Pillow only):

```bash
python3 tools/render_texture_spec.py \
  --spec tools/textures/iron_apple.json \
  --out src/main/resources/assets/blueshield/textures/item/iron_apple.png \
  --preview /tmp/iron_apple-preview.png --scale 12 --background 172033
```

It rejects ragged grids and characters missing from the palette, and always writes binary alpha so
Minecraft's nearest-neighbour scaling cannot produce semi-transparent fringe pixels.
The specs used to be rendered by an external drawing-board skill script that was not in the repo;
committing the renderer keeps the whole texture pipeline reproducible from a clean checkout.

| Spec | Output | Size |
| --- | --- | --- |
| `shield_regeneration.json` | `textures/mob_effect/shield_regeneration.png` | 18×18 |
| `shield_boost.json` | `textures/mob_effect/shield_boost.png` | 18×18 |
| `fracture.json` | `textures/mob_effect/fracture.png` | 18×18 |
| `iron_apple_allergy.json` | `textures/mob_effect/iron_apple_allergy.png` | 18×18 |
| `iron_apple.json` | `textures/item/iron_apple.png` | 16×16 |
| `diamond_apple.json` | `textures/item/diamond_apple.png` | 16×16 |
| `netherite_apple.json` | `textures/item/netherite_apple.png` | 16×16 |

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
| Crack black (allergy icon) | `#0B0B0B` |
| Netherite body (darkest → lightest) | `#060505` `#0D0B0B` `#161212` `#201A19` `#2B2422` `#382F2C` `#463B37` |
| Netherite specular | `#57494A` `#6E5F72` |
| Netherite purple glint | `#9A55D8` |

`netherite_apple.json` keeps the **same pixel grid** as `iron_apple.json` and only remaps the
palette to black-brown with a violet specular, plus two `p` pixels (`#9A55D8`) at the shine as the
"dark purple highlight". Keeping the silhouette identical is what makes the three apples read as one
item family.

`iron_apple_allergy.json` reuses the `iron_apple.json` palette unchanged and adds one entry:
`"X": "0B0B0B"` for the cracks. The 16×16 apple grid is centred in 18×18 (1px border), then three
connected 1px crack runs are drawn: a main jagged crack, a short upper-right branch, and a short
lower-right crack. Verified to contain no 2×2 block of crack pixels, which would read as a blob
rather than a crack at in-game size.

## Provenance

The item and effect shapes are recolours of the vanilla 1.20.1 golden apple and the vanilla
`regeneration.png` / `health_boost.png` icons. `icon_armor.png` / `icon_toughness.png` are the
vanilla iron/diamond chestplate item textures copied from the 1.20.1 client jar. These are Mojang assets: fine for personal/learning
use, but check the licence before publishing.

No `.png.mcmeta` files are needed — all textures are static; effect icons are stitched into
`minecraft:mob_effects` automatically by the vanilla directory source.

# The season pictures

The pictures behind Home (`season_scene`) and all that moves over them were made for this launcher and are under the repository's
MIT licence: scenes built and photographed in [Blender](https://www.blender.org), with no photo of anyone else's in them.

## From what

Most of what is in them is modelled by the scripts here: the roses, the peonies, the lily of the valley, the mask and its plumes, the
galette and its crown, the chocolate rabbit, the eggs, the pumpkins, the snowman and the cabin, the palms, the beach, the Eiffel Tower, the gifts and the
balloons. The rest comes from [Poly Haven](https://polyhaven.com), whose assets are
[CC0](https://polyhaven.com/license): free of any condition, named here to thank their makers.

- Models: `strawberry_chocolate_cake`, `fir_sapling_medium`, `jacaranda_tree`, `tree_small_02`, `island_tree_01`, `ceramic_vase_01`,
  `planter_pot_clay`, `wicker_basket_01`, `wooden_lantern_01`, `wine_bottles_01`, `grass_medium_01`, `dry_branches_medium_01`
- Surfaces: `wood_table_001`, `rough_linen`, `snow_02`, `coast_sand_01`, `leaves_forest_ground`, `leafy_grass`
- Lights and skies: `blue_photo_studio`, `christmas_photo_studio_01`, `citrus_orchard_puresky`, `belfast_sunset_puresky`,
  `dikhololo_night`

## To make them again

Everything is worked on in `work/studio`, which Git ignores (another folder: set `STUDIO`). Blender 4.5 LTS does the photography;
the other scripts need Python 3 with Pillow, numpy and opencv-python.

1. `python fetch.py` downloads the Poly Haven assets into `work/studio/assets` and checks each file (1.6 GB).
2. `blender -b -P table.py -- hearts_J hearts_N …` photographs the scenes laid on a table, `nature.py` those under the sky
   (`_J` by day, `_N` by night), into `work/studio/out`. `SCALE=.4 SPP=16` gives a quick look; the shipped ones are `SCALE=1 SPP=110`.
   `orchard_J` and `orchard_N` are the trees behind the Easter scene, which `sky.py` needs as well.
3. `blender -b -P sprites.py -- snow petals roses leaves confetti gold butterfly bat` turns what falls and flies once round.
4. `python sky.py hearts_J hearts_N …` sets each scene on Home's own background, with its sky and the veil behind the clock.
5. `python make_pictures.py` writes it all into the launcher, with `SeasonPictures.java`. `pictures.json` says what moves over what.

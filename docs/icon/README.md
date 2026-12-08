# HudRendererLib icon

## The icon

`docs/icon/icon.png` is the current icon. Its SHA-256 is `f2c61f3a4a5e7d6207644dee3e8da58fe5b989553ae435a7ee65336c071ed328`.

## Making the icon

The icon is a headless Blender Cycles render. Its regeneration reads only hudrendererlib-06-library-mosaic.py, scene.py, assets/reference-head.blend, assets/bookshelf.png, assets/oak_planks.png and assets/supplied-skin.png. The committed output scene or metadata is kept when the render writes one. Files for rejected candidates, earlier icons, capture harnesses, verification runs and duplicate round-3 copies were removed because this render does not read them.

## Regenerating

```sh
cd docs/icon/provenance && nix shell nixpkgs#blender --command blender --background -noaudio --threads 2 --python-exit-code 1 --python hudrendererlib-06-library-mosaic.py
```

Compare the regenerated pixels with the committed icon. Blender renders in this repository were run headless on CPU.

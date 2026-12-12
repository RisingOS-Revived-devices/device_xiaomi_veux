# Modded by acerhizm (CamMod), veux/peux

Settings and feature switches added to Leica Camera 6.2 (1+6.2.000360.1, yildizahmet v1.5)
on veux/peux: colorful mode icons, max brightness, custom theme color, device watermark
text, live photo, India filters, black Leica watermark and subtitles. Strings ship in all
80 camera locales (India filter names: en, tr, zh). This is a copy of
`device/xiaomi/miuicamera-cupid/cammod` (zeus), retargeted to the veux device class.

`patches-6.2/0300-Add-the-Modded-by-acerhizm-camera-mod.patch` is the result of this
directory; extract-files.py applies it like the other patches. It is numbered 0300 because
patches apply in file-name order and the hooks need the tree after 0050 (`Lveux;`/`Lpeux;`),
0100/0101 and the strip 0200-0210.

## Differences from zeus

- The device watermark hook sits in `veux.c()` (`smali_classes3/veux.smali`), not
  `zeus.c()`. `Lpeux;` extends `Lveux;` and must not override `c()`; hooks.py checks that.
  veux returns no watermark text of its own, so CamMod fills it from the model code
  (`ro.product.odm.model`, else `ro.boot.board_id`, else `ro.product.model`) through a
  table of the six veux/peux SKUs, for example 2201116SG → "REDMI" / "NOTE 11 PRO 5G" and
  2201116PG → "POCO" / "X4 PRO 5G". The names come from the per-SKU SettingsProvider
  overlays in device/xiaomi/veux. An unknown code falls back to `ro.product.marketname`:
  the part (split at " / ") that starts with `ro.product.odm.brand` (else `Build.BRAND`).
- Dropped: 10x zoom in video modes (veux has no telephoto lens) and the ProRec multicam
  item 0x91 (veux.M1() is false and 0206 already folded its gate). 1/8000 shutter, Dolby
  Vision / true colour and Director were already dropped in the zeus 6.2 CamMod.
- Live photo is off in stock on veux (`ro.product.mod_device` is `veux_global` and
  `ro.product.camera.livephoto.support` is unset). The switch can only turn it off, so the
  settings row is hidden while stock is off.
- Shared-pref readers return their default on a value of another type, so keys left by
  the 5.0 CamMod after a dirty flash cannot crash the camera.

## India filters

6.2 still has the India beauty filters in its filter enum (V0/z BI_*) but no list uses
them and only the dusk LUT ships. The switch (off by default, restart needed) appends the
same five filters 5.3 added (Nature, Sunny, Pink, Intense, Tea) to the photo filter lists.
Their LUTs, thumbnails and names come from the 5.3 camera via `india_res.py`. The stock
India flag (EffectController.C()) stays off, because it swaps every AI-scene and beauty LUT,
which 5.3 never did.

## Regenerating patch 0300

1. Decode the 6.2 camera APK (`apktool d MiuiCamera.apk -o apk`), apply patches
   0004-0018, 0050, 0100, 0101 and 0200-0210, and commit that tree as the base.
2. `python3 -I hooks.py apk` applies the smali hooks; every hook matches its original text
   exactly once and fails loudly otherwise.
3. `python3 -I india_res.py <decoded 5.3 camera> apk` adds the India filter resources.
   Without a decoded 5.3 camera, `git apply --include='res/*'` of the zeus patch
   `miuicamera-cupid/patches-6.2/0008-*.patch` adds the same files.
4. `./build.sh <rising source root> apk` compiles `src/` against `stubs/` (javac, d8,
   baksmali) into `apk/smali_classes9` and regenerates `I18n.java` from `i18n/`.
5. Commit and `git format-patch --zero-commit --start-number 300 -1` to get the new patch.

Translations: `i18n/en*.json` hold the English strings, the other files the 79 locales.

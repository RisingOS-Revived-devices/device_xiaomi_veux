#!/usr/bin/env python3
"""Applies the CamMod smali hooks to an apktool-decoded MiuiCamera 6.2 (run with python3 -I).

Base: 1+6.2.000360.1 as patched by yildizahmet v1.5, plus the veux patches 0004-0018,
0050 (Lveux;/Lpeux;), 0100/0101 and the strip 0200-0210. Every edit names the exact
original text and must match the stated number of times (once unless noted), so a camera
update that moves any of these lines fails loudly instead of patching the wrong place.
CamMod itself goes to smali_classes9 (build.sh); smali_classes8 holds yildizahmet's stubs.

Dropped from the 5.3 list because 6.2 does it natively (see the report for evidence):
Leica theme (G6/c.i1), colour of the switches (yildizahmet's t.getSwitchColor follows
t.v()), super JPEG (device_common.J6 = 1), lab options (P5/c.r forced on) and their hint
toast, 1/8000 shutter (zeus.d1), 55 ms burst (zeus.v0), render engine v2 (no v1/v2 switch
in 6.2), Dolby Vision / true colour (zeus.F5 = 1), Director and its fixes (ProRec 0xb4
replaces it: on veux 0200 maps a saved 0xa4 to the intent-type default D(type), ProRec
keeps one network callback, the
result goes through module.U.onActivityResult without a cast).

Also dropped on veux (zeus keeps them): 10x zoom in video modes (veux has no telephoto lens;
the tele was stripped by 0203) and the ProRec multicam item 0x91
(veux.M1() is false and patch 0206 folded the gate in pro/rec/a to 0, so the item is
already hidden). No hook touches a feature the strip removed (tele, Film, Clone, Night
video, Dual video).
"""
import os
import sys

APK = sys.argv[1]
CM = 'Lorg/acerhizm/cammod/CamMod;'


def edit(rel, old, new, count=1):
    p = os.path.join(APK, rel)
    with open(p, encoding='utf-8') as f:
        t = f.read()
    n = t.count(old)
    if n != count:
        sys.exit(f'{rel}: expected {count} match(es), found {n}:\n{old}')
    with open(p, 'w', encoding='utf-8') as f:
        f.write(t.replace(old, new))
    print(f'hooked {rel}' + (f' x{count}' if count > 1 else ''))


def after(rel, anchor, call, count=1):
    """Insert `call` right after `anchor`."""
    edit(rel, anchor, anchor + call, count)


# 1. Colourful More-mode icons: j2/e.e() reads pref_more_mode_tab_style with default 0 and
#    nothing in 6.2 writes it (5.3 hook 2 / t0/g.z). Both reads (editor and More page).
after('smali/j2/e.smali',
      '    invoke-virtual {p0, v0, v2}, Lb9/a;->i(Ljava/lang/String;I)I\n\n    move-result p0\n',
      f'\n    invoke-static {{p0}}, {CM}->moreTabStyle(I)I\n\n    move-result p0\n', count=2)

# 2. Maximum brightness (5.3 hook 4). Camera.hn() is gone; brightness goes through
#    BaseActivity.W9(I) / nc(I) (int / 255, negative = system) and pb() (restores field i).
#    Only the value written to the window changes; field i keeps the stock value.
BASE = 'smali/com/android/camera/base/activity/BaseActivity.smali'
SB = '    iput {r}, v0, Landroid/view/WindowManager$LayoutParams;->screenBrightness:F\n'
BR = f'    invoke-static {{{{{{r}}}}}}, {CM}->brightness(F)F\n\n    move-result {{o}}\n\n'
edit(BASE,                                                             # W9(I)
     '    div-float/2addr p1, v1\n\n' + SB.format(r='p1'),
     '    div-float/2addr p1, v1\n\n' + BR.format(r='p1', o='v1') + SB.format(r='v1'))
edit(BASE,                                                             # nc(I)
     '    iput p1, p0, Lcom/android/camera/base/activity/BaseActivity;->i:F\n\n' + SB.format(r='p1'),
     '    iput p1, p0, Lcom/android/camera/base/activity/BaseActivity;->i:F\n\n'
     + BR.format(r='p1', o='v1') + SB.format(r='v1'))
edit(BASE,                                                             # pb()
     '    div-float/2addr v1, v2\n\n' + SB.format(r='v1'),
     '    div-float/2addr v1, v2\n\n' + BR.format(r='v1', o='v1') + SB.format(r='v1'))
after('smali/com/android/camera/ActivityBase.smali',
      '    invoke-super {p0}, Landroidx/fragment/app/FragmentActivity;->onResume()V\n',
      f'\n    invoke-static {{p0}}, {CM}->applyBrightness(Landroid/app/Activity;)V\n')

# 3. Theme colour (5.3 hook 5, n0/f.<clinit>): data/t.v() returns pref_tint_color with the
#    Leica red default; Monet returns earlier. Also colours the switches (5.3 hook 11).
after('smali/com/android/camera/data/data/t.smali',
      '    const-string v2, "pref_tint_color"\n\n'
      '    invoke-virtual {v0, v2, v1}, Lb9/a;->i(Ljava/lang/String;I)I\n\n    move-result v0\n',
      f'\n    invoke-static {{v0}}, {CM}->themeColor(I)I\n\n    move-result v0\n')

# 4. Device watermark text (5.3 hook 6, Zeus d()): veux.c() keeps device_common's empty
#    SparseArray, so G6/c.m()/n() would give no text; CamMod fills key 0 from
#    ro.product.marketname. Lpeux; extends Lveux; and must not override c().
with open(os.path.join(APK, 'smali_classes3/peux.smali'), encoding='utf-8') as f:
    if '.method public c()Landroid/util/SparseArray;' in f.read():
        sys.exit('peux.smali overrides c(); the watermark hook in veux.c() would miss peux')
edit('smali_classes3/veux.smali',
     '    invoke-super {p0}, Ldevice_common;->c()Landroid/util/SparseArray;\n\n'
     '    move-result-object v0\n\n    return-object v0\n',
     '    invoke-super {p0}, Ldevice_common;->c()Landroid/util/SparseArray;\n\n'
     '    move-result-object v0\n\n'
     f'    invoke-static {{v0}}, {CM}->watermark(Landroid/util/SparseArray;)Landroid/util/SparseArray;\n\n'
     '    move-result-object v0\n\n    return-object v0\n')

# 5. Black Leica watermark (5.3 hook 8, CvWatermarkParam.isWhiteBackground): t.l0() and
#    t.n0() compare the black/white preference with "white"; 6.2 has no setting for it.
for key in ('pref_watermark_cv_background_color_key', 'pref_watermark_leica_limited_background_color_key'):
    after('smali/com/android/camera/data/data/t.smali',
          f'    const-string v2, "{key}"\n\n'
          '    invoke-virtual {v1, v2, v0}, Lb9/a;->l(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;\n\n'
          '    move-result-object v1\n\n'
          '    invoke-virtual {v0, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z\n\n    move-result v0\n',
          f'\n    invoke-static {{v0}}, {CM}->whiteBackground(Z)Z\n\n    move-result v0\n')

# 6. Live photo (5.3 hook 9, mb/b.G6): Gd/s1.p() reads ro.product.camera.livephoto.support
#    and ro.product.mod_device. veux sets neither the prop nor a non-global mod_device, so
#    stock is off; the switch can only hide it and CamMod hides the switch while stock is off.
edit('smali_classes5/Gd/s1.smali',
     '    :cond_6\n    move v0, v1\n\n    :goto_5\n    return v0\n',
     '    :cond_6\n    move v0, v1\n\n    :goto_5\n'
     f'    invoke-static {{v0}}, {CM}->livePhoto(Z)Z\n\n    move-result v0\n\n    return v0\n')

# 7. Settings (5.3 hook 10, end of BasePreferenceFragment.xi()): pd() runs te() (listeners),
#    Ce() and Re() (checked states); ours go after them. CamMod only acts on the General
#    (CameraCommonPreferenceFragment) and lab (CameraAdvancePreferenceFragment) pages.
edit('smali/com/android/camera/fragment/settings/BasePreferenceFragment.smali',
     '    invoke-virtual {p0, v0, v1}, Lcom/android/camera/fragment/settings/BasePreferenceFragment;'
     '->Re(Landroidx/preference/PreferenceGroup;Landroid/content/SharedPreferences;)V\n\n'
     '    :goto_1\n    return-void\n',
     '    invoke-virtual {p0, v0, v1}, Lcom/android/camera/fragment/settings/BasePreferenceFragment;'
     '->Re(Landroidx/preference/PreferenceGroup;Landroid/content/SharedPreferences;)V\n\n'
     f'    invoke-static {{p0}}, {CM}->addSettings(Landroidx/preference/PreferenceFragmentCompat;)V\n\n'
     '    :goto_1\n    return-void\n')

# 8. File pickers (5.3 hook 13): one helper, Za/a.c(), serves the teleprompter (0x8c36) and
#    the Log LUT import (0x8c37, FragmentLut and ProVideoModule/ProRec). It targets the Mi
#    file manager and only logs ActivityNotFoundException, so nothing opened.
edit('smali_classes5/Za/a.smali',
     '    invoke-virtual {p0, v0, p2}, Landroidx/activity/ComponentActivity;->startActivityForResult(Landroid/content/Intent;I)V\n',
     f'    invoke-static {{p0, v0, p2}}, {CM}->pickFile(Landroid/app/Activity;Landroid/content/Intent;I)V\n')
#    Picker URIs (Downloads, Recent) carry no file name: take it from the display name.
after('smali/com/android/camera/fragment/videoprompter/FragmentVideoPrompterEdit.smali',
      '    invoke-virtual {v0, v1}, Ljava/lang/String;->substring(I)Ljava/lang/String;\n\n'
      '    move-result-object v0\n\n    const/4 v1, 0x0\n\n    const v3, 0x7f141112\n',
      f'\n    invoke-static {{p1, v0}}, {CM}->pickedExt(Landroid/net/Uri;Ljava/lang/String;)Ljava/lang/String;\n\n'
      '    move-result-object v0\n')
after('smali_classes2/com/android/camera/module/video/ProVideoModule.smali',
      '    invoke-virtual {p1}, Landroid/net/Uri;->getPath()Ljava/lang/String;\n\n    move-result-object v4\n',
      f'\n    invoke-static {{p1, v4}}, {CM}->pickedPath(Landroid/net/Uri;Ljava/lang/String;)Ljava/lang/String;\n\n'
      '    move-result-object v4\n')

# 9. Video subtitles (5.3 hook 14, mb/b.S7): G6/c.I0() = S4() && v(), v() = not global.
after('smali_classes3/G6/c.smali',
      '    invoke-virtual {v0}, Ldevice_common;->S4()Z\n\n    move-result v0\n\n    if-eqz v0, :cond_0\n\n'
      '    invoke-virtual {p0}, LG6/c;->v()Z\n\n    move-result p0\n',
      f'\n    invoke-static {{p0}}, {CM}->subtitles(Z)Z\n\n    move-result p0\n')

# 11. Pocket mode (5.3 hook 18, Zeus A5): G6/c.z0() = s4() && !ro.vendor.audio.us.proximity;
#     zeus' vendor sets that prop, which hides pref_camera_proximity_lock_key (veux does not
#     set it, so there this hook changes nothing).
after('smali_classes3/G6/c.smali',
      '    const-string p0, "ro.vendor.audio.us.proximity"\n\n'
      '    invoke-static {p0, v0}, LYa/f;->c(Ljava/lang/String;Z)Z\n\n    move-result p0\n',
      '\n    const/4 p0, 0x0\n')

# 13. India filters (5.3 hook 12, EffectControllerCv.initialize): 6.2 still defines the India
#     filters (V0/z BI_*) but no list uses them; EffectController.C(), the stock India flag,
#     would instead swap every AI-scene and beauty LUT for its India variant. CamMod appends
#     the five 5.3 added (Nature, Sunny, Pink, Intense, Tea) to the photo filter lists once the
#     constructor has built them; v0 holds the list SparseArray (field A) at that point.
#     india_res.py adds the LUTs, thumbnails and names 6.2 lacks.
edit('smali/com/android/camera/effect/EffectController.smali',
     '    const/16 v4, 0xd\n\n    invoke-virtual {v0, v4, v1}, Landroid/util/SparseArray;->put(ILjava/lang/Object;)V\n\n'
     '    return-void\n',
     '    const/16 v4, 0xd\n\n    invoke-virtual {v0, v4, v1}, Landroid/util/SparseArray;->put(ILjava/lang/Object;)V\n\n'
     f'    invoke-static {{v0}}, {CM}->indiaFilters(Landroid/util/SparseArray;)V\n\n    return-void\n')

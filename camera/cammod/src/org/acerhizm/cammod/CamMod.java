package org.acerhizm.cammod;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.SparseArray;
import android.view.Window;
import android.view.WindowManager;

import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.TwoStatePreference;

/**
 * Settings and feature switches added to MIUI Camera 6.2 (1+6.2.000360.1, yildizahmet v1.5)
 * on veux/peux.
 * Smali hooks call the static getters below; everything defaults to the camera's stock
 * behaviour. Leica UI, super JPEG, lab options, 1/8000 shutter, 55 ms burst, Dolby Vision,
 * eye tracking and Director are native in this camera, so their 5.3 switches are gone.
 * veux has no tele and no Xiaomi multi-device service, so 10x video zoom and the multicam
 * item are gone too. India filters come back as the same five extra filters 5.3 added.
 */
public final class CamMod {
    static final String PREFS = "cammod";

    static final String COLOR_ICONS = "color_icons";
    static final String BRIGHTNESS = "brightness";
    static final String THEME_COLOR_ON = "theme_color_on";
    static final String THEME_COLOR = "theme_color";
    static final String WATERMARK_ON = "watermark_on";
    static final String WATERMARK_MAKER = "watermark_maker";
    static final String WATERMARK_DEVICE = "watermark_device";
    static final String BLACK_LEICA = "black_leica";
    static final String LIVE_PHOTO = "live_photo";
    static final String SUBTITLES = "lab_subtitles";
    static final String INDIA = "india_filters";

    /** HyperCeiler's default for its camera theme color picker. */
    static final int DEFAULT_THEME_COLOR = -2025677;

    private CamMod() {}

    // ----- context and storage -----

    static Context context() {
        try {
            // Static; set in the camera's Application.onCreate.
            return com.xiaomi.camera.basic.Global.getApplication();
        } catch (Throwable ignored) {
            return null;
        }
    }

    static SharedPreferences prefs() {
        Context c = context();
        return c == null ? null : c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // Readers take a default and catch ClassCastException: a key of another type (for example
    // left by the 5.0 CamMod after a dirty flash) reads as the default instead of crashing.
    static boolean bool(String key, boolean def) {
        SharedPreferences p = prefs();
        try {
            return p == null ? def : p.getBoolean(key, def);
        } catch (ClassCastException e) {
            return def;
        }
    }

    static int integer(String key, int def) {
        SharedPreferences p = prefs();
        try {
            return p == null ? def : p.getInt(key, def);
        } catch (ClassCastException e) {
            return def;
        }
    }

    static String string(String key) {
        SharedPreferences p = prefs();
        try {
            String s = p == null ? null : p.getString(key, "");
            return s == null ? "" : s;
        } catch (ClassCastException e) {
            return "";
        }
    }

    static void put(String key, Object value) {
        SharedPreferences p = prefs();
        if (p == null) return;
        SharedPreferences.Editor e = p.edit();
        if (value instanceof Boolean) e.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) e.putInt(key, (Integer) value);
        else e.putString(key, String.valueOf(value));
        // commit(): a restart prompt may kill the process right after this write.
        e.commit();
    }

    // ----- feature getters used by the smali hooks -----

    /** j2/e.e(): pref_more_mode_tab_style, which nothing in 6.2 writes; 1 = colourful icons. */
    public static int moreTabStyle(int stock) {
        return bool(COLOR_ICONS, true) ? 1 : stock;
    }

    /** BaseActivity.W9(I)/nc(I): brightness the camera sets, negative meaning system brightness. */
    public static float brightness(float stock) {
        return bool(BRIGHTNESS, false) ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL : stock;
    }

    /** ActivityBase.onResume(). */
    public static void applyBrightness(Activity activity) {
        if (activity == null || !bool(BRIGHTNESS, false)) return;
        Window w = activity.getWindow();
        if (w == null) return;
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL;
        w.setAttributes(lp);
    }

    /**
     * data/t.v(): accent colour (pref_tint_color, Leica red by default). The Monet switch
     * returns earlier, so Monet still wins; t.getSwitchColor() follows this value too.
     */
    public static int themeColor(int stock) {
        return bool(THEME_COLOR_ON, false) ? integer(THEME_COLOR, DEFAULT_THEME_COLOR) : stock;
    }

    /**
     * veux.c(): manufacturer/device text of the device watermark. The veux class keeps
     * device_common's empty SparseArray, so key 0 (the fallback G6/c.k() reads) gets the
     * device name, for example "REDMI" / "NOTE 11 PRO 5G".
     */
    public static SparseArray<String[]> watermark(SparseArray<String[]> stock) {
        if (stock == null) stock = new SparseArray<>(1);
        if (stock.size() == 0) stock.put(0, deviceName());
        if (!bool(WATERMARK_ON, false)) return stock;
        String maker = string(WATERMARK_MAKER);
        String device = string(WATERMARK_DEVICE);
        SparseArray<String[]> out = new SparseArray<>(stock.size());
        for (int i = 0; i < stock.size(); i++) {
            String[] v = stock.valueAt(i);
            String[] n = v == null ? new String[2] : v.clone();
            if (n.length > 0 && !maker.isEmpty()) n[0] = maker;
            if (n.length > 1 && !device.isEmpty()) n[1] = device;
            out.put(stock.keyAt(i), n);
        }
        return out;
    }

    /**
     * veux/peux SKUs: { ro.boot.board_id, model code, brand, model }. Codes:
     * vendor/xiaomi/veux/proprietary/odm/etc/build_<board>.prop:6 (ro.product.odm.model);
     * names: device/xiaomi/veux/overlay/SettingsProviderOverlay<code>/res/values/defaults.xml:9;
     * board ids: the same overlays' AndroidManifest.xml:10.
     */
    static final String[][] MODELS = {
            { "S88006AA1", "2201116SG", "REDMI", "NOTE 11 PRO 5G" },
            { "S88007AA1", "2201116SC", "REDMI", "NOTE 11E PRO" },
            { "S88007EA1", "2201116SI", "REDMI", "NOTE 11 PRO+ 5G" },
            { "S88008BA1", "2201116SR", "REDMI", "NOTE 11 PRO 5G" },
            { "S88106BA1", "2201116PG", "POCO", "X4 PRO 5G" },
            { "S88107BA1", "2201116PI", "POCO", "X4 PRO 5G" },
    };

    /**
     * Brand and model of the device watermark. Keys in order: ro.product.odm.model (per SKU,
     * from the odm SKU prop), ro.boot.board_id (selects that prop and the SKU overlays), then
     * ro.product.model (the product's single PRODUCT_MODEL, so last). Unknown: marketName().
     */
    static String[] deviceName() {
        for (String key : new String[] { sysprop("ro.product.odm.model"), sysprop("ro.boot.board_id"),
                sysprop("ro.product.model") }) {
            for (String[] m : MODELS) {
                if (!key.isEmpty() && (key.equalsIgnoreCase(m[0]) || key.equalsIgnoreCase(m[1]))) {
                    return new String[] { m[2], m[3] };
                }
            }
        }
        return marketName();
    }

    /**
     * ro.product.marketname split into brand and model, upper case. Rising sets one name
     * for every veux/peux SKU ("Redmi Note 11 Pro Plus 5G / Poco X4 Pro 5G"), so a name
     * with " / " gives the part that starts with the SKU's brand (ro.product.odm.brand,
     * else Build.BRAND), or its first part. Without a market name: brand and Build.MODEL.
     */
    static String[] marketName() {
        String brand = sysprop("ro.product.odm.brand");
        if (brand.isEmpty()) brand = android.os.Build.BRAND == null ? "" : android.os.Build.BRAND.trim();
        String pick = null;
        for (String s : sysprop("ro.product.marketname").split(" / ")) {
            s = s.trim();
            if (s.isEmpty()) continue;
            if (pick == null) pick = s;
            if (!brand.isEmpty() && s.regionMatches(true, 0, brand + " ", 0, brand.length() + 1)) {
                pick = s;
                break;
            }
        }
        java.util.Locale r = java.util.Locale.ROOT;
        if (pick == null) {
            return new String[] { brand.toUpperCase(r), String.valueOf(android.os.Build.MODEL).toUpperCase(r) };
        }
        int sp = pick.indexOf(' ');
        return sp < 0 ? new String[] { brand.toUpperCase(r), pick.toUpperCase(r) }
                : new String[] { pick.substring(0, sp).toUpperCase(r), pick.substring(sp + 1).trim().toUpperCase(r) };
    }

    /** The camera's own SystemProperties wrapper (reflection, returns the default on failure). */
    static String sysprop(String key) {
        try {
            String v = xb.a.a(key, "");
            return v == null ? "" : v.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * data/t.l0()/n0(): white background of the Leica (cv) and Leica limited watermarks.
     * 6.2 reads a black/white preference but has no setting for it.
     */
    public static boolean whiteBackground(boolean stock) {
        return stock && !bool(BLACK_LEICA, false);
    }

    /** Last stock value Gd/s1.p() passed to livePhoto(). */
    static volatile boolean livePhotoStock;

    /**
     * Gd/s1.p(): live photo support, read from ro.product.camera.livephoto.support
     * (bit 0 non-global, bit 1 global) and ro.product.mod_device. veux sets neither, so
     * stock is off there; the switch can only hide it.
     */
    public static boolean livePhoto(boolean stock) {
        livePhotoStock = stock;
        return stock && bool(LIVE_PHOTO, true);
    }

    /** Stock live photo support; the settings row is hidden without it, as it could do nothing. */
    static boolean livePhotoSupported() {
        try {
            Gd.s1.p();
        } catch (Throwable t) {
            return false;
        }
        return livePhotoStock;
    }

    /** G6/c.I0(): subtitles need v() (= not global); the switch lifts that. */
    public static boolean subtitles(boolean notGlobal) {
        return notGlobal || bool(SUBTITLES, false);
    }

    /** Za/a.c(): the camera targets the Mi file manager, which this ROM does not ship. */
    public static void pickFile(Activity a, Intent i, int code) {
        try {
            a.startActivityForResult(picker(i), code);
        } catch (android.content.ActivityNotFoundException e) {
            android.util.Log.w("CamMod", "no file picker", e);
        }
    }

    static Intent picker(Intent i) {
        i.setAction(Intent.ACTION_GET_CONTENT);
        i.setPackage(null);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        // .cube has no MIME type; the prompter's EXTRA_MIME_TYPES keeps it to doc/docx/txt.
        i.setType("*/*");
        String[] types = i.getStringArrayExtra(Intent.EXTRA_MIME_TYPES);
        java.util.List<String> ok = new java.util.ArrayList<>();
        if (types != null) for (String s : types) if (s != null) ok.add(s);
        if (ok.isEmpty()) i.removeExtra(Intent.EXTRA_MIME_TYPES);
        else i.putExtra(Intent.EXTRA_MIME_TYPES, ok.toArray(new String[0]));
        return i;
    }

    static String displayName(android.net.Uri uri) {
        Context c = context();
        if (c == null || uri == null || !"content".equals(uri.getScheme())) return null;
        try (android.database.Cursor cur = c.getContentResolver().query(uri,
                new String[] { android.provider.OpenableColumns.DISPLAY_NAME }, null, null, null)) {
            return cur != null && cur.moveToFirst() ? cur.getString(0) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** FragmentVideoPrompterEdit.importFileContent(): extension it dispatches on. */
    public static String pickedExt(android.net.Uri uri, String stock) {
        String n = displayName(uri);
        int dot = n == null ? -1 : n.lastIndexOf('.');
        return dot < 0 ? stock : n.substring(dot + 1).toLowerCase(java.util.Locale.ROOT);
    }

    /** ProVideoModule.importFile(): its last segment names the copied LUT, which must end in .cube. */
    public static String pickedPath(android.net.Uri uri, String stock) {
        String n = displayName(uri);
        return n == null || n.isEmpty() || n.contains("/") ? stock : "/" + n;
    }

    /**
     * The filters 5.3's India switch added to the filter lists, minus the ones that only
     * repeat a normal filter's LUT: { V0/z name, CamMod string, thumbnail }. india_res.py puts
     * the LUTs, names and thumbnails into the camera; 6.2 has the enum entries but no list
     * shows them. Turning on the stock India flag (EffectController.C()) instead would swap
     * every AI-scene and beauty LUT for its India variant, which 5.3 avoided too.
     */
    private static final String[][] INDIA_FILTERS = {
            { "N_NATURE", "cammod_india_nature", "color_effect_image_nature" },
            { "BI_SUNNY", "cammod_india_sunny", "portrait_india_effect_image_sunny" },
            { "BI_PINK", "cammod_india_pink", "portrait_india_effect_image_pink" },
            { "BI_STRONG", "cammod_india_strong", "portrait_india_effect_image_strong" },
            { "BI_M_TEA", "cammod_india_tea", "portrait_india_effect_image_m_tea" },
    };

    /**
     * End of the EffectController constructor, with its SparseArray of filter lists
     * (O0/d items, built once per process). Appends the India filters to every list that
     * holds normal photo filters (an "N_" item); video lists use VIDEO_ items and stay as
     * they are. A filter is skipped if the list already has it or its LUT, or if any of its
     * resources is missing, so a camera without them never gets an item it cannot render.
     */
    @SuppressWarnings("unchecked")
    public static void indiaFilters(SparseArray<?> lists) {
        if (lists == null || !bool(INDIA, false)) return;
        Context c = context();
        if (c == null) return;
        try {
            android.content.res.Resources res = c.getResources();
            String pkg = c.getPackageName();
            V0.z[] all = V0.z.values();
            for (int k = 0; k < lists.size(); k++) {
                if (!(lists.valueAt(k) instanceof java.util.ArrayList)) continue;
                java.util.ArrayList<Object> list = (java.util.ArrayList<Object>) lists.valueAt(k);
                O0.d normal = null;
                int order = 0;
                java.util.Set<Integer> have = new java.util.HashSet<>();
                java.util.Set<String> luts = new java.util.HashSet<>();
                for (Object o : list) {
                    if (!(o instanceof O0.d)) continue;
                    O0.d item = (O0.d) o;
                    order = Math.max(order, item.e);
                    // b is a V0/z ordinal only below values().length (0x101+ are other ids).
                    if (item.b < 0 || item.b >= all.length) continue;
                    have.add(item.b);
                    String lut = lut(all[item.b]);
                    if (lut != null) luts.add(lut);
                    if (normal == null && all[item.b].name().startsWith("N_")) normal = item;
                }
                if (normal == null) continue;
                for (String[] f : INDIA_FILTERS) {
                    V0.z filter = V0.z.valueOf(f[0]);
                    String lut = lut(filter);
                    int name = res.getIdentifier(f[1], "string", pkg);
                    int icon = res.getIdentifier(f[2], "drawable", pkg);
                    if (lut == null || have.contains(filter.ordinal()) || luts.contains(lut)
                            || res.getIdentifier(lut, "raw", pkg) == 0 || name == 0 || icon == 0) {
                        continue;
                    }
                    // Same type and group as the list's own normal filters; -1 matches no cloud filter.
                    list.add(new O0.d(normal.i, normal.a, filter.ordinal(), name, icon, ++order, -1));
                    luts.add(lut);
                }
            }
        } catch (Throwable t) {
            android.util.Log.e("CamMod", "indiaFilters failed", t);
        }
    }

    static String lut(V0.z filter) {
        return filter == null || filter.c == null || filter.c.length == 0 ? null : filter.c[0];
    }

    // ----- settings screen -----

    // Lab preferences of CameraAdvancePreferenceFragment.Wa(); most titles only exist in
    // English and Chinese. All 14 keys are still in 6.2's Wa().
    private static final String[][] LAB_TITLES = {
            { "pref_video_capture_repeating", "lab_video_capture_repeating" },
            { "pref_camera_facedetection_key", "lab_facedetection" },
            { "pref_camera_facedetection_auto_hidden_key", "lab_facedetection_auto_hidden" },
            { "pref_camera_video_show_faceview", "lab_video_show_faceview" },
            { "pref_camera_portrait_with_facebeauty_key", "lab_portrait_with_facebeauty" },
            { "pref_camera_dual_enable_key", "lab_dual_enable" },
            { "pref_camera_dual_sat_enable_key", "lab_dual_sat_enable" },
            { "pref_camera_mfnr_sat_enable_key", "lab_mfnr_sat_enable" },
            { "pref_camera_sr_enable_key", "lab_sr_enable" },
            { "pref_camera_parallel_process_enable_key", "lab_parallel_process_enable" },
            { "pref_camera_quick_shot_anim_enable_key", "lab_quick_shot_anim_enable" },
            { "pref_camera_video_sat_enable_key", "lab_video_sat_enable" },
            { "pref_camera_touch_focus_delay_key", "lab_touch_focus_delay" },
            { "pref_camera_quick_shot_enable_key", "lab_quick_shot_enable" },
    };

    /** End of BasePreferenceFragment.pd(), after te(), Ce() and Re() wired the camera's own. */
    public static void addSettings(PreferenceFragmentCompat fragment) {
        String name = fragment.getClass().getName();
        try {
            Context ctx = fragment.getContext();
            PreferenceScreen screen = fragment.getPreferenceScreen();
            if (ctx == null || screen == null) return;
            if (name.equals("com.android.camera.fragment.settings.CameraAdvancePreferenceFragment")) {
                for (String[] t : LAB_TITLES) {
                    Preference p = screen.findPreference(t[0]);
                    if (p != null) p.setTitle(I18n.get(ctx, t[1]));
                }
            } else if (name.equals("com.android.camera.fragment.settings.CameraCommonPreferenceFragment")) {
                new SettingsBuilder(ctx, screen).build();
            }
        } catch (Throwable t) {
            android.util.Log.e("CamMod", "addSettings failed", t);
        }
    }

    static final class SettingsBuilder {
        final Context ctx;
        final PreferenceScreen screen;
        PreferenceCategory cat;

        SettingsBuilder(Context ctx, PreferenceScreen screen) {
            this.ctx = ctx;
            this.screen = screen;
        }

        void build() {
            cat = new PreferenceCategory(ctx);
            cat.setKey("cammod_category");
            cat.setTitle(I18n.get(ctx, "category"));
            screen.addPreference(cat);

            simple(COLOR_ICONS, "color_icons_title", "color_icons_summary", true, false);
            simple(BRIGHTNESS, "brightness_title", "brightness_summary", false, false);

            final OwnedCheckBox colorOn = check(THEME_COLOR_ON, "theme_color_title",
                    "theme_color_summary", bool(THEME_COLOR_ON, false));
            final Preference color = new Preference(ctx);
            color.setKey("cammod_theme_color_pick");
            color.setTitle(I18n.get(ctx, "theme_color_pick"));
            color.setPersistent(false);
            color.setSummary(ColorPicker.hex(integer(THEME_COLOR, DEFAULT_THEME_COLOR)));
            // v1.5's Monet switch returns before themeColor(), so ours does nothing while it
            // is on; grey it out the way the camera greys out its own tint picker.
            final TwoStatePreference monet = screen.findPreference("pref_monet_color_key");
            final boolean monetOn = monet != null && monet.isChecked();
            colorOn.setEnabled(!monetOn);
            color.setEnabled(!monetOn && colorOn.isChecked());
            if (monet != null) {
                final Preference.OnPreferenceChangeListener stock = monet.getOnPreferenceChangeListener();
                monet.setOnPreferenceChangeListener((p, v) -> {
                    boolean ok = stock == null || stock.onPreferenceChange(p, v);
                    if (ok && v instanceof Boolean) {
                        colorOn.setEnabled(!(Boolean) v);
                        color.setEnabled(!(Boolean) v && colorOn.isChecked());
                    }
                    return ok;
                });
            }
            color.setOnPreferenceClickListener(p -> {
                ColorPicker.show(ctx, integer(THEME_COLOR, DEFAULT_THEME_COLOR), DEFAULT_THEME_COLOR, c -> {
                    put(THEME_COLOR, c);
                    color.setSummary(ColorPicker.hex(c));
                    askRestart();
                });
                return true;
            });
            colorOn.own((p, v) -> {
                put(THEME_COLOR_ON, v);
                color.setEnabled((Boolean) v);
                askRestart();
                return true;
            });
            cat.addPreference(color);

            final OwnedCheckBox wmOn = check(WATERMARK_ON, "watermark_title",
                    "watermark_summary", bool(WATERMARK_ON, false));
            final Preference maker = text(WATERMARK_MAKER, "watermark_maker", wmOn.isChecked());
            final Preference device = text(WATERMARK_DEVICE, "watermark_device", wmOn.isChecked());
            wmOn.own((p, v) -> {
                put(WATERMARK_ON, v);
                maker.setEnabled((Boolean) v);
                device.setEnabled((Boolean) v);
                return true;
            });

            if (livePhotoSupported()) simple(LIVE_PHOTO, "live_photo_title", "live_photo_summary", true, true);
            simple(INDIA, "india_title", "india_summary", false, true);
            simple(BLACK_LEICA, "black_leica_title", "black_leica_summary", false, false);
            simple(SUBTITLES, "subtitles_title", "subtitles_summary", false, false);

            // themeColor() overrides the camera's own tint picker while ours is on, so grey it
            // out. A dependency, not setEnabled(): the camera's onResume() re-enables it by Monet.
            // Last, so a failure here cannot drop the rows above.
            Preference tint = screen.findPreference("pref_tint_color");
            if (tint != null) {
                colorOn.setDisableDependentsState(true);
                try {
                    tint.setDependency(colorOn.getKey());
                } catch (IllegalStateException e) {
                    // A key left behind would throw again in onAttached() and crash the page.
                    tint.setDependency(null);
                    throw e;
                }
            }
        }

        OwnedCheckBox check(String key, String title, String summary, boolean checked) {
            OwnedCheckBox p = new OwnedCheckBox(ctx);
            p.setKey("cammod_" + key);
            p.setTitle(I18n.get(ctx, title));
            p.setSummary(I18n.get(ctx, summary));
            p.setPersistent(false);
            p.setChecked(checked);
            cat.addPreference(p);
            return p;
        }

        void simple(final String key, String title, String summary, boolean def, final boolean restart) {
            OwnedCheckBox p = check(key, title, summary, bool(key, def));
            p.own((pref, v) -> {
                put(key, v);
                if (restart) askRestart();
                return true;
            });
        }

        Preference text(final String key, final String titleKey, boolean enabled) {
            final Preference p = new Preference(ctx);
            p.setKey("cammod_" + key);
            p.setTitle(I18n.get(ctx, titleKey));
            p.setPersistent(false);
            p.setEnabled(enabled);
            summarize(p, string(key));
            p.setOnPreferenceClickListener(pref -> {
                TextInput.show(ctx, I18n.get(ctx, titleKey), string(key), v -> {
                    put(key, v);
                    summarize(p, v);
                });
                return true;
            });
            cat.addPreference(p);
            return p;
        }

        void summarize(Preference p, String value) {
            p.setSummary(value == null || value.isEmpty() ? I18n.get(ctx, "not_set") : value);
        }

        void askRestart() {
            // 6.2 miuix: the builder setters return void.
            miuix.appcompat.app.AlertDialog.a b = new miuix.appcompat.app.AlertDialog.a(ctx);
            b.n(I18n.get(ctx, "restart_message"));
            b.B(I18n.get(ctx, "restart_now"), (d, w) -> restart(ctx));
            b.s(I18n.get(ctx, "restart_later"), null);
            b.K();
        }
    }

    /**
     * Values read in static initialisers only change in a new process. The relaunch is
     * scheduled with AlarmManager: an activity started from this process would die with it.
     */
    static void restart(Context ctx) {
        Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            PendingIntent pi = PendingIntent.getActivity(ctx, 0, launch,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_CANCEL_CURRENT);
            AlarmManager am = ctx.getSystemService(AlarmManager.class);
            if (am != null) am.set(AlarmManager.RTC, System.currentTimeMillis() + 500, pi);
        }
        if (ctx instanceof Activity) ((Activity) ctx).finishAffinity();
        android.os.Process.killProcess(android.os.Process.myPid());
    }
}

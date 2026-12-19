package com.jaccdroid.xperiaparts;

import android.content.Context;
import android.content.Intent;
import android.os.SystemProperties;
import android.provider.Settings;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Modem config for devices whose modem picks MCFG profiles (ro.vendor.xperiaparts.modem=mcfg).
 * ModemConfig sets persist.vendor.somc.cust.modemX from the SIM; init copies it to
 * persist.vendor.somc.simX, which Sony's switcher applies at boot from <confdir>/<id>/modem.conf.
 * Forcing a config sets the system props persist.sys.xperiaparts.modemX_{mode,id}, which init
 * uses instead (XperiaParts can read vendor props but not set them).
 */
public final class McfgModem {

    private static final String TAG = "XperiaPartsMcfg";

    public static final String AUTO = "auto";
    private static final String FORCED = "forced";
    /** "Not now" or Follow the SIM off: init applies modem0_keep_id, the config already loaded */
    private static final String KEEP = "keep";
    private static final String MODE_PROP = "persist.sys.xperiaparts.modem0_mode";
    private static final String KEEP_ID_PROP = "persist.sys.xperiaparts.modem0_keep_id";
    /** ICCID "Not now" was chosen for ("" when kept because Follow the SIM is off) */
    private static final String KEEP_ICCID_PROP = "persist.sys.xperiaparts.modem0_keep_iccid";
    /** ICCIDs (space separated) of the SIMs a profile was forced for; other SIMs stay automatic */
    private static final String FORCED_ICCID_PROP = "persist.sys.xperiaparts.modem0_forced_iccid";

    public static final class Profile {
        public final String id;
        public final String path;

        Profile(String id, String path) {
            this.id = id;
            this.path = path;
        }

        /** "mcfg_sw/generic/euro/dtelekom/vl/hu/mcfg_sw.mbn" -> "euro/dtelekom/vl/hu" */
        public String label() {
            return McfgModem.label(path);
        }
    }

    private McfgModem() {}

    public static boolean isSupported() {
        return "mcfg".equals(SystemProperties.get("ro.vendor.xperiaparts.modem", ""));
    }

    private static File confDir() {
        return new File(SystemProperties.get("ro.vendor.xperiaparts.modem.confdir", "/vendor/modemconf"));
    }

    public static String label(String path) {
        if (path == null || path.isEmpty())
            return "";
        String s = path;
        if (s.startsWith("mcfg_sw/"))
            s = s.substring("mcfg_sw/".length());
        if (s.startsWith("generic/"))
            s = s.substring("generic/".length());
        if (s.endsWith("/mcfg_sw.mbn"))
            s = s.substring(0, s.length() - "/mcfg_sw.mbn".length());
        return s;
    }

    private static String readConf(File file) {
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty())
                    return line;
            }
        } catch (IOException e) {
            Log.w(TAG, "Can't read " + file + ": " + e);
        }
        return "";
    }

    /** One entry per distinct profile, named after the first SIM config id that uses it. */
    public static List<Profile> profiles() {
        final Map<String, Profile> byPath = new LinkedHashMap<>();
        final File[] dirs = confDir().listFiles(File::isDirectory);
        if (dirs == null)
            return new ArrayList<>();
        Arrays.sort(dirs, (a, b) -> a.getName().compareTo(b.getName()));
        for (File dir : dirs) {
            final String path = readConf(new File(dir, "modem.conf"));
            if (!path.isEmpty() && !byPath.containsKey(path))
                byPath.put(path, new Profile(dir.getName(), path));
        }
        final List<Profile> profiles = new ArrayList<>(byPath.values());
        profiles.sort((a, b) -> a.label().compareTo(b.label()));
        return profiles;
    }

    /** The profile the switcher last loaded into the modem. */
    public static String activeProfile() {
        return activeProfile(0);
    }

    /** The SIM config id ModemConfig picked for the inserted SIM ("" without a SIM). */
    public static String simConfigId() {
        return SystemProperties.get("persist.vendor.somc.cust.modem0", "");
    }

    /** The SIM config id the switcher applies at the next boot. */
    public static String selectedId() {
        return SystemProperties.get("persist.vendor.somc.sim0", "");
    }

    public static boolean isForced() {
        return FORCED.equals(SystemProperties.get(MODE_PROP, AUTO));
    }

    public static boolean isKept() {
        return KEEP.equals(SystemProperties.get(MODE_PROP, AUTO));
    }

    public static String forcedId() {
        return SystemProperties.get("persist.sys.xperiaparts.modem0_id", "");
    }

    /** Forces a profile for the SIMs in the phone now; a different SIM later stays automatic. */
    public static void force(Context context, String id) {
        final StringBuilder iccids = new StringBuilder();
        final int slots = Math.max(1, context.getSystemService(TelephonyManager.class).getPhoneCount());
        for (int slot = 0; slot < slots; slot++) {
            final String iccid = iccid(context, slot);
            if (!iccid.isEmpty())
                iccids.append(iccids.length() == 0 ? "" : " ").append(iccid);
        }
        Log.i(TAG, "Forcing modem config " + id + " for this SIM");
        SystemProperties.set(FORCED_ICCID_PROP, iccids.toString());
        SystemProperties.set("persist.sys.xperiaparts.modem0_id", id);
        SystemProperties.set(MODE_PROP, FORCED);
    }

    /**
     * Whether the forced profile is for this SIM. A profile forced before SIMs were recorded
     * (no ICCID on record) counts for any SIM.
     */
    public static boolean isForcedFor(String iccid) {
        if (forcedId().isEmpty() || !FORCED.equals(SystemProperties.get(MODE_PROP, AUTO))
                && SystemProperties.get(FORCED_ICCID_PROP, "").isEmpty())
            return false;
        final String forced = SystemProperties.get(FORCED_ICCID_PROP, "");
        if (forced.isEmpty())
            return true;
        for (String one : forced.split(" "))
            if (one.equals(iccid))
                return true;
        return false;
    }

    /** Whether a SIM in the phone now has a forced profile. */
    public static boolean isForcedHere(Context context) {
        final int slots = Math.max(1, context.getSystemService(TelephonyManager.class).getPhoneCount());
        for (int slot = 0; slot < slots; slot++) {
            final String iccid = iccid(context, slot);
            if (!iccid.isEmpty() && isForcedFor(iccid))
                return true;
        }
        return false;
    }

    public static void setAutomatic() {
        Log.i(TAG, "Modem config follows the SIM");
        SystemProperties.set(MODE_PROP, AUTO);
    }

    /** "Automatic" in the picker: also forget which SIMs had a forced profile. */
    public static void clearForced() {
        SystemProperties.set(FORCED_ICCID_PROP, "");
        SystemProperties.set("persist.sys.xperiaparts.modem0_id", "");
        setAutomatic();
    }

    /** The mode for this SIM: its forced profile, or ModemConfig's pick. */
    private static void applyModeFor(String iccid) {
        final String mode = isForcedFor(iccid) ? FORCED : AUTO;
        if (!mode.equals(SystemProperties.get(MODE_PROP, AUTO)))
            SystemProperties.set(MODE_PROP, mode);
    }

    /** Before Restart in the prompt: load this SIM's profile at the next boot. */
    public static void applyForThisSim(Context context) {
        applyModeFor(iccid(context));
    }

    /** XperiaParts's "Follow the SIM" switch, shared with CustomizationSelector (on by default). */
    public static boolean followsSim(Context context) {
        return Settings.System.getInt(context.getContentResolver(), Constants.CS_FOLLOW_SIM, 1) == 1;
    }

    private static String iccid(Context context) {
        return iccid(context, 0);
    }

    static String iccid(Context context, int slot) {
        final SubscriptionInfo info = context.getSystemService(SubscriptionManager.class)
                .getActiveSubscriptionInfoForSimSlotIndex(slot);
        return info != null && info.getIccId() != null ? info.getIccId() : "";
    }

    /** SIM config id whose modem.conf names the profile the modem has loaded, or null. */
    private static String activeId() {
        final String active = label(activeProfile());
        for (Profile profile : profiles())
            if (profile.label().equals(active))
                return profile.id;
        return null;
    }

    /**
     * Keep the loaded config: for this SIM after "Not now" (iccid), or until Follow the SIM is
     * turned back on (iccid ""). Returns false if the loaded config has no SIM config id.
     */
    public static boolean keepCurrent(Context context, String iccid) {
        final String id = activeId();
        if (id == null) {
            Log.w(TAG, "No SIM config id for the loaded profile " + activeProfile());
            return false;
        }
        Log.i(TAG, "Keeping modem config " + id + (iccid.isEmpty() ? "" : " for this SIM"));
        SystemProperties.set(KEEP_ICCID_PROP, iccid);
        SystemProperties.set(KEEP_ID_PROP, id);
        SystemProperties.set(MODE_PROP, KEEP);
        return true;
    }

    /** "Not now" in the restart prompt. */
    public static void keepForThisSim(Context context) {
        keepCurrent(context, iccid(context));
    }

    /**
     * Ask to restart when the SIM needs a different config than the loaded one, as
     * CustomizationSelector does on the *_tar.mbn devices. Run after ModemConfig had a moment to
     * set persist.vendor.somc.cust.modem0 for the SIM.
     */
    public static void checkRestart(Context context) {
        if (!isSupported())
            return;
        final int simState = context.getSystemService(TelephonyManager.class).getSimState(0);
        if (simState != TelephonyManager.SIM_STATE_READY && simState != TelephonyManager.SIM_STATE_LOADED) {
            Log.d(TAG, "checkRestart: SIM state " + simState + ", nothing to check");
            return;
        }
        final String iccid = iccid(context);
        if (iccid.isEmpty()) {
            Log.d(TAG, "checkRestart: no ICCID for slot 0");
            return;
        }
        // Forced before SIMs were recorded: it's for the SIM in the phone now
        if (isForced() && SystemProperties.get(FORCED_ICCID_PROP, "").isEmpty())
            SystemProperties.set(FORCED_ICCID_PROP, iccid);
        final boolean forcedHere = isForcedFor(iccid);
        final String active = label(activeProfile());
        final String wanted = label(pathFor(forcedHere ? forcedId() : simConfigId()));
        Log.d(TAG, "checkRestart: active " + active + ", wanted " + wanted
                + (forcedHere ? " (forced for this SIM)" : "") + ", mode "
                + SystemProperties.get(MODE_PROP, AUTO));
        if (active.isEmpty() || wanted.isEmpty())
            return;
        if (wanted.equals(active)) {
            // This SIM's profile is loaded: nothing is being kept any more
            applyModeFor(iccid);
            return;
        }
        // A profile picked for this SIM is offered whatever the switch says
        if (!forcedHere && !followsSim(context)) {
            if (!isKept() || !SystemProperties.get(KEEP_ICCID_PROP, "").isEmpty())
                keepCurrent(context, "");
            return;
        }
        if (isKept() && iccid.equals(SystemProperties.get(KEEP_ICCID_PROP, "")))
            return;
        Log.i(TAG, "SIM needs " + wanted + ", the modem has " + active + ": asking to restart");
        context.startActivity(new Intent(context, ModemRestartActivity.class)
                .putExtra(ModemRestartActivity.EXTRA_CURRENT, active)
                .putExtra(ModemRestartActivity.EXTRA_NEW, wanted)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }

    /** Profile path for a SIM config id, from its modem.conf (the default one if it has none). */
    public static String pathFor(String id) {
        if (id == null || id.isEmpty())
            return readConf(new File(confDir(), "modem.conf"));
        final File conf = new File(new File(confDir(), id), "modem.conf");
        return conf.exists() ? readConf(conf) : readConf(new File(confDir(), "modem.conf"));
    }

    /** Modem status (see Modem.readStatus): active profile, SIM config, selection. */
    public static String statusText(Context context) {
        final String active = label(activeProfile());
        // ModemConfig's prop is persistent and keeps the last SIM's id after the SIM is removed
        final String unavailable = SimStatus.unavailable(context, 0);
        final String sim = unavailable != null ? unavailable : Modem.simLabel(context, 0);
        final String selection = isForced()
                ? context.getString(R.string.modem_status_forced, forcedId())
                : isKept() ? context.getString(R.string.modem_status_kept)
                : context.getString(R.string.modem_status_auto);
        // What the switcher will load next boot, if that differs from what's active
        final String next = label(pathFor(selectedId()));
        final String activeText = active.isEmpty() ? context.getString(R.string.modem_status_none)
                : (!next.isEmpty() && !next.equals(active)
                        ? context.getString(R.string.modem_status_pending, active, next) : active);
        return context.getString(R.string.modem_status_summary, activeText,
                sim.isEmpty() ? context.getString(R.string.modem_status_none) : sim, selection);
    }

    /**
     * The profile the modem loaded at this boot. sony.modemswitcher.modem_name_N names what's
     * staged for the next boot once the SIM's config changes, so init keeps a copy from the
     * switcher's first run (vendor.xperiaparts.modem_loaded_N).
     */
    public static String activeProfile(int slot) {
        final String loaded = SystemProperties.get("vendor.xperiaparts.modem_loaded_" + slot, "");
        return !loaded.isEmpty() ? loaded
                : SystemProperties.get("sony.modemswitcher.modem_name_" + slot, "");
    }
}

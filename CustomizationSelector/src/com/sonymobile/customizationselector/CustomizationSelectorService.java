package com.sonymobile.customizationselector;

import android.app.IntentService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.UserManager;
import android.provider.Settings;
import android.provider.Settings.Secure;

public class CustomizationSelectorService extends IntentService {
    /** XperiaParts's "Follow the SIM" switch (Settings.System, 1 by default). */
    static final String FOLLOW_SIM = "cs_follow_sim";


    private static final String TAG = "CustomizationSelectorService";
    public static final String EVALUATE_ACTION = "evaluate_action";

    public CustomizationSelectorService() {
        super(CustomizationSelectorService.class.getName());
    }

    public static synchronized void evaluateCarrierBundle(Context context) {
        try {
            CSLog.logVersion(context, TAG);
            CSLog.logSimValues(context, TAG);

            if (!CommonUtil.isDirectBootEnabled()) {
                UserManager userManager = context.getSystemService(UserManager.class);
                if (userManager != null && !userManager.isUserUnlocked()) {
                    CSLog.d(TAG, "user is locked. private app data storage is not available.");
                    return;
                }
            }

            // No SIM: carrier config changes still arrive (sub id -1, which matches the "default"
            // data sub when there's none), and the no-SIM fallback config would look like a needed
            // switch. The dialog only acts on a loaded SIM, so don't evaluate without one.
            if (!CommonUtil.isSIMLoaded(context, CommonUtil.getDefaultSubId(context))) {
                CSLog.d(TAG, "evaluateCarrierBundle - No SIM loaded, nothing to evaluate.");
                return;
            }

            // XperiaParts "Follow the SIM" off: keep the current modem config. The key isn't saved,
            // so turning it back on evaluates the SIM again at the next boot or SIM change.
            if (Settings.System.getInt(context.getContentResolver(), FOLLOW_SIM, 1) == 0) {
                CSLog.d(TAG, "evaluateCarrierBundle - Follow the SIM is off, keeping the current config.");
                return;
            }

            Configurator configurator = new Configurator(context, CommonUtil.getCarrierBundle(context));
            if (configurator.isNewConfigurationNeeded()) {
                context.getPackageManager().setComponentEnabledSetting(new ComponentName(context, CustomizationSelectorActivity.class),
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.COMPONENT_ENABLED_STATE_ENABLED);

                if (isUserSetupComplete(context)) {
                    CSLog.d(TAG, "evaluateCarrierBundle - Need to reboot, starting dialog.");
                    // Over the current app rather than as the home screen, so "Not now" goes back
                    // to it (the dialog locks the status and navigation bars while it's up)
                    Intent intent = new Intent(context, CustomizationSelectorActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    context.startActivity(intent);
                } else
                    CSLog.d(TAG, "evaluateCarrierBundle - Need to reboot, user setup not complete");
            } else {
                configurator.saveConfigurationKey();
                CSLog.d(TAG, "evaluateCarrierBundle - No new configuration.");

                ModemSwitcher.undoReApplyModem(context);
            }
        } catch (Exception e) {
            CSLog.e(TAG, "evaluateCarrierBundle - ERROR: ", e);
        }
    }

    private static boolean isUserSetupComplete(Context context) {
        return Secure.getInt(context.getContentResolver(), Secure.USER_SETUP_COMPLETE, 0) != 0;
    }

    @Override
    protected void onHandleIntent(Intent intent) {
        if (EVALUATE_ACTION.equals(intent != null ? intent.getAction() : ""))
            evaluateCarrierBundle(this);
    }
}

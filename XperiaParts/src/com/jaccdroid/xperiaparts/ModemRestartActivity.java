package com.jaccdroid.xperiaparts;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.StatusBarManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.PowerManager;

/**
 * The restart prompt for MCFG devices (tama), laid out like CustomizationSelector's on the
 * *_tar.mbn devices: current and new modem config, Restart or Not now.
 */
public class ModemRestartActivity extends Activity {

    static final String EXTRA_CURRENT = "current";
    static final String EXTRA_NEW = "new";

    private AlertDialog mDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setShowWhenLocked(true);
        // Nothing else to tap while it's up, like CustomizationSelector's
        getSystemService(StatusBarManager.class).disable(StatusBarManager.DISABLE_MASK);
        mDialog = new AlertDialog.Builder(this)
                .setCancelable(false)
                .setMessage(getString(R.string.modem_restart_desc) + "\n\n"
                        + getString(R.string.modem_restart_current, getIntent().getStringExtra(EXTRA_CURRENT)) + "\n"
                        + getString(R.string.modem_restart_new, getIntent().getStringExtra(EXTRA_NEW)))
                .setPositiveButton(R.string.modem_restart_button, (d, which) -> restart())
                .setNegativeButton(R.string.modem_restart_not_now, (d, which) -> {
                    McfgModem.keepForThisSim(this);
                    Modem.notifyStatus(this);
                    finish();
                })
                .create();
        mDialog.setCanceledOnTouchOutside(false);
        mDialog.show();
    }

    private void restart() {
        // init copies this SIM's profile (forced, or ModemConfig's pick) to persist.vendor.somc.sim0
        // when the mode changes: give it a moment before the reboot
        McfgModem.applyForThisSim(this);
        new Handler().postDelayed(() -> getSystemService(PowerManager.class).reboot(null), 500);
    }

    @Override
    protected void onDestroy() {
        getSystemService(StatusBarManager.class).disable(StatusBarManager.DISABLE_NONE);
        if (mDialog != null)
            mDialog.dismiss();
        super.onDestroy();
    }
}

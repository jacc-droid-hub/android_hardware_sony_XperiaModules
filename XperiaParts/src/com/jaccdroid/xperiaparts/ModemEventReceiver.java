package com.jaccdroid.xperiaparts;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.telephony.CarrierConfigManager;

/**
 * Keeps the modem config notification current: SIM, airplane mode and switcher changes. On
 * QCOM devices it first applies the forced profile or the IR.51/IR.92 fallback (SIM loaded =
 * carrier config changed).
 */
public class ModemEventReceiver extends BroadcastReceiver {

    // Sent by CustomizationSelector after it publishes what the switcher applied
    public static final String ACTION_MODEM_STATUS_CHANGED =
            "com.jaccdroid.xperiaparts.action.MODEM_STATUS_CHANGED";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null)
            return;
        if (Modem.type(context) == Modem.Type.QCOM) {
            final PendingResult result = goAsync();
            QcomModem.enforce(context, () -> {
                Modem.notifyStatus(context);
                result.finish();
            });
            return;
        }
        if (Modem.type(context) == Modem.Type.MCFG
                && CarrierConfigManager.ACTION_CARRIER_CONFIG_CHANGED.equals(intent.getAction())) {
            // ModemConfig sets the SIM's config id from the same SIM change: give it a moment
            final PendingResult result = goAsync();
            new Handler().postDelayed(() -> {
                McfgModem.checkRestart(context);
                Modem.notifyStatus(context);
                result.finish();
            }, 3000);
            return;
        }
        Modem.notifyStatus(context);
    }
}

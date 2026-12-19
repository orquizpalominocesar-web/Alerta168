package pe.bomberos.alerta168;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Vuelve a encender la vigilancia cuando el celular se reinicia o se actualiza la app. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Prefs.activo(context)) {
            try {
                context.startForegroundService(new Intent(context, MonitorService.class));
            } catch (Exception ignored) {
            }
        }
    }
}

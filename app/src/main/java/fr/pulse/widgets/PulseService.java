package fr.pulse.widgets;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/**
 * Service résident (mode A). Il ne fait rien en boucle : il attend les signaux du système
 * (déverrouillage, écran allumé ou éteint, minute qui passe écran allumé, branchement)
 * et ne travaille que quelques millisecondes à chacun.
 * Sa notification n'apparaît pas tant que Pulse n'a pas le droit d'envoyer des notifications.
 */
public class PulseService extends Service {
    /** Lu par les widgets : l'horloge en image n'est affichée que si ce service tourne. */
    static volatile boolean running;

    private static final int NOTIF_ID = 1;
    private static final String CHANNEL = "service";

    private final Handler handler = new Handler(Looper.getMainLooper());
    /** Processeur mesuré 4 s plus tard : juste après le déverrouillage, il tourne toujours fort. */
    private final Runnable refresh = () -> Updater.requestAsync(this, 4000, null);

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent intent) {
            String action = intent.getAction();
            if (action == null) return;
            switch (action) {
                case Intent.ACTION_USER_PRESENT:
                    // Petit délai : on laisse passer l'animation de déverrouillage.
                    handler.removeCallbacks(refresh);
                    handler.postDelayed(refresh, 400);
                    break;
                case Intent.ACTION_SCREEN_OFF:
                    handler.removeCallbacks(refresh);
                    Updater.recordOnly(c);
                    break;
                case Intent.ACTION_SCREEN_ON:
                case Intent.ACTION_TIME_TICK:
                case Intent.ACTION_TIME_CHANGED:
                case Intent.ACTION_TIMEZONE_CHANGED:
                    // Nouvelle heure dessinée (le « top » de chaque minute n'arrive qu'écran allumé).
                    Updater.tickAsync(c);
                    break;
                case Intent.ACTION_POWER_CONNECTED:
                case Intent.ACTION_POWER_DISCONNECTED:
                    handler.removeCallbacks(refresh);
                    handler.postDelayed(refresh, 1500);
                    break;
                default:
                    break;
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Service des widgets", NotificationManager.IMPORTANCE_MIN);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
        goForeground();

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_POWER_CONNECTED);
        f.addAction(Intent.ACTION_POWER_DISCONNECTED);
        // Ces signaux sont réservés au système : aucune autre appli ne peut les envoyer.
        registerReceiver(receiver, f, Context.RECEIVER_EXPORTED);
        running = true;
        Updater.tickAsync(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        goForeground();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        Updater.redrawAsync(this, null); // repasse à l'horloge du système
        handler.removeCallbacksAndMessages(null);
        try {
            unregisterReceiver(receiver);
        } catch (IllegalArgumentException ignored) {
            // déjà retiré
        }
        super.onDestroy();
    }

    /**
     * Changement de thème du système (nouveau fond d'écran, donc nouvelle palette Material You) :
     * on redessine, la couleur d'accent automatique suit.
     */
    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        handler.postDelayed(() -> Updater.redrawAsync(this, null), 1500);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void goForeground() {
        PendingIntent open = PendingIntent.getActivity(this, 3, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Pulse")
                .setContentText("Mise à jour des widgets au déverrouillage")
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
    }
}

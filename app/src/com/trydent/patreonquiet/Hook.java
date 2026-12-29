package com.trydent.patreonquiet;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.UserHandle;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * Patreon restores its last episode, with an active media session and a player notification, whenever anything
 * binds its MediaBrowserService (Bluetooth does so at every boot). Until something plays in this process, this
 * module drops the media notification and keeps the session inactive. The first PLAYING state or startForeground
 * call opens the gate for the rest of the process's life. Browsing and play commands are not touched, so
 * Android Auto still works. startForeground is never blocked: skipping it would crash the app.
 * Log tag: PatreonQuiet.
 */
public class Hook extends XposedModule {
    static final String TAG = "PatreonQuiet";
    static final String TARGET = "com.patreon.android";

    private volatile boolean played;
    private boolean installed;
    /** Sessions that asked to be active before anything played. Guarded by itself. */
    private final Set<MediaSession> waiting = Collections.newSetFromMap(new WeakHashMap<>());

    @Override
    public void onPackageLoaded(PackageLoadedParam param) {
        if (installed || !TARGET.equals(param.getPackageName())) return;
        installed = true;
        int count = 0;
        for (Class<?> c : new Class<?>[] {NotificationManager.class, Service.class, MediaSession.class}) {
            for (Method m : c.getDeclaredMethods()) {
                try {
                    if (install(m)) count++;
                } catch (Throwable t) {
                    log(Log.WARN, TAG, "could not hook " + m, t);
                }
            }
        }
        log(Log.INFO, TAG, "hooks installed: " + count);
    }

    private boolean install(Method m) {
        Class<?>[] p = m.getParameterTypes();
        switch (m.getName()) {
            case "notify":       // (String, int, Notification); the two-argument form calls this one
            case "notifyAsUser": // (String, int, Notification, UserHandle)
                if (p.length < 3 || p[2] != Notification.class) return false;
                if (p.length > 3 && p[3] != UserHandle.class) return false;
                protect(m).intercept(chain -> {
                    if (!played && isMedia((Notification) chain.getArg(2))) {
                        log(Log.INFO, TAG, "media notification hidden, nothing played yet");
                        return null;
                    }
                    return chain.proceed();
                });
                return true;
            case "startForeground":
                if (p.length < 2 || p[1] != Notification.class) return false;
                protect(m).intercept(chain -> {
                    if (isMedia((Notification) chain.getArg(1))) open("startForeground");
                    return chain.proceed();
                });
                return true;
            case "setActive":
                if (p.length != 1 || p[0] != boolean.class) return false;
                protect(m).intercept(chain -> {
                    MediaSession s = (MediaSession) chain.getThisObject();
                    synchronized (waiting) {
                        if (!(Boolean) chain.getArg(0)) {
                            waiting.remove(s);
                        } else if (!played) {
                            waiting.add(s);
                            return null;
                        }
                    }
                    return chain.proceed();
                });
                return true;
            case "setPlaybackState":
                if (p.length != 1 || p[0] != PlaybackState.class) return false;
                protect(m).intercept(chain -> {
                    PlaybackState st = (PlaybackState) chain.getArg(0);
                    if (st != null && st.getState() == PlaybackState.STATE_PLAYING) open("playing");
                    return chain.proceed();
                });
                return true;
            default:
                return false;
        }
    }

    private XposedInterface.HookBuilder protect(Method m) {
        return hook(m).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE);
    }

    private static boolean isMedia(Notification n) {
        return n != null && n.extras != null && n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION);
    }

    private void open(String why) {
        if (played) return;
        MediaSession[] sessions;
        synchronized (waiting) {
            if (played) return;
            played = true;
            sessions = waiting.toArray(new MediaSession[0]);
            waiting.clear();
        }
        log(Log.INFO, TAG, "showing the player: " + why);
        for (MediaSession s : sessions) {
            try {
                s.setActive(true);
            } catch (RuntimeException e) {
                log(Log.WARN, TAG, "session already gone", e);
            }
        }
    }
}

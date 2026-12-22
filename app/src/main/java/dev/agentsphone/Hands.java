package dev.agentsphone;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;

import rikka.shizuku.Shizuku;

/** Связь с Shizuku. Без его разрешения агент нажимать не может. */
final class Hands {
    static volatile IShell shell;

    private static final ServiceConnection CONNECTION = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            shell = IShell.Stub.asInterface(binder);
        }

        @Override
        public void onServiceDisconnected(ComponentName name) { shell = null; }
    };

    static boolean available() {
        try { return Shizuku.pingBinder(); }
        catch (RuntimeException e) { return false; }
    }

    static boolean granted() {
        return available() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
    }

    static void connect(Context c) {
        if (shell != null || !granted()) return;
        Shizuku.bindUserService(new Shizuku.UserServiceArgs(
                new ComponentName(c.getPackageName(), ShellService.class.getName()))
                .daemon(false).processNameSuffix("shell").version(1), CONNECTION);
    }
}

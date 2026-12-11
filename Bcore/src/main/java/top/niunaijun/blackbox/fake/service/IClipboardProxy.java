package top.niunaijun.blackbox.fake.service;

import android.content.Context;
import android.os.IBinder;

import java.lang.reflect.Method;

import black.android.content.BRClipboardManagerOreo;
import black.android.os.BRServiceManager;
import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.utils.MethodParameterUtils;
import top.niunaijun.blackbox.utils.Slog;

/**
 * Proxies {@code Context.CLIPBOARD_SERVICE} so clipboard calls from cloned apps
 * pass the host package name and user ID to {@code system_server}.
 */
public class IClipboardProxy extends BinderInvocationStub {
    public static final String TAG = "IClipboardProxy";

    public IClipboardProxy() {
        super(BRServiceManager.get().getService(Context.CLIPBOARD_SERVICE));
    }

    @Override
    protected Object getWho() {
        IBinder binder = BRServiceManager.get().getService(Context.CLIPBOARD_SERVICE);
        if (binder == null) {
            return null;
        }
        try {
            Class<?> stubClass = Class.forName("android.content.IClipboard$Stub");
            Method asInterface = stubClass.getMethod("asInterface", IBinder.class);
            return asInterface.invoke(null, binder);
        } catch (Throwable t) {
            Slog.w(TAG, "Failed to get IClipboard$Stub", t);
            return null;
        }
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService(Context.CLIPBOARD_SERVICE);
        try {
            if (BRClipboardManagerOreo.get()._check_sService() != null) {
                BRClipboardManagerOreo.get()._set_sService(proxyInvocation);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        MethodParameterUtils.replaceAllAppPkg(args);
        if (args != null) {
            int hostUserId = BlackBoxCore.getHostUserId();
            int virtualUserId = BActivityThread.getUserId();
            for (int i = args.length - 1; i >= 0; i--) {
                if (args[i] instanceof Integer) {
                    int val = (int) args[i];
                    if (val == virtualUserId && val != hostUserId) {
                        args[i] = hostUserId;
                    }
                    break;
                }
            }
        }
        return super.invoke(proxy, method, args);
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }
}

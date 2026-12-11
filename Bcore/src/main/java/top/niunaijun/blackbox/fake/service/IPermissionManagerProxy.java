package top.niunaijun.blackbox.fake.service;

import android.content.pm.PackageManager;

import java.lang.reflect.Method;

import black.android.app.BRActivityThread;
import black.android.app.BRContextImpl;
import black.android.os.BRServiceManager;
import black.android.permission.BRIPermissionManagerStub;
import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.fake.hook.MethodHook;
import top.niunaijun.blackbox.fake.service.base.ValueMethodProxy;
import top.niunaijun.blackbox.utils.MethodParameterUtils;
import top.niunaijun.blackbox.utils.Reflector;
import top.niunaijun.blackbox.utils.compat.BuildCompat;
import top.niunaijun.blackbox.utils.compat.HostPermissionCompat;


public class IPermissionManagerProxy extends BinderInvocationStub {
    public static final String TAG = "IPermissionManagerProxy";

    private static final String P = "permissionmgr";

    public IPermissionManagerProxy() {
        super(BRServiceManager.get().getService(P));
    }

    @Override
    protected Object getWho() {
        return BRIPermissionManagerStub.get().asInterface(BRServiceManager.get().getService(P));
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService("permissionmgr");
        BRActivityThread.getWithException()._set_sPermissionManager(proxyInvocation);
        
    }

    @Override
    protected void onBindMethod() {
        super.onBindMethod();
        addMethodHook(new ValueMethodProxy("addPermissionAsync", true));
        addMethodHook(new ValueMethodProxy("addPermission", true));
        addMethodHook(new ValueMethodProxy("performDexOpt", true));
        addMethodHook(new ValueMethodProxy("performDexOptIfNeeded", false));
        addMethodHook(new ValueMethodProxy("performDexOptSecondary", true));
        addMethodHook(new ValueMethodProxy("addOnPermissionsChangeListener", 0));
        addMethodHook(new ValueMethodProxy("removeOnPermissionsChangeListener", 0));
        addMethodHook(new ValueMethodProxy("checkDeviceIdentifierAccess", false));
        addMethodHook(new MethodHook() {
            @Override
            protected String getMethodName() {
                return "checkPermission";
            }

            @Override
            protected Object hook(Object who, Method method, Object[] args) throws Throwable {
                String perm = HostPermissionCompat.extractPermissionArg(args);
                if (HostPermissionCompat.isSpecialHostPermissionGranted(perm)) {
                    return PackageManager.PERMISSION_GRANTED;
                }
                MethodParameterUtils.replaceFirstAppPkg(args);
                replaceLastUserIdWithHost(args);
                try {
                    return method.invoke(who, args);
                } catch (Throwable ignored) {
                    return PackageManager.PERMISSION_DENIED;
                }
            }
        });
        addMethodHook(new MethodHook() {
            @Override
            protected String getMethodName() {
                return "checkUidPermission";
            }

            @Override
            protected Object hook(Object who, Method method, Object[] args) throws Throwable {
                String perm = HostPermissionCompat.extractPermissionArg(args);
                if (HostPermissionCompat.isSpecialHostPermissionGranted(perm)) {
                    return PackageManager.PERMISSION_GRANTED;
                }
                if (args != null) {
                    for (int i = args.length - 1; i >= 0; i--) {
                        if (args[i] instanceof Integer) {
                            args[i] = BlackBoxCore.getHostUid();
                            break;
                        }
                    }
                }
                try {
                    return method.invoke(who, args);
                } catch (Throwable ignored) {
                    return PackageManager.PERMISSION_DENIED;
                }
            }
        });
        addMethodHook(new MethodHook() {
            @Override
            protected String getMethodName() {
                return "shouldShowRequestPermissionRationale";
            }

            @Override
            protected Object hook(Object who, Method method, Object[] args) throws Throwable {
                MethodParameterUtils.replaceFirstAppPkg(args);
                replaceLastUserIdWithHost(args);
                try {
                    return method.invoke(who, args);
                } catch (Throwable ignored) {
                    return false;
                }
            }
        });
        if (BuildCompat.isOreo()) {
            addMethodHook(new ValueMethodProxy("notifyDexLoad", 0));
            addMethodHook(new ValueMethodProxy("notifyPackageUse", 0));
            addMethodHook(new ValueMethodProxy("setInstantAppCookie", false));
            addMethodHook(new ValueMethodProxy("isInstantApp", false));
        }
    }

    private static void replaceLastUserIdWithHost(Object[] args) {
        if (args == null) {
            return;
        }
        int hostUserId = BlackBoxCore.getHostUserId();
        for (int i = args.length - 1; i >= 0; i--) {
            if (args[i] instanceof Integer) {
                int userId = (Integer) args[i];
                if (userId >= 0 && userId != hostUserId) {
                    args[i] = hostUserId;
                }
                break;
            }
        }
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }

}

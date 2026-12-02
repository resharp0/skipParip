package io.github.resharp0.skipparip;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * LSPosed module: bypass PairIP/Play integrity license screen and RootBeer checks
 * in com.merascene.app. Mirrors skip_license.js (Frida spawn-mode script).
 *
 * Verified targets: com.merascene.app v1.1.3 (versionCode 21), pulled 2026-12-02.
 */
public final class MainHook implements IXposedHookLoadPackage {
    private static final String TAG = "SkipParip";
    private static final String TARGET = "com.merascene.app";

    @Override
    public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lpparam) {
        if (!TARGET.equals(lpparam.packageName)) {
            return;
        }
        Log.i(TAG, "handleLoadPackage process=" + lpparam.processName);
        XposedBridge.log(TAG + ": loading into " + lpparam.processName);

        hookLicense(lpparam.classLoader);
        hookRootBeer(lpparam.classLoader);
    }

    private static void hookLicense(ClassLoader cl) {
        hookVoid(cl, "com.pairip.licensecheck.LicenseClient", "checkLicense", Context.class,
                "checkLicense suppressed");
        hookVoid(cl, "com.pairip.licensecheck.LicenseClient", "initializeLicenseCheck",
                "initializeLicenseCheck suppressed");
        hookVoid(cl, "com.pairip.licensecheck.LicenseClient", "handleError",
                "com.pairip.licensecheck.LicenseCheckException", "handleError suppressed");
        hookVoid(cl, "com.pairip.licensecheck.LicenseClient", "processResponse",
                int.class, Bundle.class, "processResponse suppressed");
        hookReturn(cl, "com.pairip.licensecheck.LicenseClient", "isLocalCheckPassed",
                Boolean.TRUE, "isLocalCheckPassed -> true");
        hookReturn(cl, "com.pairip.licensecheck.LicenseClient", "performLocalInstallerCheck",
                Boolean.TRUE, "performLocalInstallerCheck -> true");

        // TrialClient.checkTrialStatus(Context) -> 1 (UNDER_TRIAL)
        try {
            XposedHelpers.findAndHookMethod("com.pairip.licensecheck.TrialClient", cl,
                    "checkTrialStatus", Context.class, new XC_MethodReplacement() {
                        @Override
                        protected Object replaceHookedMethod(MethodHookParam param) {
                            Log.i(TAG, "TrialClient.checkTrialStatus -> 1");
                            return Integer.valueOf(1);
                        }
                    });
            Log.i(TAG, "TrialClient hook OK");
        } catch (Throwable t) {
            Log.w(TAG, "TrialClient hook FAIL", t);
        }

        // LicenseClient.checkTrialStatus() -> TrialStatus.UNDER_TRIAL
        try {
            Class<?> ts = XposedHelpers.findClassIfExists("com.pairip.licensecheck.TrialStatus", cl);
            if (ts != null) {
                @SuppressWarnings({"unchecked", "rawtypes"})
                final Object underTrial = Enum.valueOf((Class<? extends Enum>) ts.asSubclass(Enum.class), "UNDER_TRIAL");
                XposedHelpers.findAndHookMethod("com.pairip.licensecheck.LicenseClient", cl,
                        "checkTrialStatus", new XC_MethodReplacement() {
                            @Override
                            protected Object replaceHookedMethod(MethodHookParam param) {
                                Log.i(TAG, "LicenseClient.checkTrialStatus -> UNDER_TRIAL");
                                return underTrial;
                            }
                        });
                Log.i(TAG, "LicenseClient.checkTrialStatus hook OK");
            }
        } catch (Throwable t) {
            Log.w(TAG, "LicenseClient.checkTrialStatus hook FAIL", t);
        }

        // Response signature validation — suppress (defense in depth).
        hookVoid(cl, "com.pairip.licensecheck.LicenseResponseHelper", "validateResponse",
                Bundle.class, String.class, "validateResponse suppressed");

        // Last resort: if LicenseActivity launches, close it.
        try {
            XposedHelpers.findAndHookMethod("com.pairip.licensecheck.LicenseActivity", cl,
                    "onStart", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            Log.i(TAG, "LicenseActivity.onStart -> finish()");
                            XposedHelpers.callMethod(param.thisObject, "finish");
                            param.setResult(null);
                        }
                    });
            Log.i(TAG, "LicenseActivity hook OK");
        } catch (Throwable t) {
            Log.w(TAG, "LicenseActivity hook FAIL", t);
        }
    }

    private static void hookRootBeer(ClassLoader cl) {
        // Native RootBeer
        hookReturn(cl, "com.scottyab.rootbeer.RootBeerNative", "checkForRoot",
                "[Ljava.lang.Object;", Integer.valueOf(0), "RootBeerNative.checkForRoot -> 0");
        hookReturn(cl, "com.scottyab.rootbeer.RootBeerNative", "a",
                Boolean.FALSE, "RootBeerNative.a -> false");

        // Obfuscated Java RootBeer (io2) — return false for all boolean-returning methods.
        try {
            Class<?> io2 = XposedHelpers.findClassIfExists("io2", cl);
            if (io2 == null) {
                Log.i(TAG, "io2 not present (ok)");
                return;
            }
            int n = 0;
            for (java.lang.reflect.Method m : io2.getDeclaredMethods()) {
                if (m.getReturnType() != boolean.class && m.getReturnType() != Boolean.class) {
                    continue;
                }
                final String name = m.getName();
                try {
                    XposedBridge.hookMethod(m, new XC_MethodReplacement() {
                        @Override
                        protected Object replaceHookedMethod(MethodHookParam param) {
                            return Boolean.FALSE;
                        }
                    });
                    n++;
                } catch (Throwable t) {
                    Log.w(TAG, "io2." + name + " hook FAIL", t);
                }
            }
            Log.i(TAG, "io2 boolean hooks OK (" + n + " methods -> false)");
        } catch (Throwable t) {
            Log.w(TAG, "io2 hook FAIL", t);
        }
    }

    private static void hookVoid(ClassLoader cl, String cls, String method, String logMsg) {
        try {
            XposedHelpers.findAndHookMethod(cls, cl, method, new XC_MethodReplacement() {
                @Override
                protected Object replaceHookedMethod(MethodHookParam param) {
                    Log.i(TAG, logMsg);
                    return null;
                }
            });
            Log.i(TAG, cls + "." + method + " hook OK");
        } catch (Throwable t) {
            Log.w(TAG, cls + "." + method + " hook FAIL", t);
        }
    }

    private static void hookVoid(ClassLoader cl, String cls, String method, Class<?> p0, String logMsg) {
        try {
            XposedHelpers.findAndHookMethod(cls, cl, method, p0, new XC_MethodReplacement() {
                @Override
                protected Object replaceHookedMethod(MethodHookParam param) {
                    Log.i(TAG, logMsg);
                    return null;
                }
            });
            Log.i(TAG, cls + "." + method + " hook OK");
        } catch (Throwable t) {
            Log.w(TAG, cls + "." + method + " hook FAIL", t);
        }
    }

    private static void hookVoid(ClassLoader cl, String cls, String method, Class<?> p0, Class<?> p1, String logMsg) {
        try {
            XposedHelpers.findAndHookMethod(cls, cl, method, p0, p1, new XC_MethodReplacement() {
                @Override
                protected Object replaceHookedMethod(MethodHookParam param) {
                    Log.i(TAG, logMsg);
                    return null;
                }
            });
            Log.i(TAG, cls + "." + method + " hook OK");
        } catch (Throwable t) {
            Log.w(TAG, cls + "." + method + " hook FAIL", t);
        }
    }

    private static void hookVoid(ClassLoader cl, String cls, String method, String p0ClassName, String logMsg) {
        try {
            Class<?> p0 = XposedHelpers.findClass(p0ClassName, cl);
            hookVoid(cl, cls, method, p0, logMsg);
        } catch (Throwable t) {
            Log.w(TAG, cls + "." + method + " hook FAIL", t);
        }
    }

    private static void hookReturn(ClassLoader cl, String cls, String method, Object value, String logMsg) {
        try {
            XposedHelpers.findAndHookMethod(cls, cl, method, new XC_MethodReplacement() {
                @Override
                protected Object replaceHookedMethod(MethodHookParam param) {
                    Log.i(TAG, logMsg);
                    return value;
                }
            });
            Log.i(TAG, cls + "." + method + " hook OK");
        } catch (Throwable t) {
            Log.w(TAG, cls + "." + method + " hook FAIL", t);
        }
    }

    private static void hookReturn(ClassLoader cl, String cls, String method, Class<?> p0, Object value, String logMsg) {
        try {
            XposedHelpers.findAndHookMethod(cls, cl, method, p0, new XC_MethodReplacement() {
                @Override
                protected Object replaceHookedMethod(MethodHookParam param) {
                    Log.i(TAG, logMsg);
                    return value;
                }
            });
            Log.i(TAG, cls + "." + method + " hook OK");
        } catch (Throwable t) {
            Log.w(TAG, cls + "." + method + " hook FAIL", t);
        }
    }

    private static void hookReturn(ClassLoader cl, String cls, String method, String p0Descriptor, Object value, String logMsg) {
        // p0Descriptor like "[Ljava.lang.Object;" for arrays
        try {
            Class<?> p0;
            if (p0Descriptor.startsWith("[")) {
                p0 = Class.forName(p0Descriptor, false, cl);
            } else {
                p0 = XposedHelpers.findClass(p0Descriptor, cl);
            }
            hookReturn(cl, cls, method, p0, value, logMsg);
        } catch (Throwable t) {
            Log.w(TAG, cls + "." + method + " hook FAIL", t);
        }
    }
}

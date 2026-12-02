package com.eta.tgnofee;

import android.os.Bundle;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "TgNoFee";

    private Object buildFake(ClassLoader cl, Object paymentRequired) {
        try {
            String realHash = (String) XposedHelpers.getObjectField(paymentRequired, "phone_code_hash");
            XposedBridge.log(TAG + " real hash=" + realHash);
            Class<?> sentCls = XposedHelpers.findClass("org.telegram.tgnet.TLRPC$TL_auth_sentCode", cl);
            Object fake = sentCls.newInstance();
            XposedHelpers.setObjectField(fake, "phone_code_hash", realHash);
            XposedHelpers.setIntField(fake, "flags", 0);

            Class<?> typeCls = XposedHelpers.findClass("org.telegram.tgnet.TLRPC$TL_auth_sentCodeTypeEmailCode", cl);
            Object typeObj = typeCls.newInstance();
            try { XposedHelpers.setIntField(typeObj, "length", 6); } catch (Throwable ignore) {}
            try { XposedHelpers.setObjectField(typeObj, "email_pattern", ""); } catch (Throwable ignore) {}
            XposedHelpers.setObjectField(fake, "type", typeObj);
            XposedBridge.log(TAG + " fake email sentCode built");
            return fake;
        } catch (Throwable t) {
            XposedBridge.log(TAG + " buildFake failed: " + t);
            return null;
        }
    }

    private void hookActivity(final String actClass, XC_LoadPackage.LoadPackageParam lp) {
        try {
            XposedHelpers.findAndHookMethod(actClass, lp.classLoader, "y1",
                Bundle.class, "org.telegram.tgnet.TLRPC$auth_SentCode", boolean.class,
                new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) throws Throwable {
                        Object res = p.args[1];
                        if (res == null) return;
                        if (!res.getClass().getName().endsWith("TL_auth_sentCodePaymentRequired")) return;
                        XposedBridge.log(TAG + " intercepted paywall in " + actClass);
                        Object fake = buildFake(lp.classLoader, res);
                        if (fake != null) p.args[1] = fake;
                    }
                });
            XposedBridge.log(TAG + " hooked " + actClass + ".y1");
        } catch (Throwable t) {
            XposedBridge.log(TAG + " hook " + actClass + " failed: " + t.getMessage());
        }
    }

    @Override public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lp) {
        if (!"org.telegram.messenger".equals(lp.packageName)) return;
        XposedBridge.log(TAG + " loaded");
        hookActivity("org.telegram.ui.gf0", lp);
        hookActivity("org.telegram.ui.g20", lp);
    }
}

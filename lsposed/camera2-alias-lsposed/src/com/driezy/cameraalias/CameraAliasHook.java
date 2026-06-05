package com.driezy.cameraalias;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class CameraAliasHook implements IXposedHookLoadPackage {
    private static final String TAG = "CameraAliasHook";
    private static final String ALIAS_ID = "3";
    private static final String REAL_ID = "50";
    private static final String MCPRO_PACKAGE = "lv.mcprotector.mcpro24fps";
    private static boolean sMcproProcess;
    private static Object sMcproTeleCharacteristics;
    private static final ThreadLocal<Boolean> sMcproAliasCharacteristicsCall = new ThreadLocal<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null || lpparam.packageName == null) {
            return;
        }
        sMcproProcess = MCPRO_PACKAGE.equals(lpparam.packageName);
        try {
            hookCameraManager();
            hookCameraCharacteristics();
            if (sMcproProcess) {
                hookMcproPreferences();
            }
            XposedBridge.log(TAG + ": installed for " + lpparam.packageName + "/" + lpparam.processName);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": install failed for " + lpparam.packageName);
            XposedBridge.log(t);
        }
    }

    private static void hookMcproPreferences() {
        XposedHelpers.findAndHookMethod(
                "android.app.SharedPreferencesImpl",
                null,
                "getString",
                String.class,
                String.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (param.args == null || param.args.length < 1 || !(param.args[0] instanceof String)) {
                            return;
                        }
                        String key = (String) param.args[0];
                        if ("cameras".equals(key)) {
                            String current = param.getResult() instanceof String ? (String) param.getResult() : "";
                            String patched = appendCameraId(current, ALIAS_ID);
                            if (!patched.equals(current)) {
                                param.setResult(patched);
                                XposedBridge.log(TAG + ": MCPro cameras " + current + " -> " + patched);
                            }
                            return;
                        }
                        if ("camera".equals(key)) {
                            Object current = param.getResult();
                            param.setResult(ALIAS_ID);
                            XposedBridge.log(TAG + ": MCPro camera " + current + " -> " + ALIAS_ID);
                        }
                    }
        });
    }

    private static void hookCameraCharacteristics() {
        XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CameraCharacteristics",
                null,
                "get",
                android.hardware.camera2.CameraCharacteristics.Key.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!sMcproProcess || param.thisObject != sMcproTeleCharacteristics
                                || param.args == null || param.args.length == 0) {
                            return;
                        }
                        Object key = param.args[0];
                        String name = keyName(key);
                        if ("android.sensor.info.sensitivityRange".equals(name)) {
                            Object patched = clampIntegerRange(param.getResult(), 25, 51200);
                            if (patched != null) {
                                param.setResult(patched);
                                XposedBridge.log(TAG + ": MCPro patched " + name + " -> " + patched);
                            }
                            return;
                        }
                        if ("android.control.postRawSensitivityBoostRange".equals(name)) {
                            android.util.Range<Integer> patched = new android.util.Range<>(
                                    Integer.valueOf(100),
                                    Integer.valueOf(100));
                            param.setResult(patched);
                            XposedBridge.log(TAG + ": MCPro patched " + name + " -> " + patched);
                        }
                    }
                });
    }

    private static void hookCameraManager() {
        XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CameraManager",
                null,
                "getCameraIdList",
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object result = param.getResult();
                        if (!(result instanceof String[])) {
                            return;
                        }
                        String[] ids = (String[]) result;
                        if (!contains(ids, REAL_ID) || contains(ids, ALIAS_ID)) {
                            return;
                        }
                        ArrayList<String> patched = new ArrayList<>(Arrays.asList(ids));
                        int insertAt = indexAfterLastLowPublicId(patched);
                        patched.add(insertAt, ALIAS_ID);
                        String[] out = patched.toArray(new String[0]);
                        param.setResult(out);
                        XposedBridge.log(TAG + ": getCameraIdList " + Arrays.toString(ids) + " -> " + Arrays.toString(out));
                    }
                });

        XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CameraManager",
                null,
                "getCameraCharacteristics",
                String.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (tryReturnMcproTeleCharacteristics(param)) {
                            return;
                        }
                        sMcproAliasCharacteristicsCall.set(Boolean.valueOf(sMcproProcess
                                && param.args != null
                                && param.args.length > 0
                                && ALIAS_ID.equals(param.args[0])));
                        mapFirstStringArg(param, "getCameraCharacteristics");
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!sMcproProcess || param.args == null || param.args.length == 0) {
                            sMcproAliasCharacteristicsCall.remove();
                            return;
                        }
                        try {
                            Throwable throwable = param.getThrowable();
                            boolean aliasCall = Boolean.TRUE.equals(sMcproAliasCharacteristicsCall.get());
                            if (throwable == null && aliasCall) {
                                Object result = param.getResult();
                                if (result != null) {
                                    sMcproTeleCharacteristics = result;
                                    XposedBridge.log(TAG + ": cached MCPro tele characteristics from alias " + ALIAS_ID);
                                }
                                return;
                            }
                            if (throwable != null && REAL_ID.equals(param.args[0]) && sMcproTeleCharacteristics != null) {
                                param.setThrowable(null);
                                param.setResult(sMcproTeleCharacteristics);
                                XposedBridge.log(TAG + ": repaired MCPro getCameraCharacteristics " + REAL_ID + " from cached alias");
                                return;
                            }
                            if (throwable != null) {
                                XposedBridge.log(TAG + ": getCameraCharacteristics throwable " + param.args[0] + " " + throwable);
                                XposedBridge.log(throwable);
                            }
                        } finally {
                            sMcproAliasCharacteristicsCall.remove();
                        }
                    }
                });

        XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CameraManager",
                null,
                "supportsCameraApiLocked",
                String.class,
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!sMcproProcess || param.args == null || param.args.length < 1) {
                            return;
                        }
                        Object cameraId = param.args[0];
                        if (REAL_ID.equals(cameraId) || ALIAS_ID.equals(cameraId)) {
                            param.setResult(Boolean.TRUE);
                            XposedBridge.log(TAG + ": MCPro supportsCameraApiLocked " + cameraId + " -> true");
                        }
                    }
                });

        XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CameraManager",
                null,
                "openCameraDeviceUserAsync",
                String.class,
                android.hardware.camera2.CameraDevice.StateCallback.class,
                java.util.concurrent.Executor.class,
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        mapFirstStringArg(param, "openCameraDeviceUserAsync");
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        logThrowable(param, "openCameraDeviceUserAsync");
                    }
                });

        XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CameraManager",
                null,
                "openCameraForUid",
                String.class,
                android.hardware.camera2.CameraDevice.StateCallback.class,
                java.util.concurrent.Executor.class,
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        mapFirstStringArg(param, "openCameraForUid");
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        logThrowable(param, "openCameraForUid");
                    }
                });

        XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CameraManager",
                null,
                "openCamera",
                String.class,
                android.hardware.camera2.CameraDevice.StateCallback.class,
                android.os.Handler.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        mapFirstStringArg(param, "openCamera(handler)");
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        logThrowable(param, "openCamera(handler)");
                    }
                });

        XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CameraManager",
                null,
                "openCamera",
                String.class,
                java.util.concurrent.Executor.class,
                android.hardware.camera2.CameraDevice.StateCallback.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        mapFirstStringArg(param, "openCamera(executor)");
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        logThrowable(param, "openCamera(executor)");
                    }
                });
    }

    private static void mapFirstStringArg(XC_MethodHook.MethodHookParam param, String method) {
        if (param.args == null || param.args.length == 0) {
            return;
        }
        if (ALIAS_ID.equals(param.args[0])) {
            param.args[0] = REAL_ID;
            XposedBridge.log(TAG + ": " + method + " " + ALIAS_ID + " -> " + REAL_ID);
            return;
        }
        if (sMcproProcess && method.startsWith("openCamera") && "0".equals(param.args[0])) {
            param.args[0] = REAL_ID;
            XposedBridge.log(TAG + ": MCPro " + method + " 0 -> " + REAL_ID);
        }
    }

    private static void logThrowable(XC_MethodHook.MethodHookParam param, String method) {
        Throwable throwable = param.getThrowable();
        if (throwable != null) {
            XposedBridge.log(TAG + ": " + method + " throwable " + throwable);
            XposedBridge.log(throwable);
        } else if (sMcproProcess && method.startsWith("openCamera")) {
            XposedBridge.log(TAG + ": MCPro " + method + " returned without throwable");
        }
    }

    private static boolean tryReturnMcproTeleCharacteristics(XC_MethodHook.MethodHookParam param) {
        if (!sMcproProcess || param.args == null || param.args.length == 0) {
            return false;
        }
        Object cameraId = param.args[0];
        if (!ALIAS_ID.equals(cameraId) && !REAL_ID.equals(cameraId)) {
            return false;
        }
        Object characteristics = sMcproTeleCharacteristics;
        if (characteristics == null) {
            characteristics = buildTeleCharacteristicsFromService();
            if (characteristics != null) {
                sMcproTeleCharacteristics = characteristics;
            }
        }
        if (characteristics == null) {
            XposedBridge.log(TAG + ": MCPro direct tele characteristics unavailable for " + cameraId);
            return false;
        }
        param.setResult(characteristics);
        XposedBridge.log(TAG + ": MCPro getCameraCharacteristics " + cameraId + " -> direct " + REAL_ID);
        return true;
    }

    private static Object buildTeleCharacteristicsFromService() {
        try {
            Class<?> globalClass = Class.forName("android.hardware.camera2.CameraManager$CameraManagerGlobal");
            Method getGlobal = globalClass.getDeclaredMethod("get");
            getGlobal.setAccessible(true);
            Object global = getGlobal.invoke(null);
            Method getCameraService = globalClass.getDeclaredMethod("getCameraService");
            getCameraService.setAccessible(true);
            Object service = getCameraService.invoke(global);
            if (service == null) {
                XposedBridge.log(TAG + ": camera service is null");
                return null;
            }
            Object metadata = invokeServiceGetCameraCharacteristics(service);
            if (metadata == null) {
                XposedBridge.log(TAG + ": service returned null metadata for " + REAL_ID);
                return null;
            }
            try {
                Method setCameraId = metadata.getClass().getMethod("setCameraId", int.class);
                setCameraId.invoke(metadata, Integer.valueOf(Integer.parseInt(REAL_ID)));
            } catch (Throwable ignored) {
                // Older framework builds do not require this metadata hint.
            }
            Class<?> metadataClass = Class.forName("android.hardware.camera2.impl.CameraMetadataNative");
            Constructor<?> constructor = android.hardware.camera2.CameraCharacteristics.class.getDeclaredConstructor(metadataClass);
            constructor.setAccessible(true);
            Object characteristics = constructor.newInstance(metadata);
            XposedBridge.log(TAG + ": built direct tele characteristics from CameraService for " + REAL_ID);
            return characteristics;
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": buildTeleCharacteristicsFromService failed " + t);
            XposedBridge.log(t);
            return null;
        }
    }

    private static Object invokeServiceGetCameraCharacteristics(Object service) {
        Method[] methods = service.getClass().getMethods();
        for (Method method : methods) {
            if (!"getCameraCharacteristics".equals(method.getName())) {
                continue;
            }
            Object metadata = tryInvokeServiceGetCameraCharacteristics(service, method);
            if (metadata != null) {
                XposedBridge.log(TAG + ": service getCameraCharacteristics via " + describeMethod(method));
                return metadata;
            }
        }
        return null;
    }

    private static Object tryInvokeServiceGetCameraCharacteristics(Object service, Method method) {
        Class<?>[] types = method.getParameterTypes();
        int[] targetSdkCandidates = new int[]{28, 26, 29, 30, 10000};
        String[] packageCandidates = new String[]{"android", "com.android.camera", MCPRO_PACKAGE};
        for (int targetSdk : targetSdkCandidates) {
            for (String packageName : packageCandidates) {
                Object[] args = buildServiceArgs(types, targetSdk, packageName);
                if (args == null) {
                    continue;
                }
                try {
                    return method.invoke(service, args);
                } catch (Throwable t) {
                    Throwable cause = t.getCause() != null ? t.getCause() : t;
                    XposedBridge.log(TAG + ": service getCameraCharacteristics failed " + describeMethod(method)
                            + " targetSdk=" + targetSdk + " package=" + packageName + " " + cause);
                }
            }
        }
        return null;
    }

    private static Object[] buildServiceArgs(Class<?>[] types, int targetSdk, String packageName) {
        Object[] args = new Object[types.length];
        boolean cameraIdSet = false;
        for (int i = 0; i < types.length; i++) {
            Class<?> type = types[i];
            if (String.class.equals(type)) {
                if (!cameraIdSet) {
                    args[i] = REAL_ID;
                    cameraIdSet = true;
                } else {
                    args[i] = packageName;
                }
            } else if (Integer.TYPE.equals(type) || Integer.class.equals(type)) {
                args[i] = Integer.valueOf(targetSdk);
            } else if (Boolean.TYPE.equals(type) || Boolean.class.equals(type)) {
                args[i] = Boolean.FALSE;
            } else {
                args[i] = null;
            }
        }
        return cameraIdSet ? args : null;
    }

    private static Object clampIntegerRange(Object value, int minUpperBound, int maxUpperBound) {
        if (!(value instanceof android.util.Range)) {
            return null;
        }
        try {
            android.util.Range<?> range = (android.util.Range<?>) value;
            Object lowerObject = range.getLower();
            Object upperObject = range.getUpper();
            if (!(lowerObject instanceof Number) || !(upperObject instanceof Number)) {
                return null;
            }
            int lower = ((Number) lowerObject).intValue();
            int upper = ((Number) upperObject).intValue();
            if (upper < minUpperBound) {
                return null;
            }
            lower = Math.max(lower, minUpperBound);
            upper = Math.min(upper, maxUpperBound);
            if (lower > upper) {
                lower = Math.min(((Number) upperObject).intValue(), maxUpperBound);
                upper = lower;
            }
            return new android.util.Range<>(Integer.valueOf(lower), Integer.valueOf(upper));
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": clampIntegerRange failed " + t);
            return null;
        }
    }

    private static String keyName(Object key) {
        if (key == null) {
            return "";
        }
        try {
            Method getName = key.getClass().getMethod("getName");
            Object result = getName.invoke(key);
            return result instanceof String ? (String) result : String.valueOf(key);
        } catch (Throwable ignored) {
            return String.valueOf(key);
        }
    }

    private static String describeMethod(Method method) {
        return method.getDeclaringClass().getName() + "." + method.getName()
                + Arrays.toString(method.getParameterTypes());
    }

    private static boolean contains(String[] values, String needle) {
        for (String value : values) {
            if (needle.equals(value)) {
                return true;
            }
        }
        return false;
    }

    private static int indexAfterLastLowPublicId(ArrayList<String> ids) {
        Set<String> lowIds = new HashSet<>(Arrays.asList("0", "1", "2"));
        int last = 0;
        for (int i = 0; i < ids.size(); i++) {
            if (lowIds.contains(ids.get(i))) {
                last = i + 1;
            }
        }
        return last;
    }

    private static String appendCameraId(String cameras, String id) {
        if (cameras == null || cameras.length() == 0) {
            return id;
        }
        String[] parts = cameras.split("\\|");
        for (String part : parts) {
            if (id.equals(part)) {
                return cameras;
            }
        }
        return cameras + "|" + id;
    }
}

# lsposed/camera2-alias-lsposed

Source tree for the KernelSU module `camera2_alias_lsposed_config` (v0.2.0).

The module ships an LSPosed hook APK that runs in the `lv.mcprotector.mcpro24fps` process and rewrites Camera2 calls so the app can identify, characterize, and open hidden camera ID 50.

## Files

```text
AndroidManifest.xml         # Manifest, declares LSPosed metadata
build.sh                    # End-to-end APK build: javac + d8 + aapt2 + apksigner
assets/xposed_init          # LSPosed entry point (CameraAliasHook FQCN)
res/values/strings.xml      # App label and LSPosed description
res/values/styles.xml       # Theme
src/com/driezy/cameraalias/CameraAliasHook.java
                            # The hook itself (single class, ~510 lines)
stubs/de/robv/android/xposed/...
                            # Minimal LSPosed API stubs for offline `javac`
```

## What the hook does

| Hook | Behavior |
| --- | --- |
| `CameraManager.getCameraIdList` | Appends alias `3` after the low public IDs in the result |
| `CameraManager.getCameraCharacteristics(id)` | For alias `3` or real `50`, builds a `CameraCharacteristics` from `ICameraService.getCameraCharacteristics("50")` |
| `CameraManager.supportsCameraApiLocked("50", *)` | Returns `true` so `openCameraDeviceUserAsync` continues |
| `CameraManager.openCamera*(...)` | Maps `cameraId == "3"` (or `"0"` inside the MCPro process) to `"50"` |
| `CameraCharacteristics.get(Key)` (only on the ID50 instance) | Clamps `sensitivityRange` to MCPro's accepted range; pins `postRawSensitivityBoostRange` to `[100, 100]` |
| `SharedPreferencesImpl.getString("cameras" \| "camera")` (MCPro process only) | Appends `3` to `cameras`; overrides `camera` to `3` |

## Build

Requirements: Android SDK with build-tools 35.0.0 and `android-35` platform.

```sh
./build.sh
```

Outputs to `build/camera2-alias-lsposed.apk` and prints its sha256.

## Package as a KernelSU module

The LSPosed module APK is wrapped into a KernelSU module that includes `modules_config.db` registering the hook and `module.prop`. See release zip `camera2_alias_lsposed_config-0.2.0.zip` for the wrapper layout. The wrapper script is part of the v0.2.0 release tooling and not committed here.

## Companion module

This module is **not standalone**. It assumes the underlying `camera_hiddenid_provider_patch` ≥ 0.6.0 is already enabled; without that, the framework still rejects ID 50 and the hook has nothing to map to.

## Test device

Verified on Samsung Galaxy S9+ (`SM-G9650`, `star2qltechn`, SDK 29) with KernelSU + LSPosed.

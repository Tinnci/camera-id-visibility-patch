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

The LSPosed module APK is wrapped into a KernelSU module. The wrapper lives in `wrapper/` and contains:

```text
wrapper/
  module.prop            # id=camera2_alias_lsposed_config, version=1.0
  post-fs-data.sh        # Backs up /data/adb/lspd/config/modules_config.db and installs our own
  service.sh             # Boot-time wait, ensures the hook APK is installed
  modules_config.db      # Pre-baked LSPosed scope/config database
  README.md              # Per-module notes
  META-INF/...           # Standard KernelSU/Magisk install metadata
```

To build the flashable zip, run `wrapper/build.sh` (or `make` from the parent). The script copies the freshly built `camera2-alias-lsposed.apk` into the wrapper tree and produces `camera2_alias_lsposed_config-1.0.zip` in `build/dist/`.

## Companion module

This module is **not standalone**. It assumes the underlying `camera_hiddenid_provider_patch` ≥ 0.6.0 is already enabled; without that, the framework still rejects ID 50 and the hook has nothing to map to.

## Test device

Verified on Samsung Galaxy S9+ (`SM-G9650`, `star2qltechn`, SDK 29) with KernelSU + LSPosed.

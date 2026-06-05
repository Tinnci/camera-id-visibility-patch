# Camera2 Alias LSPosed Config

This module is a reversible validation layer for Camera2 ID alias testing.

It installs an LSPosed configuration database that enables `com.driezy.cameraalias`
for these scoped packages:

- `com.driezy.camera2fileprobe`
- `lv.mcprotector.mcpro24fps`

The hook maps Camera2 alias ID `3` to real camera ID `50` inside scoped app
processes, while keeping the existing systemless CameraService/provider patch
unchanged.

Required companion module: `camera_hiddenid_provider_patch` >= 1.0.

Rollback:

1. Disable or remove this module in KernelSU/Magisk.
2. Restore `/data/adb/lspd/config/modules_config.db.bak_cameraalias_*` if needed.
3. Reboot.

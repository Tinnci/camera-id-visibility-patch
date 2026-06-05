# Operation Notes

Recommended test loop:

1. Pull clean input blobs from a firmware image or a device you control.
2. Copy `profiles/example.conf` to `local/profile.conf`.
3. Fill exact paths, offsets, expected bytes, and replacement bytes.
4. Run `scripts/build-module.sh local/profile.conf`.
5. Install the generated zip with a systemless root manager.
6. Reboot and collect `dumpsys media.camera` plus crash logs.
7. Disable the module immediately if camera service or boot stability regresses.

Do not combine unrelated patches in the first run. A small profile makes it clear which layer changed: provider enumeration, framework normal-device mapping, or connection authorization.


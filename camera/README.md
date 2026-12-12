# MIUI / Leica Camera for veux and peux

Leica Camera 6.2, patched for veux and peux (see `patches-6.2` and `LEICA62.md`).
The prebuilt APK and libs live in `vendor/xiaomi/veux/camera`.

`device.mk` inherits it:
```
$(call inherit-product, device/xiaomi/veux/camera/miuicamera.mk)
```

Regenerate the patched APK with `./extract-files.py` from this directory.

The framework compatibility matrix must allow the misys HAL:

```
    <hal format="hidl" optional="true">
        <name>vendor.xiaomi.hardware.misys</name>
        <version>1.0</version>
        <version>2.0</version>
        <version>3.0</version>
        <version>4.0</version>
        <interface>
            <name>IMiSys</name>
            <instance>default</instance>
        </interface>
    </hal>
```
Reference: https://github.com/PocoF3Releases/device_xiaomi_sm8250-common/commit/26b57664835c487db278dbda83fe936ceb831c63

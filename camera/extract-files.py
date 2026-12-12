#!/usr/bin/env -S PYTHONPATH=../../../../tools/extract-utils python3
#
# SPDX-FileCopyrightText: 2024 The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

from os import path

from extract_utils.fixups_blob import (
    blob_fixup,
    blob_fixups_user_type,
)
from extract_utils.fixups_lib import (
    lib_fixup_remove,
    lib_fixups,
    lib_fixups_user_type,
)
from extract_utils.tools import android_root
from extract_utils.main import (
    ExtractUtils,
    ExtractUtilsModule,
)

blob_fixups: blob_fixups_user_type = {
    'system/lib64/libcamera_mianode_jni.xiaomi.so': blob_fixup()
        .add_needed('libgui_camera_shim.so'),
    'system/lib64/libmicampostproc_client.so': blob_fixup()
        .remove_needed('libhidltransport.so'),
    'system/lib64/libcamera_algoup_jni.xiaomi.so': blob_fixup()
        .add_needed('libgui_camera_shim.so')
        .sig_replace('08 AD 40 F9', '08 A9 40 F9'),
    'system/priv-app/MiuiCamera/MiuiCamera.apk': blob_fixup()
        .apktool_patch('patches-6.2'),
}  # fmt: skip

lib_fixups: lib_fixups_user_type = {
    **lib_fixups,
    (
        'libgrallocutils',
    ): lib_fixup_remove,
}

namespace_imports = [
    'hardware/qcom-caf/common/libqti-perfd-client',
    'vendor/qcom/opensource/display',
    'vendor/xiaomi/alioth',
    'vendor/xiaomi/sm8250-common',
]

module = ExtractUtilsModule(
    'camera',
    'xiaomi',
    device_rel_path='device/xiaomi/veux/camera',
    blob_fixups=blob_fixups,
    lib_fixups=lib_fixups,
    namespace_imports=namespace_imports,
)

# The camera lives inside the veux trees, so its blobs go to vendor/xiaomi/veux/camera
module.vendor_rel_path = path.join('vendor', 'xiaomi', 'veux', 'camera')
module.vendor_path = path.join(android_root, module.vendor_rel_path)
module.vendor_rro_path = path.join(module.vendor_path, 'rro_overlays')

if __name__ == '__main__':
    utils = ExtractUtils.device(module)
    utils.run()

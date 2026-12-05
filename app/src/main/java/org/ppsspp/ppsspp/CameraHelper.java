package org.ppsspp.ppsspp;

import androidx.annotation.Keep;

import java.util.ArrayList;

/**
 * Minimal JNI stub for `org.ppsspp.ppsspp.CameraHelper` (`System_GetCameraDeviceList` in app-android.cpp).
 * Keeps zero extra CAMERA permissions since Bloodlines PSP does not require Go!Cam hardware access.
 */
@Keep
public class CameraHelper {
    @Keep
    public static ArrayList<String> getDeviceList() {
        return new ArrayList<>();
    }
}

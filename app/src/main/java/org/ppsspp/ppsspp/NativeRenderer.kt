package org.ppsspp.ppsspp

import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * OpenGL ES GLSurfaceView.Renderer matching upstream PPSSPP v1.20.3 `NativeRenderer.java`.
 * `displayInit()` and `displayRender()` are instance JNI methods bound to
 * `org.ppsspp.ppsspp.NativeRenderer` inside `libppsspp_jni.so`.
 */
class NativeRenderer(
    private val onSurfaceSizeReady: (width: Int, height: Int) -> Unit = { _, _ -> }
) : GLSurfaceView.Renderer {

    override fun onDrawFrame(unused: GL10?) {
        if (NativeApp.isAvailable()) {
            displayRender()
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        if (NativeApp.isAvailable()) {
            displayInit()
        }
    }

    override fun onSurfaceChanged(unused: GL10?, width: Int, height: Int) {
        onSurfaceSizeReady(width, height)
    }

    external fun displayInit(): Boolean
    external fun displayRender()
}

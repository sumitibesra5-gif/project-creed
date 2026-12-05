package org.ppsspp.ppsspp

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.annotation.Keep
import java.io.File

/**
 * SAF content:// bridge required by PPSSPP's `Common/File/AndroidStorage.cpp`
 * (`Android_RegisterStorageCallbacks`). Every method name and JVM descriptor matches
 * upstream `org.ppsspp.ppsspp.ContentUri` 1:1.
 */
@Keep
object ContentUri {

    private const val ERR_UNKNOWN = -1
    private const val ERR_NOT_FOUND = -2
    private const val ERR_ALREADY_EXISTS = -4

    @Keep
    @JvmStatic
    fun openContentUri(activity: Activity, uriString: String, mode: String): Int {
        return try {
            val uri = Uri.parse(uriString)
            activity.contentResolver.openFileDescriptor(uri, mode)?.detachFd() ?: -1
        } catch (_: Throwable) {
            -1
        }
    }

    @Keep
    @JvmStatic
    fun listContentUriDir(activity: Activity, uriString: String, prefix: String?): Array<String> {
        return try {
            val uri = Uri.parse(uriString)
            val docId = DocumentsContract.getDocumentId(uri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(uri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            val results = ArrayList<String>()
            activity.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (cursor.moveToNext()) {
                    val rawName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                    val cleanName = rawName.replace('|', '_')
                    if (prefix != null && !cleanName.startsWith(prefix)) continue
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (!isDir && sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val modified = if (modCol >= 0 && !cursor.isNull(modCol)) cursor.getLong(modCol).coerceAtLeast(0L) else 0L
                    val kind = if (isDir) "D" else "F"
                    results.add("$kind|$size|$cleanName|$modified")
                }
            }
            results.toTypedArray()
        } catch (_: Throwable) {
            arrayOf("X")
        }
    }

    @Keep
    @JvmStatic
    fun contentUriCreateDirectory(activity: Activity, rootTreeUri: String, dirName: String): Int {
        return try {
            val parent = Uri.parse(rootTreeUri)
            val created = DocumentsContract.createDocument(
                activity.contentResolver,
                parent,
                DocumentsContract.Document.MIME_TYPE_DIR,
                dirName
            )
            if (created != null) 0 else ERR_ALREADY_EXISTS
        } catch (_: Throwable) {
            ERR_UNKNOWN
        }
    }

    @Keep
    @JvmStatic
    fun contentUriCreateFile(activity: Activity, parentTreeUri: String, fileName: String): Int {
        return try {
            val parent = Uri.parse(parentTreeUri)
            val created = DocumentsContract.createDocument(
                activity.contentResolver,
                parent,
                "application/octet-stream",
                fileName
            )
            if (created != null) 0 else ERR_UNKNOWN
        } catch (_: Throwable) {
            ERR_UNKNOWN
        }
    }

    @Keep
    @JvmStatic
    fun contentUriCopyFile(activity: Activity, fileUri: String, destParentUri: String): Int {
        return try {
            val src = Uri.parse(fileUri)
            val dstParent = Uri.parse(destParentUri)
            val info = contentUriGetFileInfo(activity, fileUri)?.split('|')
            val fileName = info?.getOrNull(2)?.ifBlank { null } ?: "copy.bin"
            val dst = DocumentsContract.createDocument(
                activity.contentResolver,
                dstParent,
                "application/octet-stream",
                fileName
            ) ?: return ERR_UNKNOWN
            activity.contentResolver.openInputStream(src)?.use { input ->
                activity.contentResolver.openOutputStream(dst)?.use { output ->
                    input.copyTo(output)
                }
            } ?: return ERR_NOT_FOUND
            0
        } catch (_: Throwable) {
            ERR_UNKNOWN
        }
    }

    @Keep
    @JvmStatic
    fun contentUriRemoveFile(activity: Activity, fileUri: String): Int {
        return try {
            val ok = DocumentsContract.deleteDocument(activity.contentResolver, Uri.parse(fileUri))
            if (ok) 0 else ERR_NOT_FOUND
        } catch (_: Throwable) {
            ERR_UNKNOWN
        }
    }

    @Keep
    @JvmStatic
    fun contentUriMoveFile(activity: Activity, fileUri: String, srcParentUri: String, destParentUri: String): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                val moved = DocumentsContract.moveDocument(
                    activity.contentResolver,
                    Uri.parse(fileUri),
                    Uri.parse(srcParentUri),
                    Uri.parse(destParentUri)
                )
                if (moved != null) 0 else ERR_UNKNOWN
            } catch (_: Throwable) {
                ERR_UNKNOWN
            }
        } else {
            ERR_UNKNOWN
        }
    }

    @Keep
    @JvmStatic
    fun contentUriRenameFileTo(activity: Activity, fileUri: String, newName: String): Int {
        return try {
            val renamed = DocumentsContract.renameDocument(activity.contentResolver, Uri.parse(fileUri), newName)
            if (renamed != null) 0 else ERR_UNKNOWN
        } catch (_: Throwable) {
            ERR_UNKNOWN
        }
    }

    @Keep
    @JvmStatic
    fun contentUriGetFileInfo(activity: Activity, fileUri: String): String? {
        return try {
            val uri = Uri.parse(fileUri)
            val resolver = activity.contentResolver
            val projection = arrayOf(
                OpenableColumns.DISPLAY_NAME,
                OpenableColumns.SIZE,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            resolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                        ?.replace('|', '_')
                        ?: uri.lastPathSegment?.replace('|', '_')
                        ?: "disc.iso"
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (!isDir && sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    } else {
                        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length.coerceAtLeast(0L) } ?: 0L
                    }
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx).coerceAtLeast(0L) else 0L
                    val kind = if (isDir) "D" else "F"
                    return "$kind|$size|$name|$modified"
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    @Keep
    @JvmStatic
    fun contentUriFileExists(activity: Activity, fileUri: String): Boolean {
        return contentUriGetFileInfo(activity, fileUri) != null
    }

    @Keep
    @JvmStatic
    fun contentUriGetFreeStorageSpace(activity: Activity, uriString: String): Long {
        return try {
            val root = activity.getExternalFilesDir(null) ?: activity.filesDir
            StatFs(root.absolutePath).availableBytes
        } catch (_: Throwable) {
            -1L
        }
    }

    @Keep
    @JvmStatic
    fun filePathGetFreeStorageSpace(activity: Activity, filePath: String): Long {
        return try {
            val target = File(filePath).let { if (it.exists()) it else activity.filesDir }
            StatFs(target.absolutePath).availableBytes
        } catch (_: Throwable) {
            -1L
        }
    }

    @Keep
    @JvmStatic
    fun isExternalStoragePreservedLegacy(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Environment.isExternalStorageLegacy()
        } else {
            true
        }
    }

    @Keep
    @JvmStatic
    fun computeRecursiveDirectorySize(activity: Activity, uriString: String): Long {
        return 0L
    }
}

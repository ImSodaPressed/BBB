package com.bbb.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Photos of grouped meals ("Sandwich"), taken with the phone's camera app. Kept in app-private
 * storage (no camera or storage permission needed), shrunk to [MAX_PX] so they stay small.
 */
object MealPhotos {
    private const val MAX_PX = 1280

    private fun dir(ctx: Context) = File(ctx.filesDir, "meal_photos").apply { mkdirs() }

    fun newFile(ctx: Context): File = File(dir(ctx), "meal_${nowMillis()}.jpg")

    /** Where the camera app writes the photo. */
    fun uriFor(ctx: Context, file: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.mealphotos", file)

    /** For image views: "file:/…/meal_123.jpg". */
    fun uriString(path: String): String = File(path).toURI().toString()

    /** Shrinks the camera's full-size photo and turns it upright. False if the camera saved nothing. */
    fun shrink(file: File): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_PX) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return false
        val degrees = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val scale = min(1f, MAX_PX.toFloat() / max(bmp.width, bmp.height))
        val m = Matrix().apply { postScale(scale, scale); postRotate(degrees) }
        val out = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        file.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return true
    }

    /** Deletes photos older than a day that no logged or saved meal uses (retakes, cleared reviews). */
    fun cleanUp(ctx: Context, inUse: Set<String>) {
        val cutoff = nowMillis() - 24 * 3600_000L
        dir(ctx).listFiles()?.forEach { f -> if (f.path !in inUse && f.lastModified() < cutoff) f.delete() }
    }
}

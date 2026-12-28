package com.example.mediamanager.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mediamanager.ui.screens.dashboard.readPosterText
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PosterRecognitionTest {
    @Test fun recognizesLocalPosterTitle() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("poster", ".png", context.cacheDir)
        try {
            val bitmap = Bitmap.createBitmap(1050, 420, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).apply {
                drawColor(Color.BLACK)
                drawText("ORBIT STATION", 60f, 250f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 112f
                    isFakeBoldText = true
                })
            }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val result = readPosterText(context, Uri.fromFile(file)).joinToString(" ") { it.first }
            assertTrue(result, result.contains("ORBIT STATION", ignoreCase = true))
        } finally {
            file.delete()
        }
    }
}

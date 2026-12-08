package com.tertiaryinfotech.tapcard.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.tertiaryinfotech.tapcard.vm.AppAlert
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import java.io.File

/**
 * "Take a photo of a signature": the system camera photographs an email
 * signature on a computer screen (or on paper), full frame, and the photo is
 * read exactly like a screenshot — [CardViewModel.importScreenshot]: the
 * signature reader, a drawn business-card banner as the card photo. Not the
 * business-card scan, and nothing is cropped to a card. ML Kit's
 * `InputImage.fromFilePath` applies the photo's EXIF rotation.
 *
 * The app declares CAMERA (for the live card scanner), so the system camera
 * intent needs that permission granted first; it is asked for here.
 *
 * Returns the action to run from a button.
 */
@Composable
fun rememberSignaturePhoto(vm: CardViewModel): () -> Unit {
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = pending
        pending = null
        if (taken && uri != null) vm.importScreenshot(uri)
    }

    fun launchCamera() {
        val uri = newSignaturePhotoUri(context)
        pending = uri
        runCatching { camera.launch(uri) }.onFailure {
            pending = null
            vm.activeAlert = AppAlert("Camera unavailable", "No camera app could take the photo. Pick a screenshot instead.")
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera()
        else vm.activeAlert = AppAlert(
            "Camera access needed",
            "Allow camera access in Settings to photograph an email signature.",
        )
    }

    return {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) launchCamera() else permission.launch(Manifest.permission.CAMERA)
    }
}

/** A cache-dir file (served by the app's FileProvider) for the camera to write into. */
private fun newSignaturePhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    val file = File(dir, "signature-${System.nanoTime()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

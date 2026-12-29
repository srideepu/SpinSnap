package com.spinsnap.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.spinsnap.app.SpinSnapContainer
import com.spinsnap.app.storage.SpinSnapMediaItem
import com.spinsnap.app.ui.theme.Amber
import com.spinsnap.app.ui.theme.CardGrey
import com.spinsnap.app.ui.theme.DangerRed
import com.spinsnap.app.ui.theme.DarkText
import com.spinsnap.app.ui.theme.OffWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ResultsScreen(
    container: SpinSnapContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val requiredPermissions = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    var hasPermission by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = requiredPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    var mediaItems by remember { mutableStateOf<List<SpinSnapMediaItem>>(emptyList()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(hasPermission, refreshTrigger) {
        if (hasPermission) {
            mediaItems = withContext(Dispatchers.IO) {
                container.mediaRepository.loadSpinSnapMedia()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhite)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(50)) {
                Text("Home")
            }
            Text("Results", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkText)
            OutlinedButton(onClick = { refreshTrigger++ }, shape = RoundedCornerShape(50)) {
                Text("Refresh")
            }
        }

        if (message.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(message, color = DangerRed, fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!hasPermission) {
            Button(
                onClick = { permissionLauncher.launch(requiredPermissions) },
                colors = ButtonDefaults.buttonColors(containerColor = Amber),
                shape = RoundedCornerShape(50)
            ) {
                Text("Allow Media Access", color = Color.White)
            }
        } else if (mediaItems.isEmpty()) {
            Text(
                "No SpinSnap photos or videos yet.\nCapture media in the Capture screen.",
                color = DarkText,
                fontSize = 15.sp
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(mediaItems, key = { "${it.isVideo}_${it.id}" }) { item ->
                    Surface(
                        color = CardGrey,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (!item.isVideo) {
                                ImageThumbnail(item.uri)
                                Spacer(modifier = Modifier.height(8.dp))
                            } else {
                                Text(
                                    "VIDEO",
                                    fontWeight = FontWeight.Bold,
                                    color = Amber,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }

                            Text(item.displayName, fontWeight = FontWeight.SemiBold, color = DarkText, fontSize = 14.sp)
                            Text(
                                "Type: ${if (item.isVideo) "Video" else "Photo"} | Date: ${
                                    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                                        .format(Date(item.dateAddedSec * 1000L))
                                }",
                                fontSize = 12.sp,
                                color = DarkText.copy(alpha = 0.75f)
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(item.uri, if (item.isVideo) "video/*" else "image/*")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        try {
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            message = "Cannot open: ${e.message}"
                                        }
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text("Open", fontSize = 12.sp)
                                }

                                OutlinedButton(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = if (item.isVideo) "video/*" else "image/*"
                                            putExtra(Intent.EXTRA_STREAM, item.uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share SpinSnap"))
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text("Share", fontSize = 12.sp)
                                }

                                OutlinedButton(
                                    onClick = {
                                        try {
                                            context.contentResolver.delete(item.uri, null, null)
                                            refreshTrigger++
                                        } catch (e: Exception) {
                                            message = "Delete failed: ${e.message}"
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                                ) {
                                    Text("Delete", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageThumbnail(uri: Uri) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    bitmap?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = "SpinSnap photo",
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            contentScale = ContentScale.Crop
        )
    }
}

package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.FieldCamViewModel
import com.example.ui.components.ProjectUploadStatusDialog
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.ProjectGalleryScreen
import com.example.ui.theme.FieldCamProTheme

private enum class FieldCamRoute {
    CAMERA,
    GALLERY
}

class MainActivity : ComponentActivity() {

    private val viewModel: FieldCamViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        intent?.data?.let { uri ->
            viewModel.handleOAuthRedirectUri(uri)
            intent.data = null
        }

        setContent {
            FieldCamProTheme {
                var currentRoute by rememberSaveable { mutableStateOf(FieldCamRoute.CAMERA) }
                val pendingUploadConfirmation by viewModel.pendingUploadConfirmation.collectAsStateWithLifecycle()

                Crossfade(targetState = currentRoute, label = "screen_route") { route ->
                    when (route) {
                        FieldCamRoute.CAMERA -> CameraScreen(
                            viewModel = viewModel,
                            onOpenGallery = { currentRoute = FieldCamRoute.GALLERY },
                            onLaunchExternalIntent = { externalIntent ->
                                runCatching { startActivity(externalIntent) }
                            }
                        )

                        FieldCamRoute.GALLERY -> ProjectGalleryScreen(
                            viewModel = viewModel,
                            onBack = { currentRoute = FieldCamRoute.CAMERA },
                            onLaunchExternalIntent = { externalIntent ->
                                runCatching { startActivity(externalIntent) }
                            }
                        )
                    }
                }

                pendingUploadConfirmation?.let { request ->
                    ProjectUploadStatusDialog(
                        request = request,
                        onDismiss = { viewModel.dismissUploadConfirmation() },
                        onConfirm = { statusByProjectId ->
                            viewModel.confirmPendingUpload(statusByProjectId)
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { uri ->
            viewModel.handleOAuthRedirectUri(uri)
            intent.data = null
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.startSensors()
    }

    override fun onPause() {
        super.onPause()
        viewModel.stopSensors()
    }
}

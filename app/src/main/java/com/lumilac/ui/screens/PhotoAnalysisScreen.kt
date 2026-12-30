package com.lumilac.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.components.common.LumilacEmptyState
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.components.enrollment.EnrollFaceDialog
import com.lumilac.ui.components.scanner.FaceOverlayCanvas
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.ui.viewmodel.PhotoAnalysisState
import java.util.Locale

@Composable
fun PhotoAnalysisScreen(
    viewModel: FaceRecognitionViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val photoState by viewModel.photoAnalysisState.collectAsStateWithLifecycle()
    val registeredProfiles by viewModel.registeredProfiles.collectAsStateWithLifecycle()
    val drawMesh by viewModel.drawLandmarkMesh.collectAsStateWithLifecycle()
    val confidenceThreshold by viewModel.confidenceThreshold.collectAsStateWithLifecycle()

    var activeEnrollVector by remember { mutableStateOf<FloatArray?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    val bitmap = BitmapFactory.decodeStream(stream)
                    if (bitmap != null) {
                        viewModel.analyzeStaticImage(bitmap)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 20.dp)
            .testTag("photo_analysis_screen")
    ) {
        LumilacTopBar(
            title = "Photo Biometric Lab",
            subtitle = "On-device ML Kit facial inspection"
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { galleryLauncher.launch("image/*") },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("pick_photo_button")
        ) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Select Photo from Device", fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(18.dp))

        when (val state = photoState) {
            is PhotoAnalysisState.Idle -> {
                LumilacCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    LumilacEmptyState(
                        icon = Icons.Default.Image,
                        title = "Select an Image to Analyze",
                        subtitle = "Extract facial landmarks, head orientation angles, and match against enrolled profiles."
                    )
                }
            }

            is PhotoAnalysisState.Processing -> {
                LumilacCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Running On-Device Face Detection...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            is PhotoAnalysisState.Success -> {
                LumilacCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                                .background(Color.Black)
                        ) {
                            Image(
                                bitmap = state.bitmap.asImageBitmap(),
                                contentDescription = "Analyzed Photo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )

                            FaceOverlayCanvas(
                                faces = state.detectedFaces,
                                latestMatchResult = state.matchResults.firstOrNull(),
                                drawMesh = drawMesh,
                                isFrontCamera = false,
                                showGuideOverlay = false
                            )
                        }

                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = GlowingGreenSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${state.detectedFaces.size} Face(s) Detected",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            state.matchResults.forEachIndexed { idx, match ->
                                val face = state.detectedFaces.getOrNull(idx)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = if (match.isMatch) "Match: ${match.matchedProfile?.name}" else "Unknown Subject",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (match.isMatch) GlowingGreenSuccess else MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Confidence: ${String.format(Locale.US, "%.1f", match.confidenceScore)}%",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        if (face != null) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Pitch: ${face.headEulerAngleX.toInt()}° • Yaw: ${face.headEulerAngleY.toInt()}° • Smile: ${((face.smilingProbability ?: 0f) * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Button(
                                                onClick = { activeEnrollVector = face.featureVector },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Enroll Face as Personnel Profile", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            is PhotoAnalysisState.Error -> {
                LumilacCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                    elevation = 0.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Analysis Error",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }

    activeEnrollVector?.let { vector ->
        EnrollFaceDialog(
            detectedFaceVector = vector,
            viewModel = viewModel,
            onDismiss = { activeEnrollVector = null },
            onSave = { name, employeeId, department, category, notes ->
                viewModel.registerNewFaceProfile(
                    name = name,
                    employeeId = employeeId,
                    department = department,
                    category = category,
                    notes = notes,
                    featureVector = vector
                )
                activeEnrollVector = null
            },
            onSaveWithVector = { name, employeeId, department, category, notes, vec, imagePath ->
                viewModel.registerNewFaceProfile(
                    name = name,
                    employeeId = employeeId,
                    department = department,
                    category = category,
                    notes = notes,
                    featureVector = vec,
                    imagePath = imagePath
                )
                activeEnrollVector = null
            }
        )
    }
}

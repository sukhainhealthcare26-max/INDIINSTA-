package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.UserProfile
import com.example.ui.theme.IgBlue
import com.example.utils.CameraPhotoHelper

@Composable
fun EditProfileSheet(
    userProfile: UserProfile,
    onDismiss: () -> Unit,
    onSaveProfile: (displayName: String, bio: String) -> Unit,
    modifier: Modifier = Modifier,
    onSaveProfileWithAvatar: ((displayName: String, bio: String, avatarUrl: String) -> Unit)? = null
) {
    val context = LocalContext.current
    var displayName by remember(userProfile.displayName) { mutableStateOf(userProfile.displayName) }
    var bio by remember(userProfile.bio) { mutableStateOf(userProfile.bio) }
    var avatarUrl by remember(userProfile.avatarUrl) { mutableStateOf(userProfile.avatarUrl) }
    val maxBioLength = 150

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { picked ->
            avatarUrl = CameraPhotoHelper.persistUriToPostStorage(context, picked)
        }
    }

    fun submitSave() {
        if (displayName.isBlank()) {
            Toast.makeText(context, "Display name cannot be empty", Toast.LENGTH_SHORT).show()
            return
        }
        val cleanName = displayName.trim()
        val cleanBio = bio.trim()
        val cleanAvatar = avatarUrl.trim()
        if (onSaveProfileWithAvatar != null) {
            onSaveProfileWithAvatar(cleanName, cleanBio, cleanAvatar)
        } else {
            onSaveProfile(cleanName, cleanBio)
        }
        Toast.makeText(context, "Profile updated successfully! ✨", Toast.LENGTH_SHORT).show()
    }

    BackHandler {
        onDismiss()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("edit_profile_sheet")
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("edit_profile_cancel_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel edit profile",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = "Edit profile",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            IconButton(
                onClick = { submitSave() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("edit_profile_save_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Done,
                    contentDescription = "Save profile changes",
                    tint = IgBlue
                )
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )

        // Scrollable Form Content
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            // Profile Photo section
            val initials = (displayName.ifBlank { userProfile.username })
                .trim()
                .firstOrNull()
                ?.uppercaseChar()
                ?.toString()
                ?: "U"
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable {
                        avatarPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("edit_profile_avatar_preview")
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = "Current profile avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            TextButton(
                onClick = {
                    avatarPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("change_avatar_button")
            ) {
                Text(
                    text = "Edit picture or avatar",
                    color = IgBlue,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Display Name Field
            OutlinedTextField(
                value = displayName,
                onValueChange = {
                    if (it.length <= 40) displayName = it
                },
                label = { Text("Display Name") },
                placeholder = { Text("Enter your name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = IgBlue,
                    focusedLabelColor = IgBlue
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_name_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Username Field (Readonly info)
            OutlinedTextField(
                value = userProfile.username,
                onValueChange = {},
                readOnly = true,
                label = { Text("Username") },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                enabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_username_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Biography Field
            OutlinedTextField(
                value = bio,
                onValueChange = {
                    if (it.length <= maxBioLength) bio = it
                },
                label = { Text("Biography") },
                placeholder = { Text("Write something about yourself...") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "${bio.length} / $maxBioLength",
                            fontSize = 12.sp,
                            color = if (bio.length >= maxBioLength) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = IgBlue,
                    focusedLabelColor = IgBlue
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_bio_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Quick Bio templates
            Text(
                text = "Quick bio ideas:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        bio = "✈️ Chasing sunsets & mountain horizons | Travel & Culture"
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("✈️ Travel", fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        bio = "📸 Frame by frame | Visual creator & minimalist explorer"
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("📸 Photo", fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        bio = "✨ Designing thoughtful digital experiences & creative tools"
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("✨ Design", fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Save Profile Button
            Button(
                onClick = { submitSave() },
                colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("edit_profile_primary_save_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Changes", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            }
        }
    }
}

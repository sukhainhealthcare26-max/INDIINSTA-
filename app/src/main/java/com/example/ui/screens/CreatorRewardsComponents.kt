package com.example.ui.screens

import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.rewards.CreatorRewardRequest
import java.util.Locale

@Composable
internal fun rememberRewardsLocalizedResources(languageCode: String): Resources {
    val context = LocalContext.current
    return remember(context, languageCode) {
        val locale = Locale.forLanguageTag(languageCode)
        val config = Configuration(context.resources.configuration).apply {
            setLocale(locale)
        }
        context.createConfigurationContext(config).resources
    }
}

@Composable
internal fun RewardsPayoutsDisabledBanner(
    res: Resources,
    modifier: Modifier = Modifier,
    testTag: String = "rewards_payouts_disabled_banner"
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.BuildCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = res.getString(R.string.rewards_disabled_banner_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = res.getString(R.string.rewards_disabled_banner_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
internal fun BackendSetupGuidanceCard(
    res: Resources,
    showPoolItem: Boolean,
    showFunctionsItem: Boolean,
    showAdminItem: Boolean,
    modifier: Modifier = Modifier,
    testTag: String = "rewards_backend_setup_card"
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.BuildCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = res.getString(R.string.rewards_setup_guide_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }

            if (showPoolItem) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• ${res.getString(R.string.rewards_setup_guide_pool_body)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }

            if (showFunctionsItem) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• ${res.getString(R.string.rewards_setup_guide_functions_body)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = res.getString(R.string.rewards_setup_guide_steps_hint),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (showAdminItem) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• ${res.getString(R.string.rewards_setup_guide_admin_body)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}

@Composable
internal fun ApproveRewardConfirmDialog(
    request: CreatorRewardRequest,
    res: Resources,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    dialogTestTag: String = "admin_panel_approve_dialog",
    confirmButtonTestTag: String = "admin_panel_approve_confirm_button"
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF16A34A)
            )
        },
        title = {
            Text(
                text = res.getString(R.string.admin_panel_approve_confirm_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = res.getString(
                    R.string.admin_panel_approve_confirm_body,
                    request.creatorUid,
                    request.reelId
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF16A34A),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(confirmButtonTestTag)
            ) {
                Text(res.getString(R.string.admin_panel_approve_confirm_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(res.getString(R.string.reels_cancel))
            }
        },
        modifier = Modifier.testTag(dialogTestTag)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RejectRewardReasonDialog(
    title: String,
    body: String?,
    res: Resources,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    inputTestTag: String = "admin_reject_reason_input",
    confirmButtonTestTag: String = "admin_reject_confirm_button",
    presetTagPrefix: String = "admin_reject_preset_"
) {
    val presetReasons = remember(res) {
        listOf(
            res.getString(R.string.admin_panel_reject_preset_bot),
            res.getString(R.string.admin_panel_reject_preset_policy),
            res.getString(R.string.admin_panel_reject_preset_views)
        )
    }
    var reasonText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!body.isNullOrBlank()) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = res.getString(R.string.admin_panel_quick_reasons_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presetReasons.forEachIndexed { index, preset ->
                        FilterChip(
                            selected = reasonText == preset,
                            onClick = { reasonText = preset },
                            label = {
                                Text(
                                    text = preset,
                                    fontSize = 11.sp
                                )
                            },
                            modifier = Modifier.testTag("$presetTagPrefix$index")
                        )
                    }
                }

                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it },
                    label = { Text(res.getString(R.string.creator_rewards_admin_reject_reason_hint)) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(inputTestTag)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = reasonText.trim().ifBlank { "Not eligible" }
                    onConfirm(clean)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(confirmButtonTestTag)
            ) {
                Text(res.getString(R.string.creator_rewards_admin_reject))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(res.getString(R.string.reels_cancel))
            }
        }
    )
}

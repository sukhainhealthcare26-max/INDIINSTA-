package com.example.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.firestore.ModerationReport
import com.example.ui.theme.IgBlue
import java.util.Locale

sealed interface AdminReportsUiState {
    data object Loading : AdminReportsUiState
    data class Success(val reports: List<ModerationReport>) : AdminReportsUiState
    data object Unauthorized : AdminReportsUiState
    data class Error(val message: String) : AdminReportsUiState
}

private enum class AdminReportStatusFilter {
    ALL,
    OPEN,
    REVIEWING,
    RESOLVED,
    DISMISSED
}

@Composable
internal fun AdminReportsTabContent(
    uiState: AdminReportsUiState,
    res: Resources,
    isProcessingAction: Boolean,
    onRefresh: () -> Unit,
    onUpdateReportStatus: (reportId: String, status: String, note: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AdminReportStatusFilter.ALL) }
    var pendingAction by remember { mutableStateOf<Pair<ModerationReport, String>?>(null) }

    pendingAction?.let { (report, targetStatus) ->
        UpdateReportStatusDialog(
            report = report,
            targetStatus = targetStatus,
            res = res,
            onDismiss = { pendingAction = null },
            onConfirm = { note ->
                pendingAction = null
                onUpdateReportStatus(report.id, targetStatus, note)
            }
        )
    }

    when (uiState) {
        is AdminReportsUiState.Loading -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("admin_reports_loading")
            ) {
                CircularProgressIndicator(color = IgBlue)
            }
        }

        is AdminReportsUiState.Unauthorized -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .testTag("admin_reports_unauthorized")
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = res.getString(R.string.admin_panel_unauthorized_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = res.getString(R.string.admin_reports_unauthorized_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        is AdminReportsUiState.Error -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .testTag("admin_reports_error")
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = uiState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onRefresh,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_reports_retry_button")
                ) {
                    Text(res.getString(R.string.creator_rewards_retry))
                }
            }
        }

        is AdminReportsUiState.Success -> {
            val allReports = uiState.reports
            val openCount = remember(allReports) { allReports.count { it.status == ModerationReport.STATUS_OPEN } }
            val reviewingCount = remember(allReports) { allReports.count { it.status == ModerationReport.STATUS_REVIEWING } }
            val resolvedCount = remember(allReports) { allReports.count { it.status == ModerationReport.STATUS_RESOLVED } }
            val dismissedCount = remember(allReports) { allReports.count { it.status == ModerationReport.STATUS_DISMISSED } }

            val filteredReports = remember(allReports, searchQuery, selectedFilter) {
                val needle = searchQuery.trim().lowercase(Locale.US)
                allReports.filter { report ->
                    val matchesStatus = when (selectedFilter) {
                        AdminReportStatusFilter.ALL -> true
                        AdminReportStatusFilter.OPEN -> report.status == ModerationReport.STATUS_OPEN
                        AdminReportStatusFilter.REVIEWING -> report.status == ModerationReport.STATUS_REVIEWING
                        AdminReportStatusFilter.RESOLVED -> report.status == ModerationReport.STATUS_RESOLVED
                        AdminReportStatusFilter.DISMISSED -> report.status == ModerationReport.STATUS_DISMISSED
                    }
                    val matchesQuery = needle.isEmpty() ||
                        report.id.lowercase(Locale.US).contains(needle) ||
                        report.targetUsername.lowercase(Locale.US).contains(needle) ||
                        report.targetId.lowercase(Locale.US).contains(needle) ||
                        report.reason.lowercase(Locale.US).contains(needle)
                    matchesStatus && matchesQuery
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("admin_reports_list")
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(res.getString(R.string.admin_reports_search_hint)) },
                        leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_reports_search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = res.getString(R.string.admin_panel_search_clear_desc)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_reports_search_input")
                    )
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_reports_filter_row")
                    ) {
                        item {
                            FilterChip(
                                selected = selectedFilter == AdminReportStatusFilter.ALL,
                                onClick = { selectedFilter = AdminReportStatusFilter.ALL },
                                label = { Text(res.getString(R.string.admin_panel_filter_all, allReports.size)) },
                                modifier = Modifier.testTag("admin_reports_filter_all")
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedFilter == AdminReportStatusFilter.OPEN,
                                onClick = { selectedFilter = AdminReportStatusFilter.OPEN },
                                label = { Text(res.getString(R.string.admin_reports_filter_open, openCount)) },
                                modifier = Modifier.testTag("admin_reports_filter_open")
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedFilter == AdminReportStatusFilter.REVIEWING,
                                onClick = { selectedFilter = AdminReportStatusFilter.REVIEWING },
                                label = { Text(res.getString(R.string.admin_reports_filter_reviewing, reviewingCount)) },
                                modifier = Modifier.testTag("admin_reports_filter_reviewing")
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedFilter == AdminReportStatusFilter.RESOLVED,
                                onClick = { selectedFilter = AdminReportStatusFilter.RESOLVED },
                                label = { Text(res.getString(R.string.admin_reports_filter_resolved, resolvedCount)) },
                                modifier = Modifier.testTag("admin_reports_filter_resolved")
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedFilter == AdminReportStatusFilter.DISMISSED,
                                onClick = { selectedFilter = AdminReportStatusFilter.DISMISSED },
                                label = { Text(res.getString(R.string.admin_reports_filter_dismissed, dismissedCount)) },
                                modifier = Modifier.testTag("admin_reports_filter_dismissed")
                            )
                        }
                    }
                }

                if (filteredReports.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_reports_empty")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Inbox,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = res.getString(R.string.admin_reports_empty_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = res.getString(
                                        if (allReports.isEmpty()) R.string.admin_reports_empty_body
                                        else R.string.admin_reports_no_matching
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredReports,
                        key = { "admin_report_${it.id}" }
                    ) { report ->
                        ModerationReportCard(
                            report = report,
                            res = res,
                            isProcessingAction = isProcessingAction,
                            onMarkReviewing = {
                                onUpdateReportStatus(report.id, ModerationReport.STATUS_REVIEWING, "")
                            },
                            onResolveClick = {
                                pendingAction = report to ModerationReport.STATUS_RESOLVED
                            },
                            onDismissClick = {
                                pendingAction = report to ModerationReport.STATUS_DISMISSED
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModerationReportCard(
    report: ModerationReport,
    res: Resources,
    isProcessingAction: Boolean,
    onMarkReviewing: () -> Unit,
    onResolveClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    val (statusLabel, badgeBg, badgeFg) = when (report.status) {
        ModerationReport.STATUS_RESOLVED -> Triple(
            res.getString(R.string.admin_reports_status_resolved),
            Color(0xFF16A34A).copy(alpha = 0.14f),
            Color(0xFF15803D)
        )
        ModerationReport.STATUS_DISMISSED -> Triple(
            res.getString(R.string.admin_reports_status_dismissed),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        ModerationReport.STATUS_REVIEWING -> Triple(
            res.getString(R.string.admin_reports_status_reviewing),
            IgBlue.copy(alpha = 0.14f),
            IgBlue
        )
        else -> Triple(
            res.getString(R.string.admin_reports_status_open),
            Color(0xFFD97706).copy(alpha = 0.14f),
            Color(0xFFB45309)
        )
    }

    val isActionable = report.status == ModerationReport.STATUS_OPEN ||
        report.status == ModerationReport.STATUS_REVIEWING

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_report_card_${report.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Flag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "${report.targetType.uppercase(Locale.US)} • ${
                                report.targetUsername.takeIf { it.isNotBlank() }?.let { "@$it" } ?: report.targetId
                            }",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = res.getString(R.string.admin_reports_target_id_label, report.targetId),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(color = badgeBg, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = res.getString(R.string.admin_reports_reason_label, report.reason),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = res.getString(R.string.admin_reports_reporter_label, report.reporterUid),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (report.resolutionNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = res.getString(R.string.admin_reports_note_prefix, report.resolutionNote),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (isActionable) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (report.status == ModerationReport.STATUS_OPEN) {
                        OutlinedButton(
                            onClick = onMarkReviewing,
                            enabled = !isProcessingAction,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_report_review_btn_${report.id}")
                        ) {
                            Text(
                                text = res.getString(R.string.admin_reports_action_review),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                    Button(
                        onClick = onResolveClick,
                        enabled = !isProcessingAction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF16A34A),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_report_resolve_btn_${report.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = res.getString(R.string.admin_reports_action_resolve),
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onDismissClick,
                        enabled = !isProcessingAction,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_report_dismiss_btn_${report.id}")
                    ) {
                        Text(
                            text = res.getString(R.string.admin_reports_action_dismiss),
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateReportStatusDialog(
    report: ModerationReport,
    targetStatus: String,
    res: Resources,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    val isResolve = targetStatus == ModerationReport.STATUS_RESOLVED

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = res.getString(
                    if (isResolve) R.string.admin_reports_confirm_resolve_title
                    else R.string.admin_reports_confirm_dismiss_title
                ),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    text = res.getString(
                        R.string.admin_reports_confirm_body,
                        report.targetType,
                        report.targetId
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 240) note = it },
                    placeholder = { Text(res.getString(R.string.admin_reports_note_hint)) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_report_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(note.trim()) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_report_confirm_action_button")
            ) {
                Text(
                    res.getString(
                        if (isResolve) R.string.admin_reports_action_resolve
                        else R.string.admin_reports_action_dismiss
                    )
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(res.getString(R.string.creator_rewards_cancel))
            }
        }
    )
}

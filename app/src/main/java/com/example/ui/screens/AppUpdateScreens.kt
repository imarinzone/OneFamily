package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.update.AppUpdateUiState
import com.example.data.update.GithubReleaseChecker
import com.example.data.update.GithubReleaseInfo
import com.example.ui.components.M3CheckmarkSwitch
import com.example.ui.components.ReceiptDashedDividerLine
import com.example.ui.components.SquircleIconBadge
import com.example.ui.theme.BudgetSafeGreen
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.ReceiptMonoFontFamily
import com.example.ui.theme.rememberAppHapticPerformer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdateAvailableDialog(
    updateState: AppUpdateUiState,
    release: GithubReleaseInfo,
    onDownloadLatestClick: (GithubReleaseInfo) -> Unit,
    onOpenReleasePageClick: (GithubReleaseInfo) -> Unit,
    onDismissLaterClick: (String) -> Unit
) {
    val performHaptic = rememberAppHapticPerformer()
    val publishedLabel = remember(release.publishedAt) {
        GithubReleaseChecker.formatPublishedDate(release.publishedAt)
    }
    val apkSizeLabel = remember(release.apkSizeBytes) {
        GithubReleaseChecker.formatFileSize(release.apkSizeBytes)
    }

    AlertDialog(
        onDismissRequest = { onDismissLaterClick(release.tagName) },
        icon = {
            SquircleIconBadge(
                icon = Icons.Default.SystemUpdate,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentDescription = "New Version Available"
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "New Version Available",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "v${updateState.currentVersionName} → ${release.tagName}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = ReceiptMonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = release.releaseName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (publishedLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "Released $publishedLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (!release.apkFileName.isNullOrBlank()) {
                        val sizePart = if (apkSizeLabel.isNotBlank()) " · $apkSizeLabel" else ""
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "${release.apkFileName}$sizePart",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (release.releaseNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                    ) {
                        Text(
                            text = release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                } else {
                    Text(
                        text = "A newer release (${release.tagName}) is ready on GitHub Releases (${release.repoSlug}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(
                    onClick = {
                        performHaptic()
                        onOpenReleasePageClick(release)
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("app_update_release_page_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View GitHub Release Page")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    performHaptic()
                    onDownloadLatestClick(release)
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("app_update_download_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Download Latest", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    performHaptic()
                    onDismissLaterClick(release.tagName)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("app_update_later_button")
            ) {
                Text("Later")
            }
        },
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.testTag("app_update_prompt_dialog")
    )
}

@Composable
internal fun SettingsHubUpdateBannerCard(
    updateState: AppUpdateUiState,
    onOpenUpdatesSettings: () -> Unit,
    onDownloadLatestClick: (GithubReleaseInfo) -> Unit
) {
    val release = updateState.latestRelease ?: return
    if (!release.isNewerAvailable) return

    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()

    Card(
        onClick = {
            performHaptic()
            onOpenUpdatesSettings()
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimens.horizontalPadding)
            .padding(bottom = 12.dp)
            .testTag("settings_hub_update_banner_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimens.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SquircleIconBadge(
                icon = Icons.Default.NewReleases,
                tint = MaterialTheme.colorScheme.onPrimary,
                containerColor = MaterialTheme.colorScheme.primary,
                contentDescription = "Update Available"
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Update Available · ${release.tagName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Installed v${updateState.currentVersionName} · Tap for release notes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = {
                    performHaptic()
                    onDownloadLatestClick(release)
                },
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_hub_update_download_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = "Download Latest",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Get", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppUpdatesSettingsPage(
    updateState: AppUpdateUiState,
    onCheckNowClick: () -> Unit,
    onDownloadLatestClick: (GithubReleaseInfo) -> Unit,
    onOpenReleasePageClick: (String) -> Unit,
    onSaveGithubRepoClick: (String) -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onBackClick: () -> Unit
) {
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()
    var repoInput by remember(updateState.repoSlug) { mutableStateOf(updateState.repoSlug) }
    val normalizedPreview = remember(repoInput) {
        GithubReleaseChecker.normalizeRepoSlug(repoInput)
    }
    val hasRepoInputError = repoInput.isNotBlank() && normalizedPreview == null
    val release = updateState.latestRelease

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsCategoryDetailHeader(
            title = SettingsCategory.APP_UPDATES.title,
            onBackClick = onBackClick
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("app_updates_settings_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card 1: Current Version & GitHub Release Status
            item {
                val hasUpdate = release?.isNewerAvailable == true
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .animateContentSize(
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .testTag("settings_app_update_status_card"),
                    shape = RoundedCornerShape(24.dp),
                    border = if (hasUpdate) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    } else {
                        null
                    },
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasUpdate) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SquircleIconBadge(
                                icon = when {
                                    hasUpdate -> Icons.Default.SystemUpdate
                                    release != null && updateState.errorMessage == null -> Icons.Default.CheckCircle
                                    else -> Icons.Outlined.Info
                                },
                                tint = when {
                                    hasUpdate -> MaterialTheme.colorScheme.onPrimaryContainer
                                    release != null && updateState.errorMessage == null -> BudgetSafeGreen
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                containerColor = when {
                                    hasUpdate -> MaterialTheme.colorScheme.primaryContainer
                                    release != null && updateState.errorMessage == null -> BudgetSafeGreen.copy(alpha = 0.16f)
                                    else -> MaterialTheme.colorScheme.primaryContainer
                                },
                                contentDescription = "App Version Status"
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = when {
                                        updateState.isChecking -> "Checking GitHub Releases..."
                                        hasUpdate -> "New Version ${release!!.tagName} Available"
                                        release != null -> "You're Up to Date"
                                        updateState.repoSlug.isBlank() -> "Configure GitHub Repository"
                                        else -> "Ready to Check Updates"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Installed: v${updateState.currentVersionName} (build ${updateState.currentVersionCode})",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ReceiptMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (updateState.isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.4.dp
                                )
                            }
                        }

                        if (!updateState.errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_update_error_box")
                            ) {
                                Text(
                                    text = updateState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (release != null) {
                            ReceiptDashedDividerLine()

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = release.releaseName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (hasUpdate) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        }
                                    ) {
                                        Text(
                                            text = release.tagName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                            fontWeight = FontWeight.Bold,
                                            color = if (hasUpdate) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                val published = GithubReleaseChecker.formatPublishedDate(release.publishedAt)
                                val apkSize = GithubReleaseChecker.formatFileSize(release.apkSizeBytes)
                                val metaLine = buildList {
                                    if (published.isNotBlank()) add("Published $published")
                                    if (!release.apkFileName.isNullOrBlank()) {
                                        val sizeSuffix = if (apkSize.isNotBlank()) " ($apkSize)" else ""
                                        add("${release.apkFileName}$sizeSuffix")
                                    }
                                }.joinToString(" · ")
                                if (metaLine.isNotBlank()) {
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (release.releaseNotes.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = release.releaseNotes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 8,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (release != null && release.isNewerAvailable) {
                                Button(
                                    onClick = {
                                        performHaptic()
                                        onDownloadLatestClick(release)
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_update_download_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download Latest", fontWeight = FontWeight.Bold)
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    performHaptic()
                                    onCheckNowClick()
                                },
                                enabled = !updateState.isChecking && updateState.repoSlug.isNotBlank(),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_check_updates_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Check Now")
                            }

                            val releasePageUrl = release?.htmlUrl
                                ?: GithubReleaseChecker.buildReleasesPageUrl(updateState.repoSlug)
                            if (releasePageUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        performHaptic()
                                        onOpenReleasePageClick(releasePageUrl)
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_update_release_page_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Release Page")
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: GitHub Repository & Auto-Check Settings
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("settings_github_repo_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Auto-Check on Launch",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Prompt when a newer GitHub release is published",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            M3CheckmarkSwitch(
                                checked = updateState.autoCheckEnabled,
                                onCheckedChange = onToggleAutoCheck,
                                modifier = Modifier.testTag("settings_auto_check_updates_switch")
                            )
                        }

                        ReceiptDashedDividerLine()

                        Text(
                            text = "GitHub Release Repository",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Enter owner/repo or paste a GitHub release page URL to track updates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = repoInput,
                            onValueChange = { repoInput = it.take(180) },
                            label = { Text("Repository or GitHub URL") },
                            placeholder = { Text("owner/OneFamily or https://github.com/owner/OneFamily") },
                            isError = hasRepoInputError,
                            supportingText = {
                                when {
                                    hasRepoInputError -> Text("Expected format: owner/repo or https://github.com/owner/repo")
                                    normalizedPreview != null -> Text("Resolved: https://github.com/$normalizedPreview/releases")
                                    else -> Text("Leave blank to disable GitHub release checks")
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_github_repo_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = {
                                    performHaptic()
                                    onSaveGithubRepoClick(repoInput)
                                },
                                enabled = !hasRepoInputError && !updateState.isChecking,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_save_github_repo_button")
                            ) {
                                Text(
                                    text = if (repoInput.isBlank()) "Clear Repo" else "Save & Check",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

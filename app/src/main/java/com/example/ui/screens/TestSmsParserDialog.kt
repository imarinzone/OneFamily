package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.sms.SmsDiagnosticReport
import com.example.data.sms.SmsDiagnosticVerdict
import com.example.data.sms.SmsInboxDiagnosticItem
import com.example.ui.components.SquircleIconBadge
import com.example.ui.theme.BudgetDangerCoral
import com.example.ui.theme.BudgetSafeGreen
import com.example.ui.theme.BudgetWarnAmber
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.rememberAppHapticPerformer
import com.ritesh.parser.core.TransactionType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class InboxFilterMode(val label: String) {
    ALL("All"),
    READY("Missed / Ready"),
    PARSER_SKIPPED("Parser Skipped"),
    ALREADY_IN_APP("Already Synced")
}

private data class SampleTestSms(
    val label: String,
    val sender: String,
    val body: String
)

private val SAMPLE_TEST_SMS_LIST = listOf(
    SampleTestSms(
        label = "HDFC Card UPI",
        sender = "AD-HDFCBK-S",
        body = "Txn Rs.300.00\nOn HDFC Bank Card 5589\nAt *ky8k@pty \nby UPI 042364139744\nOn 06-12\nNot You?\nCall 18002586161/SMS BLOCK CC 5589 to 7308080808"
    ),
    SampleTestSms(
        label = "HDFC UPI",
        sender = "VM-HDFCBK-S",
        body = "Sent Rs.450.00\nFrom HDFC Bank A/C *4821\nTo Zomato Limited\nOn 14/05/26\nRef 613490812345"
    ),
    SampleTestSms(
        label = "SBI Debit",
        sender = "AD-SBIUPI",
        body = "Dear UPI user A/C X9102 debited by 280.00 on date 14May26 trf to Swiggy Refno 613412349876. If not u? call 1800111109."
    ),
    SampleTestSms(
        label = "ICICI Card",
        sender = "JX-ICICIB-S",
        body = "INR 1,299.00 spent on ICICI Bank Card XX4012 on 14-May-26 at AMAZON INDIA. Avl Limit: INR 1,45,000.00."
    ),
    SampleTestSms(
        label = "Autopay Debit",
        sender = "VM-AXISBK",
        body = "INR 649.00 has been debited from Axis Bank A/c XX3319 towards NETFLIX Autopay Mandate Ref 4429081234."
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TestSmsParserDialog(
    currencySymbol: String,
    hasReadSmsPermission: Boolean,
    onDiagnoseSms: (sender: String, body: String, timestamp: Long) -> SmsDiagnosticReport,
    onLoadRecentInboxSms: (onResult: (List<SmsInboxDiagnosticItem>) -> Unit) -> Unit,
    onImportDiagnosedSms: (report: SmsDiagnosticReport, forceUniqueSignature: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()
    val clipboardManager = LocalClipboardManager.current

    // 0 = Paste & Test, 1 = Inspect Device Inbox
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var senderInput by rememberSaveable { mutableStateOf("") }
    var bodyInput by rememberSaveable { mutableStateOf("") }
    var activeTimestamp by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var currentReport by remember { mutableStateOf<SmsDiagnosticReport?>(null) }
    var importedBanner by remember { mutableStateOf<String?>(null) }

    var inboxItems by remember { mutableStateOf<List<SmsInboxDiagnosticItem>>(emptyList()) }
    var isLoadingInbox by remember { mutableStateOf(false) }
    var hasLoadedInbox by remember { mutableStateOf(false) }
    var inboxFilter by remember { mutableStateOf(InboxFilterMode.ALL) }

    LaunchedEffect(selectedTab, hasReadSmsPermission) {
        if (selectedTab == 1 && hasReadSmsPermission && !hasLoadedInbox) {
            isLoadingInbox = true
            onLoadRecentInboxSms { loaded ->
                inboxItems = loaded
                isLoadingInbox = false
                hasLoadedInbox = true
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .testTag("test_sms_parser_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SquircleIconBadge(
                            icon = Icons.Default.BugReport,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            size = 42.dp,
                            iconSize = 20.dp,
                            contentDescription = "Test SMS Parser"
                        )
                        Column {
                            Text(
                                text = "Test SMS Parser",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Check if parser failed or app skipped an SMS",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            performHaptic()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_test_sms_parser_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Test SMS Parser"
                        )
                    }
                }

                // Mode Switcher
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = {
                            performHaptic()
                            selectedTab = 0
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("test_sms_tab_manual")
                    ) {
                        Text("Test SMS Text", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = {
                            performHaptic()
                            selectedTab = 1
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("test_sms_tab_inbox")
                    ) {
                        Text("Inspect Inbox", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (selectedTab == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 560.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Quick sample chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    performHaptic()
                                    val clip = clipboardManager.getText()?.text.orEmpty().trim()
                                    if (clip.isNotBlank()) {
                                        val bracketPrefix = Regex("""^\[([A-Za-z0-9\-_]{3,20})]\s*(.+)$""", RegexOption.DOT_MATCHES_ALL)
                                            .matchEntire(clip)
                                        if (bracketPrefix != null) {
                                            senderInput = bracketPrefix.groupValues[1].trim()
                                            bodyInput = bracketPrefix.groupValues[2].trim()
                                        } else {
                                            bodyInput = clip
                                            if (senderInput.isBlank()) senderInput = "VM-BANKTX"
                                        }
                                        activeTimestamp = System.currentTimeMillis()
                                        importedBanner = null
                                        currentReport = onDiagnoseSms(senderInput, bodyInput, activeTimestamp)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("test_sms_paste_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPaste,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Paste SMS", style = MaterialTheme.typography.labelMedium)
                            }
                            SAMPLE_TEST_SMS_LIST.forEach { sample ->
                                FilterChip(
                                    selected = senderInput == sample.sender && bodyInput == sample.body,
                                    onClick = {
                                        performHaptic()
                                        senderInput = sample.sender
                                        bodyInput = sample.body
                                        activeTimestamp = System.currentTimeMillis()
                                        importedBanner = null
                                        currentReport = onDiagnoseSms(sample.sender, sample.body, activeTimestamp)
                                    },
                                    label = { Text(sample.label, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = senderInput,
                            onValueChange = {
                                senderInput = it
                                importedBanner = null
                            },
                            label = { Text("Sender ID (e.g. VM-HDFCBK-S, AD-SBIUPI)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_sms_sender_input")
                        )

                        OutlinedTextField(
                            value = bodyInput,
                            onValueChange = {
                                bodyInput = it
                                importedBanner = null
                            },
                            label = { Text("SMS Message Body") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_sms_body_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    performHaptic()
                                    importedBanner = null
                                    currentReport = onDiagnoseSms(senderInput, bodyInput, activeTimestamp)
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("run_test_sms_parse_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Parse & Skip Check", fontWeight = FontWeight.Bold)
                            }
                            if (senderInput.isNotBlank() || bodyInput.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        performHaptic()
                                        senderInput = ""
                                        bodyInput = ""
                                        activeTimestamp = System.currentTimeMillis()
                                        currentReport = null
                                        importedBanner = null
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Clear")
                                }
                            }
                        }

                        AnimatedVisibility(visible = importedBanner != null) {
                            importedBanner?.let { msg ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = BudgetSafeGreen.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, BudgetSafeGreen.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = BudgetSafeGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        currentReport?.let { report ->
                            SmsDiagnosticResultCard(
                                report = report,
                                currencySymbol = currencySymbol,
                                onImportNow = { forceNew ->
                                    performHaptic()
                                    onImportDiagnosedSms(report, forceNew)
                                    importedBanner = if (forceNew) {
                                        "Force-imported as a new transaction in your ledger."
                                    } else {
                                        "Imported into your ledger!"
                                    }
                                    // Refresh diagnostic report after import
                                    currentReport = onDiagnoseSms(report.sender, report.body, report.timestamp)
                                }
                            )
                        }
                    }
                } else {
                    // Tab 2: Live Device Inbox Inspector
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp, max = 560.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!hasReadSmsPermission) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Inbox,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = "SMS permission not granted",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Grant SMS permission via Sync SMS Now, or switch to Test SMS Text to paste any message manually.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Recent ${inboxItems.size} inbox SMS",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = {
                                        performHaptic()
                                        isLoadingInbox = true
                                        onLoadRecentInboxSms { loaded ->
                                            inboxItems = loaded
                                            isLoadingInbox = false
                                            hasLoadedInbox = true
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reload")
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InboxFilterMode.entries.forEach { mode ->
                                    val count = when (mode) {
                                        InboxFilterMode.ALL -> inboxItems.size
                                        InboxFilterMode.READY -> inboxItems.count {
                                            it.report.verdict == SmsDiagnosticVerdict.WILL_IMPORT ||
                                                it.report.verdict == SmsDiagnosticVerdict.OUTSIDE_SYNC_PERIOD
                                        }
                                        InboxFilterMode.PARSER_SKIPPED -> inboxItems.count {
                                            it.report.verdict == SmsDiagnosticVerdict.PARSER_SKIPPED
                                        }
                                        InboxFilterMode.ALREADY_IN_APP -> inboxItems.count {
                                            it.report.verdict == SmsDiagnosticVerdict.ALREADY_IN_APP
                                        }
                                    }
                                    FilterChip(
                                        selected = inboxFilter == mode,
                                        onClick = {
                                            performHaptic()
                                            inboxFilter = mode
                                        },
                                        label = { Text("${mode.label} ($count)", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            val filtered = remember(inboxItems, inboxFilter) {
                                when (inboxFilter) {
                                    InboxFilterMode.ALL -> inboxItems
                                    InboxFilterMode.READY -> inboxItems.filter {
                                        it.report.verdict == SmsDiagnosticVerdict.WILL_IMPORT ||
                                            it.report.verdict == SmsDiagnosticVerdict.OUTSIDE_SYNC_PERIOD
                                    }
                                    InboxFilterMode.PARSER_SKIPPED -> inboxItems.filter {
                                        it.report.verdict == SmsDiagnosticVerdict.PARSER_SKIPPED
                                    }
                                    InboxFilterMode.ALREADY_IN_APP -> inboxItems.filter {
                                        it.report.verdict == SmsDiagnosticVerdict.ALREADY_IN_APP
                                    }
                                }
                            }

                            if (isLoadingInbox) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            } else if (filtered.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No SMS messages match this filter.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            } else {
                                val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp)
                                ) {
                                    items(
                                        items = filtered,
                                        key = { "${it.rawSms.sender}_${it.rawSms.timestamp}_${it.rawSms.body.hashCode()}" }
                                    ) { item ->
                                        val badgeColor = verdictColor(item.report.verdict)
                                        Card(
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    performHaptic()
                                                    senderInput = item.rawSms.sender
                                                    bodyInput = item.rawSms.body
                                                    activeTimestamp = item.rawSms.timestamp
                                                    currentReport = item.report
                                                    importedBanner = null
                                                    selectedTab = 0
                                                }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = item.rawSms.sender,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = badgeColor.copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = item.report.verdict.label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = badgeColor,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = item.rawSms.body.replace("\n", " "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = dateFmt.format(Date(item.rawSms.timestamp)),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = "Tap to inspect →",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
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
private fun verdictColor(verdict: SmsDiagnosticVerdict): Color = when (verdict) {
    SmsDiagnosticVerdict.WILL_IMPORT -> BudgetSafeGreen
    SmsDiagnosticVerdict.ALREADY_IN_APP -> BudgetWarnAmber
    SmsDiagnosticVerdict.OUTSIDE_SYNC_PERIOD -> BudgetWarnAmber
    SmsDiagnosticVerdict.BALANCE_ALERT_ONLY -> MaterialTheme.colorScheme.primary
    SmsDiagnosticVerdict.PARSER_SKIPPED -> BudgetDangerCoral
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmsDiagnosticResultCard(
    report: SmsDiagnosticReport,
    currencySymbol: String,
    onImportNow: (forceUniqueSignature: Boolean) -> Unit
) {
    val accent = verdictColor(report.verdict)
    val verdictIcon = when (report.verdict) {
        SmsDiagnosticVerdict.WILL_IMPORT -> Icons.Default.CheckCircle
        SmsDiagnosticVerdict.ALREADY_IN_APP,
        SmsDiagnosticVerdict.OUTSIDE_SYNC_PERIOD -> Icons.Default.WarningAmber
        SmsDiagnosticVerdict.BALANCE_ALERT_ONLY -> Icons.Default.Info
        SmsDiagnosticVerdict.PARSER_SKIPPED -> Icons.Default.ErrorOutline
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("test_sms_diagnostic_result_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Verdict Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = verdictIcon,
                        contentDescription = report.verdict.label,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = report.verdict.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        Text(
                            text = report.parserFailureReason ?: report.appSkipReason ?: report.appCheckSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Stage 1: Bank Parser Analysis
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "STAGE 1 • BANK PARSER",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                val parserLabel = when {
                    report.matchedParserName != null && report.usedGenericFallback ->
                        "${report.matchedParserName} (Generic DLT Fallback)"
                    report.matchedParserName != null -> report.matchedParserName
                    else -> "None matched"
                }
                DiagnosticRow("Normalized Sender", report.normalizedSender.ifBlank { "—" })
                DiagnosticRow("Matched Parser", parserLabel)

                val parsed = report.parsedTransaction
                if (parsed != null) {
                    val typeLabel = when (parsed.type) {
                        TransactionType.INCOME -> "INCOME (Credit)"
                        TransactionType.CREDIT -> "EXPENSE (Card)"
                        TransactionType.INVESTMENT -> "INVESTMENT"
                        else -> "EXPENSE (Debit)"
                    }
                    DiagnosticRow(
                        "Amount & Type",
                        "$currencySymbol${String.format(Locale.getDefault(), "%,.2f", parsed.amount.toDouble())} • $typeLabel"
                    )
                    DiagnosticRow("Merchant / Payee", report.extractedMerchant ?: "—")
                    DiagnosticRow("Account & Mode", "${report.resolvedAccountName ?: "—"} • ${report.resolvedPaymentMode ?: "—"}")
                    if (!parsed.reference.isNullOrBlank()) {
                        DiagnosticRow("Reference No.", parsed.reference)
                    }
                    if (parsed.balance != null) {
                        DiagnosticRow("Detected Balance", "$currencySymbol${String.format(Locale.getDefault(), "%,.2f", parsed.balance.toDouble())}")
                    }
                    val catText = if (report.matchedRuleName != null) {
                        "${report.resolvedCategory} (Rule: ${report.matchedRuleName})"
                    } else {
                        report.resolvedCategory ?: "Unknown"
                    }
                    DiagnosticRow("Category", catText)
                    if (report.autoExcluded) {
                        DiagnosticRow(
                            "Budget Exclusion",
                            "Auto-Excluded (${report.autoExclusionReason ?: "Rule matched"})"
                        )
                    }
                    report.generatedSignature?.let { sig ->
                        Text(
                            text = "Signature: $sig",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = report.parserFailureReason ?: "Parser could not extract a transaction.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BudgetDangerCoral,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Stage 2: App Sync & Dedup Analysis
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "STAGE 2 • APP SYNC & DEDUP CHECK",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = report.appCheckSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                report.conflictingTransaction?.let { conflict ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Matched Existing Transaction",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${conflict.title} • $currencySymbol${String.format(Locale.getDefault(), "%,.2f", conflict.amount)} (${conflict.category})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = dateFmt.format(Date(conflict.transactionDateMillis)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Action button to import parsed SMS directly
            if (report.parsedTransaction != null && report.candidateForImport != null) {
                if (report.verdict == SmsDiagnosticVerdict.WILL_IMPORT ||
                    report.verdict == SmsDiagnosticVerdict.OUTSIDE_SYNC_PERIOD
                ) {
                    Button(
                        onClick = { onImportNow(false) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("test_sms_import_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import This SMS Now", fontWeight = FontWeight.Bold)
                    }
                } else if (report.verdict == SmsDiagnosticVerdict.ALREADY_IN_APP && report.canImportNow) {
                    OutlinedButton(
                        onClick = { onImportNow(true) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("test_sms_force_import_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Not a Duplicate? Force Import as New", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

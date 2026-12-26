package com.appsync.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.appsync.app.SyncViewModel

/** What the permission rows need from the Activity (system dialogs / settings screens). */
class PermissionActions(
    val openInstallSettings: () -> Unit,
    val requestNotifications: () -> Unit,
    val pickFolder: () -> Unit,
    val openBatterySettings: () -> Unit
)

@Composable
fun PermissionRow(title: String, description: String, granted: Boolean, onGrant: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(
            if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            null,
            tint = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!granted) {
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onGrant, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("Allow") }
        }
    }
}

@Composable
fun PermissionRows(vm: SyncViewModel, actions: PermissionActions) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PermissionRow(
            "Install apps",
            "Lets AppSync install received apps",
            vm.canInstallPackages,
            actions.openInstallSettings
        )
        PermissionRow(
            "Notifications",
            "Shows install results and transfers",
            vm.notificationsGranted,
            actions.requestNotifications
        )
        PermissionRow(
            "Run in background",
            "Set AppSync to \"Not optimized\" so sharing and installs keep going with the screen off",
            vm.batteryUnrestricted,
            actions.openBatterySettings
        )
        PermissionRow(
            "Save folder",
            "Where \"Save\" puts your APK files",
            vm.folderUri != null,
            actions.pickFolder
        )
    }
}

@Composable
fun OnboardingDialog(vm: SyncViewModel, actions: PermissionActions) {
    val allGranted = vm.canInstallPackages && vm.notificationsGranted && vm.batteryUnrestricted && vm.folderUri != null
    AlertDialog(
        onDismissRequest = vm::finishOnboarding,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Set up AppSync") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "AppSync needs a few permissions to install and save apps. You can change them later in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PermissionRows(vm, actions)
            }
        },
        confirmButton = {
            Button(onClick = vm::finishOnboarding) { Text(if (allGranted) "Done" else "Later") }
        }
    )
}

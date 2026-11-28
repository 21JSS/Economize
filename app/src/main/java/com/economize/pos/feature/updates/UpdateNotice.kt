package com.economize.pos.feature.updates

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.economize.pos.R

@Composable
fun UpdateNotice(release: ReleaseInfo, postpone: () -> Unit) {
    val context = LocalContext.current
    ElevatedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(stringResource(R.string.update_available, release.versionName), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, release.downloadUrl.toUri()))
                        postpone()
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, R.string.update_browser_missing, Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.update_now)) }
                TextButton(onClick = postpone) { Text(stringResource(R.string.update_later)) }
            }
        }
    }
}

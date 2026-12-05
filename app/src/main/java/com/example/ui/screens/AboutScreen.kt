package com.example.ui.screens
import com.example.ui.i18n.S
import com.example.ui.i18n.L10n

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.MaterialTheme
import com.example.ui.oneui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.oneui.OneUICard
import com.example.ui.oneui.OneUIDivider
import com.example.ui.oneui.OneUIIconBadge
import com.example.ui.oneui.OneUIRow
import com.example.ui.oneui.OneUIScreen

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
    OneUIScreen(title = L10n.t(S.About), onBack = onBack) {
        item(key = "hero") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppIconBadge()
                Spacer(modifier = Modifier.height(12.dp))
                Text("وذكّر", color = cs.onBackground, style = MaterialTheme.typography.headlineMedium)
                Text(
                    L10n.t(S.Tagline),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        item(key = "info") {
            OneUICard {
                OneUIRow(
                    title = L10n.t(S.Version),
                    leading = { OneUIIconBadge(Icons.Outlined.Info) },
                    trailing = { Text(com.example.BuildConfig.VERSION_NAME, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
                )
                OneUIDivider(70.dp)
                OneUIRow(
                    title = L10n.t(S.Developer),
                    leading = { OneUIIconBadge(Icons.Outlined.Person) },
                    trailing = { Text(L10n.t(S.DevName), color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
                )
                OneUIDivider(70.dp)
                OneUIRow(
                    title = L10n.t(S.HisnTab),
                    summary = L10n.t(S.HisnCredit),
                    leading = { OneUIIconBadge(Icons.AutoMirrored.Filled.MenuBook) }
                )
                OneUIDivider(70.dp)
                OneUIRow(
                    title = L10n.t(S.NawawiTitle),
                    summary = L10n.t(S.NawawiCredit),
                    leading = { OneUIIconBadge(Icons.AutoMirrored.Filled.MenuBook) }
                )
            }
        }
        item(key = "credit") {
            OneUICard {
                OneUIRow(
                    title = L10n.t(S.InstinctCredit),
                    summary = "brought to you by Instinct",
                    leading = { OneUIIconBadge(Icons.Outlined.Star) },
                    trailing = { ChevronIcon() },
                    onClick = { uri.openUri("https://instinct.com") }
                )
            }
        }
        // 3.7.1 (his request): mail him directly from About - ACTION_SENDTO so it opens the mail
        // app itself, with a graceful message when no mail app is installed. Subject and the
        // opening lines are prefilled with the app version and the device model to help him triage.
        item(key = "feedback") {
            val context = androidx.compose.ui.platform.LocalContext.current
            OneUICard {
                OneUIRow(
                    title = L10n.t(S.FeedbackTitle),
                    leading = { OneUIIconBadge(Icons.Outlined.Email) },
                    trailing = { ChevronIcon() },
                    onClick = {
                        val body = L10n.t(S.FeedbackBodyFmt).format(
                            com.example.BuildConfig.VERSION_NAME,
                            android.os.Build.MODEL,
                            android.os.Build.VERSION.RELEASE
                        )
                        val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                            data = android.net.Uri.parse("mailto:m.a.elnaggar21@gmail.com")
                            putExtra(android.content.Intent.EXTRA_SUBJECT, L10n.t(S.FeedbackSubject))
                            putExtra(android.content.Intent.EXTRA_TEXT, body)
                        }
                        try {
                            context.startActivity(intent)
                        } catch (e: android.content.ActivityNotFoundException) {
                            scope.launch { snackbarHostState.showSnackbar(L10n.t(S.FeedbackNoMail)) }
                        }
                    }
                )
            }
        }
        item(key = "dua") {
            OneUICard {
                OneUIRow(
                    title = L10n.t(S.Dua),
                    leading = { OneUIIconBadge(Icons.Outlined.Favorite) }
                )
            }
        }
        item(key = "geonames") {
            Text(
                if (L10n.lang == com.example.ui.i18n.Lang.AR) "بيانات المدن من GeoNames · CC BY 4.0" else "City data from GeoNames · CC BY 4.0",
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp)
            )
        }
    }
        SnackbarHost(
            snackbarHostState,
            modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
        )
    }
}

@Composable
fun AppIconBadge() {
    AndroidView(
        factory = { ctx -> android.widget.ImageView(ctx).apply { setImageResource(R.drawable.app_icon) } },
        modifier = Modifier.size(84.dp)
    )
}

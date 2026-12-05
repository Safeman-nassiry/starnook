package com.starnook.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.starnook.app.R
import com.starnook.app.domain.model.LinkedAccount
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.ui.theme.BrandEmerald
import java.io.File

/**
 * Instagram-style Account Switcher modal bottom sheet:
 * Lists the active account and all linked verified accounts with circular avatars,
 * emerald active checkmark, 1-tap instant switching, and "Add StarNook account" row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSwitcherSheet(
    preferences: UserPreferences,
    onSwitchAccount: (LinkedAccount) -> Unit,
    onAddAccount: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val allAccounts = buildList {
        if (preferences.isSignedIn) {
            val activeFromLinked = preferences.linkedAccounts.firstOrNull {
                it.handle.equals(preferences.handle, ignoreCase = true) ||
                    (preferences.authIdentifier != null && it.identifier.equals(preferences.authIdentifier, ignoreCase = true))
            }
            add(
                activeFromLinked ?: LinkedAccount(
                    provider = preferences.authProvider,
                    identifier = preferences.authIdentifier ?: preferences.handle,
                    displayName = preferences.displayName,
                    handle = preferences.handle,
                    avatarPath = preferences.avatarPath,
                    isVerified = preferences.isVerified,
                    linkedAtEpochMs = preferences.verifiedAtEpochMs ?: 0L,
                ),
            )
            preferences.linkedAccounts.forEach { linked ->
                val isSame = linked.handle.equals(preferences.handle, ignoreCase = true) &&
                    linked.provider == preferences.authProvider
                if (!isSame) add(linked)
            }
        } else {
            addAll(preferences.linkedAccounts)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.account_switcher_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(bottom = 10.dp),
            )

            allAccounts.forEach { account ->
                val isCurrent = preferences.isSignedIn &&
                    account.handle.equals(preferences.handle, ignoreCase = true) &&
                    account.provider == preferences.authProvider
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable {
                            if (!isCurrent) {
                                onSwitchAccount(account)
                            }
                            onDismiss()
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val avatarPath = if (isCurrent) preferences.avatarPath ?: account.avatarPath else account.avatarPath
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        val isRemoteAvatar = avatarPath?.startsWith("https://", ignoreCase = true) == true ||
                            avatarPath?.startsWith("http://", ignoreCase = true) == true
                        if (!avatarPath.isNullOrBlank() && (isRemoteAvatar || File(avatarPath).exists())) {
                            AsyncImage(
                                model = if (isRemoteAvatar) avatarPath else File(avatarPath),
                                contentDescription = account.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.handle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = account.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    Icon(
                        imageVector = if (isCurrent) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isCurrent) BrandEmerald else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            if (allAccounts.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }

            // Instagram-style "+ Add StarNook account" row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onAddAccount()
                    }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = stringResource(R.string.account_switcher_add),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

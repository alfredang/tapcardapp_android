package com.tertiaryinfotech.tapcard.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.tertiaryinfotech.tapcard.vm.CardViewModel

/** The Settings gear at the top of every tab (Cards, Contacts, Planner, Analytics, About). */
@Composable
fun SettingsGear(vm: CardViewModel, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .tappable(vm::openSettings),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Settings,
            contentDescription = "Settings",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** A tab's large title with the Settings gear on the right. */
@Composable
fun TabHeader(
    vm: CardViewModel,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        ScreenTitle(title, subtitle, Modifier.weight(1f))
        actions()
        SettingsGear(vm)
    }
}

/** Just the gear, right-aligned: for tab screens whose title sits elsewhere. */
@Composable
fun GearRow(vm: CardViewModel, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        Box(Modifier.weight(1f))
        SettingsGear(vm)
    }
}

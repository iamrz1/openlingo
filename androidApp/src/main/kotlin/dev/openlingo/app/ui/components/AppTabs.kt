package dev.openlingo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.openlingo.app.ui.theme.OL

enum class Tab(val label: String, val icon: ImageVector) {
    Learn("Learn", Icons.Filled.Home),
    Review("Review", Icons.Filled.Refresh),
    Settings("Settings", Icons.Filled.Settings),
}

/** AppTabs is the bottom bar of the main screens. The Review tab shows how many mistakes are due. */
@Composable
fun AppTabs(selected: Tab, dueReviews: Int, onSelect: (Tab) -> Unit) {
    val c = OL.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.card)
            .drawBehind { drawRect(c.line, size = Size(size.width, 2.dp.toPx())) }
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tab.entries.forEach { tab ->
            val isSelected = tab == selected
            Box(Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) c.blueSoft else Color.Transparent)
                        .border(2.dp, if (isSelected) c.blue else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Tab) { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(tab.icon, contentDescription = null, tint = if (isSelected) c.blue else c.muted, modifier = Modifier.size(24.dp))
                    Text(tab.label, style = MaterialTheme.typography.labelSmall, color = if (isSelected) c.blue else c.muted)
                }
                if (tab == Tab.Review && dueReviews > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = 18.dp, y = 2.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(c.coral),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (dueReviews > 9) "9+" else dueReviews.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

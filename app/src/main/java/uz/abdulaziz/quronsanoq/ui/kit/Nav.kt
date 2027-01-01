package uz.abdulaziz.quronsanoq.ui.kit

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa

data class NavItem(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val iconOn: Int)

/**
 * Pastki menyu — yashil muqova paneli. Tanlangan bo'lim tepasida qizil xatcho'p lenta osilib turadi
 * (ilovaning esda qoladigan elementi).
 */
@Composable
fun SahifaBottomNav(items: List<NavItem>, selected: String?, onSelect: (NavItem) -> Unit, visible: Boolean = true) {
    val c = Sahifa.colors
    AnimatedVisibility(visible, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(c.cover)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 70.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (item in items) {
                    val sel = item.route == selected
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 70.dp)
                            .semantics { this.selected = sel }
                            .clickable(role = Role.Tab) { onSelect(item) },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (sel) Ribbon(Modifier.padding(top = 0.dp), color = c.ribbon, width = 16.dp, height = 14.dp)
                        Column(
                            Modifier.padding(top = 16.dp, bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SIcon(if (sel) item.iconOn else item.icon, tint = if (sel) c.goldBright else c.onCoverSoft, size = 26.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(item.label),
                                style = Sahifa.type.small.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                color = if (sel) c.onCover else c.onCoverSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

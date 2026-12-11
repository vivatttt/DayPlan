package ru.dayplan

import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

/** Static Android vectors adapted from Its Hover. See assets/licenses for the source revision. */
@Composable
fun PlanIcon(
    name: String,
    description: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val drawable = when (name) {
        "back", "chevron-left" -> R.drawable.ic_back
        "calendar" -> R.drawable.ic_calendar
        "plus" -> R.drawable.ic_plus
        "map" -> R.drawable.ic_map
        "list" -> R.drawable.ic_list
        "pin" -> R.drawable.ic_pin
        "check" -> R.drawable.ic_check
        "edit" -> R.drawable.ic_edit
        "trash" -> R.drawable.ic_trash
        "clock" -> R.drawable.ic_clock
        "photo", "camera" -> R.drawable.ic_camera
        "link" -> R.drawable.ic_link
        "close" -> R.drawable.ic_close
        "chevron-right" -> R.drawable.ic_chevron_right
        "external" -> R.drawable.ic_external
        "search" -> R.drawable.ic_search
        "target" -> R.drawable.ic_target
        "down" -> R.drawable.ic_down
        "info" -> R.drawable.ic_info
        "layers" -> R.drawable.ic_layers
        else -> error("Unknown icon: $name")
    }
    Icon(painterResource(drawable), description, modifier, tint)
}

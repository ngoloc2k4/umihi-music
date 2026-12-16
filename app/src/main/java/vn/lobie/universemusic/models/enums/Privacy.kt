package vn.lobie.universemusic.models.enums

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import vn.lobie.universemusic.R
import vn.lobie.universemusic.ui.icons.link
import vn.lobie.universemusic.ui.icons.lock
import vn.lobie.universemusic.ui.icons.public

@Immutable
enum class Privacy(
    val value: String,

    @field:StringRes
    val labelRes: Int,

    val icon: ImageVector
) {
    PUBLIC(
        value = "PUBLIC",
        labelRes = R.string.privacy_public,
        icon = public
    ),
    UNLISTED(
        value = "UNLISTED",
        labelRes = R.string.privacy_unlisted,
        icon = link
    ),
    PRIVATE(
        value = "PRIVATE",
        labelRes = R.string.privacy_private,
        icon = lock
    );
}
package vn.lobie.universemusic.models

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey
import vn.lobie.universemusic.core.Constants
import kotlinx.serialization.Serializable

@Serializable
@Immutable
@Entity(tableName = Constants.Database.VERSIONS_TABLE)
data class Version(
    @PrimaryKey
    val name: String,
) {
    val isBeta: Boolean
        get() = name.contains(".")
}


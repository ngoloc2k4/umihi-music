package vn.lobie.universemusic.extensions

fun CharSequence?.toStringOrEmpty(): String {
    if (this == null) {
        return ""
    }
    return this.toString()
}
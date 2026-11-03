package app.olauncher.helper

/** Compact time used next to apps: "7 M" under an hour, "1 H 05 M" above. */
fun formatAppTime(millis: Long): String {
    val minutes = millis / 60_000
    return if (minutes < 60) "$minutes M" else "${minutes / 60} H ${"%02d".format(minutes % 60)} M"
}

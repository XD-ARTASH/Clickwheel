package com.clickwheel.player

/** One color scheme: the body, the click wheel, its labels, the center button and the progress bar. */
data class IpodTheme(
    val id: String,
    val name: String,
    val body: Int,
    val wheel: Int,
    val wheelEdge: Int,
    val label: Int,
    val center: Int,
    val centerEdge: Int,
    val accent: Int,
)

object Themes {
    private fun c(hex: Long): Int = hex.toInt()

    val all: List<IpodTheme> = listOf(
        IpodTheme("classic", "Classic white", c(0xFFEDEDEA), c(0xFFFAFAFA), c(0xFFD4D4D0), c(0xFF9B9B98), c(0xFFEDEDEA), c(0xFFD4D4D0), c(0xFF6F9BD1)),
        IpodTheme("black", "Black", c(0xFF1E1E20), c(0xFF2C2C2E), c(0xFF3E3E41), c(0xFFBDBDC0), c(0xFF1E1E20), c(0xFF3E3E41), c(0xFF6F9BD1)),
        IpodTheme("silver", "Silver", c(0xFFC7C9CC), c(0xFFF4F4F4), c(0xFFB9BBBE), c(0xFF8E9094), c(0xFFD9DBDE), c(0xFFB9BBBE), c(0xFF6F9BD1)),
        IpodTheme("u2", "Black and red", c(0xFF1E1E20), c(0xFFC8102E), c(0xFF9E0C24), c(0xFF1A1A1A), c(0xFF1E1E20), c(0xFF9E0C24), c(0xFFC8102E)),
        IpodTheme("red", "Red", c(0xFFC8102E), c(0xFFFAFAFA), c(0xFFE0D6D7), c(0xFFA3A3A3), c(0xFFC8102E), c(0xFFA50D26), c(0xFFC8102E)),
        IpodTheme("pink", "Pink", c(0xFFF2A7BF), c(0xFFFBFBFB), c(0xFFE8CBD5), c(0xFFC27C94), c(0xFFF2A7BF), c(0xFFDC8EA8), c(0xFFD4537E)),
        IpodTheme("blue", "Blue", c(0xFF5B9BD8), c(0xFFFBFBFB), c(0xFFC9DBEE), c(0xFF6A8FB8), c(0xFF5B9BD8), c(0xFF4A86C2), c(0xFF378ADD)),
        IpodTheme("green", "Green", c(0xFF8CC63F), c(0xFFFBFBFB), c(0xFFD3E6BC), c(0xFF7FA35A), c(0xFF8CC63F), c(0xFF76AE2E), c(0xFF639922)),
        IpodTheme("purple", "Purple", c(0xFF8E6CC9), c(0xFFFBFBFB), c(0xFFD8CDEE), c(0xFF8A78B5), c(0xFF8E6CC9), c(0xFF7A58B6), c(0xFF7F77DD)),
        IpodTheme("gold", "Gold", c(0xFFE6C67E), c(0xFFFBFBFB), c(0xFFEADDBE), c(0xFFB39A62), c(0xFFE6C67E), c(0xFFD1AF62), c(0xFFBA7517)),
    )

    fun byId(id: String?): IpodTheme = all.firstOrNull { it.id == id } ?: all[0]
}

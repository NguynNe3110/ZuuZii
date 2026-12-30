package com.uzuu.shipgoal.presentation.theme

import androidx.compose.ui.graphics.Color

// 1. Raw palette values, shared with the approved 1.9 prototype in tokens.json.
data class ShipPalette(
    val label: String,
    val accent: Color,
    val wash: Color,
    val lightInk: Color,
    val darkInk: Color,
    val darkBackground: Color,
    val darkSurface: Color,
    val income: String,
    val expense: TonePair,
    val arc: List<Color> = emptyList()
) {
    val premium: Boolean get() = arc.isNotEmpty()
}

data class TonePair(val light: Color, val dark: Color) {
    fun resolve(isDark: Boolean) = if (isDark) dark else light
}

internal object BaseColors {
    val canvas = Color(0xFFFCFDFE)
    val detailedInk = Color(0xFF17141F)
    val detailedMuted = Color(0xFF534950)
    val catPaper = Color(0xFFFFFBF1)
    val catBackground = Color(0xFFFFEFD8)
    val berryPaper = Color(0xFFFFFAF4)
    val berryBackground = Color(0xFFFFF1EA)
    val berrySky = Color(0xFF336D54)
    val text = TonePair(Color(0xFF17202D), Color(0xFFD6DAE1))
    val muted = TonePair(Color(0xFF465368), Color(0xFFB1BAC9))
    val dim = TonePair(Color(0xFF556076), Color(0xFFA3AFC0))
    val sky = TonePair(Color(0xFF225F9F), Color(0xFF91BCEE))
    val amber = TonePair(Color(0xFF994005), Color(0xFFECB37F))
    val violet = TonePair(Color(0xFF73419A), Color(0xFFC5A8ED))
    val danger = TonePair(Color(0xFFB52540), Color(0xFFF5969E))
    val onPrimary = TonePair(Color.White, Color(0xFF15202B))
    val elevatedTint = Color(0xFFC6D3EA)
    val hoverTint = Color(0xFFD7DDEB)
}

internal val incomeTones = mapOf(
    "blue" to TonePair(Color(0xFF285595), Color(0xFF92BCF5)),
    "jade" to TonePair(Color(0xFF006343), Color(0xFF79CFA9)),
    "lagoon" to TonePair(Color(0xFF00616C), Color(0xFF7CCBD5)),
    "iris" to TonePair(Color(0xFF574399), Color(0xFFB8AFF6)),
)

internal val rose = TonePair(Color(0xFF99394F), Color(0xFFF39DA8))
internal val coral = TonePair(Color(0xFF9C3D30), Color(0xFFF2A08F))
internal val amber = TonePair(Color(0xFF8A490E), Color(0xFFEBB581))

val ShipPalettes = linkedMapOf(
    "original" to ShipPalette(
        "Xanh ngọc", Color(0xFF1EE38C), Color(0xFFB6F3D7), Color(0xFF006041), Color(0xFF1DDE89),
        Color(0xFF141B21), Color(0xFF1B252D), "jade", amber
    ),
    "blue" to ShipPalette(
        "Biển sâu", Color(0xFF83C5FF), Color(0xFFC4E0FF), Color(0xFF0D4D90), Color(0xFF83C5FF),
        Color(0xFF141B27), Color(0xFF1A2638), "blue", coral
    ),
    "lilac" to ShipPalette(
        "Tử đinh", Color(0xFFC5ADFF), Color(0xFFE2D3FF), Color(0xFF6841A5), Color(0xFFC5ADFF),
        Color(0xFF1A1823), Color(0xFF282335), "iris", coral
    ),
    "peach" to ShipPalette(
        "San hô", Color(0xFFFFA995), Color(0xFFFFD0C4), Color(0xFF953324), Color(0xFFFFA995),
        Color(0xFF21191E), Color(0xFF30212A), "blue", coral
    ),
    "pink" to ShipPalette(
        "Hồng phấn", Color(0xFFFFAAD2), Color(0xFFFFCEE5), Color(0xFF932759), Color(0xFFF9A6CD),
        Color(0xFF21191E), Color(0xFF30212A), "blue", rose
    ),
    "aqua" to ShipPalette(
        "Bạc hà", Color(0xFF79E4E2), Color(0xFFB1F1F1), Color(0xFF005F63), Color(0xFF6DD0CE),
        Color(0xFF121E23), Color(0xFF1B2B31), "lagoon", coral
    ),
    "honey" to ShipPalette(
        "Mật ong", Color(0xFFFFCE6D), Color(0xFFFFE59D), Color(0xFF784C00), Color(0xFFEABC62),
        Color(0xFF211D17), Color(0xFF2C261F), "lagoon", amber
    ),
    "matcha" to ShipPalette(
        "Matcha", Color(0xFFBADF91), Color(0xFFDBEFB6), Color(0xFF355716), Color(0xFFAACB85),
        Color(0xFF1B2018), Color(0xFF242C20), "jade", amber
    ),
    "stars" to ShipPalette(
        "Tinh tú", Color(0xFFC7A6FF), Color(0xFFE2D7FF), Color(0xFF624098), Color(0xFFC7A6FF),
        Color(0xFF191725), Color(0xFF242139), "iris", amber,
        listOf(Color(0xFF778BE4), Color(0xFFAD7DE4), Color(0xFFD683C1))
    ),
    "tide" to ShipPalette(
        "Hải triều", Color(0xFFFFD383), Color(0xFFFFE1AB), Color(0xFF75430B), Color(0xFFE5BC74),
        Color(0xFF121F27), Color(0xFF1A2833), "lagoon", amber,
        listOf(Color(0xFF47B5BF), Color(0xFFDC9741), Color(0xFFD58348))
    ),
    "mist" to ShipPalette(
        "Vân hạc", Color(0xFF92E8CA), Color(0xFFC4EEE2), Color(0xFF15614E), Color(0xFF83CFB5),
        Color(0xFF121F20), Color(0xFF1A2B2C), "jade", coral,
        listOf(Color(0xFF78BF91), Color(0xFF39AF9B), Color(0xFF54AEC0))
    ),
    "moth" to ShipPalette(
        "Dạ điệp", Color(0xFFFFA5E2), Color(0xFFF5CCEC), Color(0xFF872B69), Color(0xFFFFA5E2),
        Color(0xFF201724), Color(0xFF2D2033), "blue", rose,
        listOf(Color(0xFF9E78D5), Color(0xFFDC6FAE), Color(0xFFED829B))
    ),
    "pulse" to ShipPalette(
        "Xung điện", Color(0xFF4CEAFF), Color(0xFFBDEEFA), Color(0xFF005971), Color(0xFF42D1E5),
        Color(0xFF101E28), Color(0xFF182735), "lagoon", coral,
        listOf(Color(0xFF558AD9), Color(0xFF2BA2C2), Color(0xFF39B0AC))
    ),
    "koi" to ShipPalette(
        "Kim ngư", Color(0xFFFFD285), Color(0xFFFFD9BE), Color(0xFF873D2B), Color(0xFFE5BC76),
        Color(0xFF21181D), Color(0xFF302128), "lagoon", coral,
        listOf(Color(0xFFEFA64D), Color(0xFFE77A5E), Color(0xFFCD5674))
    ),
    "bow" to ShipPalette(
        "Nơ hồng", Color(0xFFAA3262), Color(0xFFFFCCDF), Color(0xFF9E2656), Color(0xFFEE9FBE),
        Color(0xFF211922), Color(0xFF30232E), "blue", rose,
        listOf(Color(0xFFC082ED), Color(0xFFF078AE), Color(0xFFFA8E9C))
    ),
    "berry" to ShipPalette(
        "Vườn dâu", Color(0xFFA52C3F), Color(0xFFFFD9C6), Color(0xFF992033), Color(0xFFF89A97),
        Color(0xFF241A1F), Color(0xFF312127), "blue", coral,
        listOf(Color(0xFFF4A264), Color(0xFFF8787B), Color(0xFFE85872))
    ),
    "cat" to ShipPalette(
        "Mèo mơ", Color(0xFF90441C), Color(0xFFFFDFB6), Color(0xFF843810), Color(0xFFF2B17E),
        Color(0xFF201A19), Color(0xFF30251F), "blue", amber,
        listOf(Color(0xFFF7BE62), Color(0xFFF39855), Color(0xFFE87956))
    ),
    "luck" to ShipPalette(
        "Cỏ may", Color(0xFF326630), Color(0xFFC9EBB1), Color(0xFF265A24), Color(0xFFA4CF8A),
        Color(0xFF161E19), Color(0xFF202B23), "jade", amber,
        listOf(Color(0xFFAFD55D), Color(0xFF78BF63), Color(0xFF48AA81))
    ),
    "bloom" to ShipPalette(
        "Tử la", Color(0xFF7141A0), Color(0xFFE5D1FF), Color(0xFF653594), Color(0xFFC3A4ED),
        Color(0xFF1D1928), Color(0xFF292336), "iris", rose,
        listOf(Color(0xFF948BF1), Color(0xFFAC78E5), Color(0xFFDC82CD))
    ),
    "pearl" to ShipPalette(
        "Nguyệt vũ", Color(0xFF395D99), Color(0xFFC5DFFF), Color(0xFF2D518D), Color(0xFF9BBBF3),
        Color(0xFF151C28), Color(0xFF1E293B), "blue", coral,
        listOf(Color(0xFF65BCE4), Color(0xFF7499ED), Color(0xFFAC86EE))
    ),
)

// Tints and corner radii used by the twelve artwork sets.
internal data class OrnamentPalette(
    val trim: Color, val lightThread: Color, val lightFaint: Color,
    val gilt: Color, val glint: Color, val pigment: Color,
    val firstRadius: Int, val secondRadius: Int
)
internal val ornamentPalettes = mapOf(
    "stars" to OrnamentPalette(Color(0xFFC2A3FF), Color(0xFFEDCAA0), Color(0xFFF6E6D6), Color(0xFFE8BA80), Color(0xFFFFF3D0), Color(0xFF8550DC), 12, 5),
    "tide" to OrnamentPalette(Color(0xFFEBB76C), Color(0xFFFFD68D), Color(0xFFFFECCA), Color(0xFFFFC969), Color(0xFFFFEFBD), Color(0xFF018EA3), 6, 16),
    "mist" to OrnamentPalette(Color(0xFF8ED8AF), Color(0xFFB3E7CA), Color(0xFFDCF4E7), Color(0xFF9CDFB9), Color(0xFFFBFFE4), Color(0xFFE48E92), 19, 7),
    "moth" to OrnamentPalette(Color(0xFFFB9AEF), Color(0xFFD375BE), Color(0xFFFED8F2), Color(0xFFFF8EDB), Color(0xFFFFF0FF), Color(0xFFBD3AED), 18, 6),
    "pulse" to OrnamentPalette(Color(0xFF68CCDF), Color(0xFF56E4F2), Color(0xFFB4F3F9), Color(0xFF20DCEE), Color(0xFFAFFAFF), Color(0xFF03CDE5), 2, 2),
    "koi" to OrnamentPalette(Color(0xFFFFCE7A), Color(0xFFF2D093), Color(0xFFFAE9CE), Color(0xFFEEC171), Color(0xFFFFF2C1), Color(0xFFBC4234), 5, 17),
    "bow" to OrnamentPalette(Color(0xFFE796B8), Color(0xFFE496B4), Color(0xFFF3CFDD), Color(0xFFDB749C), Color(0xFFFFF0F6), Color(0xFFF984AE), 16, 16),
    "berry" to OrnamentPalette(Color(0xFFED939F), Color(0xFFD87D8A), Color(0xFFEEC5C7), Color(0xFFCB5366), Color(0xFFFFF2D0), Color(0xFFEF405A), 8, 15),
    "cat" to OrnamentPalette(Color(0xFFD4A378), Color(0xFFC28D76), Color(0xFFE5CCBD), Color(0xFFAE684D), Color(0xFFFFF2CD), Color(0xFFFFA967), 13, 13),
    "luck" to OrnamentPalette(Color(0xFF95C694), Color(0xFF88AE7D), Color(0xFFC9DBC4), Color(0xFF629354), Color(0xFFEFF6A9), Color(0xFF7AB950), 19, 8),
    "bloom" to OrnamentPalette(Color(0xFFC0A0E3), Color(0xFFAE8AC7), Color(0xFFDBCBE7), Color(0xFF9465B4), Color(0xFFFFF5DB), Color(0xFFAB7DEF), 10, 17),
    "pearl" to OrnamentPalette(Color(0xFF9BB9E9), Color(0xFFB4A2D1), Color(0xFFDCD6EB), Color(0xFF9D84C1), Color(0xFFFFF0BB), Color(0xFF99C2FF), 20, 20),
)

internal val categoryTones = mapOf(
    "Ăn uống" to Color(0xFFFFBB71), "Xăng xe" to Color(0xFF64C9FF),
    "Nhà ở" to Color(0xFFC5A3FF), "Mua sắm" to Color(0xFFFF939D),
    "Hóa đơn" to Color(0xFF7DE4CA), "Công nghệ" to Color(0xFF96B4FF),
    "Đi lại" to Color(0xFF8AD6EC), "Học tập" to Color(0xFFB6ACFF),
    "Quà tặng" to Color(0xFFFFABA0), "Giải trí" to Color(0xFFDEACFF),
    "Sức khỏe" to Color(0xFFFFAECC), "Khác" to Color(0xFFABBACA)
)

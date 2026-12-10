// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.shared_elements

import androidx.compose.ui.graphics.Color

// The data of the demo: invented places, each with a gradient as its 'picture'.
data class Place(
    val id: Int,
    val name: String,
    val emoji: String,
    val gradient: List<Color>,
    val tagline: String,
    val description: String,
)

val places = listOf(
    Place(1, "Sunrise Bay", "🌅", listOf(Color(0xFFFF8A65), Color(0xFFFFD54F)), "Where the day starts first",
        "A quiet bay that faces east. Early risers get the whole sky in orange and gold, and the water mirrors every colour of it."),
    Place(2, "Deep Blue", "🌊", listOf(Color(0xFF0277BD), Color(0xFF4FC3F7)), "Waves all year round",
        "Open water as far as you can see. The wind never really stops here, which surfers love and sailors respect."),
    Place(3, "Green Hollow", "🌲", listOf(Color(0xFF1B5E20), Color(0xFF81C784)), "Old trees, soft moss",
        "A forest valley with trees older than any map of it. Sound gets swallowed by the moss - it is the quietest place in this list."),
    Place(4, "Amber Dunes", "🏜️", listOf(Color(0xFFE65100), Color(0xFFFFCC80)), "Sand that sings",
        "Dunes that change shape every week. On hot evenings the sand slides down the slopes with a low hum."),
    Place(5, "Glacier Point", "🧊", listOf(Color(0xFF4FC3F7), Color(0xFFE1F5FE)), "Ice older than history",
        "A glacier tongue that ends in a turquoise lake. Every summer it retreats a little further up the valley."),
    Place(6, "Ember Peak", "🌋", listOf(Color(0xFFB71C1C), Color(0xFFFF7043)), "Still warm inside",
        "A volcano that sleeps lightly. Steam rises from its flanks, and the rock near the vents is warm to the touch."),
    Place(7, "Lavender Fields", "💜", listOf(Color(0xFF6A1B9A), Color(0xFFCE93D8)), "Purple until the horizon",
        "Rows of lavender over gentle hills. In July the air smells of it for kilometres, and the bees are everywhere."),
    Place(8, "Night Sky", "🌌", listOf(Color(0xFF1A237E), Color(0xFF7986CB)), "No lights for 100 km",
        "A high plateau far from any city. On clear nights the Milky Way is bright enough to cast a faint shadow."),
)

fun placeById(id: Int): Place = places.first { it.id == id }

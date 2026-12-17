package io.github.benjaminchrist84.animalpark.feature.beaver.logic

/**
 * The pictures of the beaver's puzzles (web `pictures.js`): colourful scenes drawn in code, without image files. Each
 * is plain data on a [FIELD_WIDTH] × [FIELD_HEIGHT] field (4 : 3): a painted background of simple shapes, and emoji on
 * top. The emoji are spread so that every piece, even of the biggest puzzle, shows something of its own (see the tests).
 * Colours are the web's CSS hex strings.
 */
data class BeaverPicture(val id: String, val background: List<Shape>, val items: List<Item>)

/** A point on the field. */
data class Point(val x: Float, val y: Float)

/** An emoji with its middle at ([x], [y]) and a font size of [size] field units. */
data class Item(val emoji: String, val x: Float, val y: Float, val size: Float)

/** A background shape (web `['sky' | 'rect' | 'ellipse' | 'poly' | 'rainbow', ...]`). */
sealed interface Shape {
    /** A gradient from the top edge down to [height]. */
    data class Sky(val top: String, val bottom: String, val height: Float) : Shape

    data class Rect(val x: Float, val y: Float, val width: Float, val height: Float, val color: String, val radius: Float = 0f) : Shape

    data class Ellipse(val x: Float, val y: Float, val radiusX: Float, val radiusY: Float, val color: String) : Shape

    data class Poly(val points: List<Point>, val color: String) : Shape

    /** A half rainbow standing on ([x], [y]). */
    data class Rainbow(val x: Float, val y: Float, val radius: Float, val width: Float) : Shape
}

const val FIELD_WIDTH = 400f
const val FIELD_HEIGHT = 300f

/** All pictures, in the web's order. (The web's `logs` and `pane` helpers are written out.) */
val BEAVER_PICTURES: List<BeaverPicture> = listOf(
    BeaverPicture(
        id = "farm",
        background = listOf(
            Shape.Sky("#7cc8f7", "#d8f1ff", 170f),
            Shape.Ellipse(110f, 185f, 220f, 70f, "#86d45f"),
            Shape.Ellipse(340f, 175f, 160f, 60f, "#7ccb57"),
            Shape.Rect(0f, 175f, 400f, 125f, "#6cbf48"),
            Shape.Poly(listOf(Point(255f, 100f), Point(315f, 58f), Point(375f, 100f)), "#9c2f25"),
            Shape.Rect(265f, 100f, 100f, 72f, "#d9433a"),
            Shape.Rect(300f, 130f, 30f, 42f, "#fff3e0"),
            Shape.Rect(0f, 214f, 150f, 6f, "#b5814a"),
            Shape.Rect(0f, 228f, 150f, 6f, "#b5814a"),
            Shape.Rect(10f, 205f, 8f, 36f, "#9c6a3a", 2f),
            Shape.Rect(50f, 205f, 8f, 36f, "#9c6a3a", 2f),
            Shape.Rect(90f, 205f, 8f, 36f, "#9c6a3a", 2f),
            Shape.Rect(130f, 205f, 8f, 36f, "#9c6a3a", 2f),
            Shape.Ellipse(150f, 280f, 120f, 16f, "#c99a5c"),
        ),
        items = listOf(
            Item("☀️", 35f, 38f, 52f), Item("☁️", 105f, 35f, 40f), Item("🐦", 165f, 45f, 24f),
            Item("☁️", 235f, 30f, 38f), Item("🎈", 300f, 32f, 30f), Item("🌈", 365f, 40f, 40f),
            Item("🌳", 33f, 115f, 62f), Item("🌲", 100f, 118f, 44f), Item("🐎", 165f, 125f, 46f),
            Item("🐑", 233f, 130f, 40f), Item("🐈", 312f, 145f, 24f), Item("🌻", 372f, 125f, 36f),
            Item("🐄", 38f, 190f, 52f), Item("🚜", 105f, 195f, 50f), Item("🐖", 172f, 195f, 42f),
            Item("🐕", 235f, 200f, 38f), Item("🐓", 300f, 198f, 40f), Item("🦆", 365f, 200f, 36f),
            Item("🐥", 30f, 265f, 30f), Item("🌼", 100f, 270f, 28f), Item("🥕", 165f, 262f, 30f),
            Item("🐇", 235f, 262f, 36f), Item("🌷", 300f, 268f, 30f), Item("🐣", 365f, 262f, 32f),
        ),
    ),
    BeaverPicture(
        id = "sea",
        background = listOf(
            Shape.Sky("#8fe0ff", "#1f6fb8", 300f),
            Shape.Rect(0f, 0f, 400f, 14f, "#d4f4ff"),
            Shape.Ellipse(120f, 300f, 200f, 50f, "#f2d58a"),
            Shape.Ellipse(330f, 305f, 150f, 45f, "#e8c777"),
            Shape.Ellipse(200f, 292f, 34f, 16f, "#8a96a3"),
            Shape.Ellipse(60f, 296f, 24f, 10f, "#9aa6b2"),
            Shape.Ellipse(140f, 80f, 6f, 6f, "#e6f8ff"),
            Shape.Ellipse(150f, 62f, 4f, 4f, "#e6f8ff"),
            Shape.Ellipse(270f, 160f, 5f, 5f, "#e6f8ff"),
            Shape.Ellipse(60f, 160f, 5f, 5f, "#e6f8ff"),
            Shape.Ellipse(330f, 70f, 4f, 4f, "#e6f8ff"),
        ),
        items = listOf(
            Item("⛵", 40f, 26f, 40f), Item("🐬", 105f, 42f, 46f), Item("🐟", 170f, 45f, 32f),
            Item("🐳", 240f, 42f, 56f), Item("🐠", 305f, 45f, 36f), Item("🐡", 365f, 40f, 36f),
            Item("🦈", 45f, 115f, 52f), Item("🐠", 105f, 120f, 32f), Item("🐙", 170f, 115f, 54f),
            Item("🐟", 235f, 110f, 30f), Item("🐢", 300f, 120f, 48f), Item("🦑", 365f, 115f, 44f),
            Item("🌿", 35f, 190f, 40f), Item("🐡", 100f, 185f, 32f), Item("🦐", 170f, 190f, 32f),
            Item("🐠", 235f, 185f, 34f), Item("🐟", 300f, 185f, 28f), Item("🌿", 365f, 195f, 40f),
            Item("🦀", 35f, 268f, 40f), Item("🐚", 100f, 270f, 32f), Item("⭐", 170f, 272f, 30f),
            Item("🦞", 235f, 265f, 38f), Item("👑", 300f, 270f, 30f), Item("💎", 365f, 268f, 30f),
        ),
    ),
    BeaverPicture(
        id = "pond",
        background = listOf(
            Shape.Sky("#9fd8ff", "#e6f7ff", 150f),
            Shape.Ellipse(200f, 150f, 260f, 40f, "#5aa84a"),
            Shape.Rect(0f, 150f, 400f, 150f, "#63b44c"),
            Shape.Rect(0f, 165f, 400f, 72f, "#4fb3e8"),
            Shape.Rect(0f, 165f, 120f, 72f, "#6cc5f0"),
            Shape.Rect(118f, 160f, 150f, 12f, "#a8703f", 6f),
            Shape.Rect(126f, 173f, 150f, 12f, "#8a5a33", 6f),
            Shape.Rect(118f, 186f, 150f, 12f, "#a8703f", 6f),
            Shape.Rect(126f, 199f, 150f, 12f, "#8a5a33", 6f),
            Shape.Rect(118f, 212f, 150f, 12f, "#a8703f", 6f),
            Shape.Rect(126f, 225f, 150f, 12f, "#8a5a33", 6f),
            Shape.Ellipse(360f, 190f, 48f, 34f, "#7a4a24"),
            Shape.Ellipse(360f, 182f, 36f, 22f, "#946036"),
            Shape.Rect(0f, 237f, 400f, 63f, "#79c75a"),
        ),
        items = listOf(
            Item("☁️", 40f, 35f, 40f), Item("🐦", 110f, 45f, 22f), Item("🦅", 165f, 40f, 30f),
            Item("☁️", 240f, 32f, 34f), Item("🦋", 300f, 45f, 26f), Item("☀️", 362f, 38f, 48f),
            Item("🌲", 33f, 112f, 58f), Item("🌲", 100f, 105f, 50f), Item("🦌", 170f, 120f, 48f),
            Item("🌲", 235f, 108f, 46f), Item("🐿️", 300f, 125f, 34f), Item("🌲", 367f, 110f, 56f),
            Item("🐟", 40f, 205f, 26f), Item("🦆", 100f, 200f, 32f), Item("🦫", 175f, 178f, 50f),
            Item("🐟", 238f, 210f, 26f), Item("🐸", 300f, 200f, 32f), Item("🍃", 360f, 176f, 24f),
            Item("🍄", 35f, 265f, 32f), Item("🐌", 100f, 268f, 28f), Item("🌼", 165f, 270f, 26f),
            Item("🦔", 235f, 265f, 36f), Item("🐞", 300f, 272f, 24f), Item("🍁", 365f, 265f, 30f),
        ),
    ),
    BeaverPicture(
        id = "space",
        background = listOf(
            Shape.Sky("#0b1446", "#3a1f6e", 300f),
            Shape.Ellipse(20f, 80f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(140f, 20f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(260f, 90f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(330f, 150f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(60f, 230f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(190f, 160f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(380f, 230f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(120f, 140f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(280f, 20f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(215f, 250f, 2.5f, 2.5f, "#fff6c8"),
            Shape.Ellipse(200f, 312f, 260f, 62f, "#9aa0b5"),
            Shape.Ellipse(120f, 278f, 22f, 7f, "#7f859c"),
            Shape.Ellipse(300f, 290f, 30f, 8f, "#7f859c"),
        ),
        items = listOf(
            Item("🌙", 35f, 40f, 48f), Item("⭐", 100f, 30f, 24f), Item("☄️", 170f, 40f, 40f),
            Item("✨", 235f, 35f, 28f), Item("🛸", 300f, 40f, 44f), Item("⭐", 365f, 45f, 30f),
            Item("🪐", 45f, 120f, 56f), Item("✨", 105f, 105f, 22f), Item("🚀", 170f, 120f, 58f),
            Item("👽", 235f, 115f, 38f), Item("🌟", 300f, 112f, 30f), Item("🛰️", 365f, 115f, 40f),
            Item("⭐", 35f, 190f, 22f), Item("👩‍🚀", 100f, 195f, 46f), Item("☀️", 170f, 185f, 40f),
            Item("🌍", 240f, 195f, 60f), Item("💫", 300f, 185f, 30f), Item("🌕", 365f, 195f, 36f),
            Item("🚩", 35f, 262f, 28f), Item("👾", 100f, 262f, 32f), Item("🔭", 170f, 265f, 34f),
            Item("🤖", 235f, 262f, 36f), Item("🚙", 300f, 266f, 32f), Item("🌠", 365f, 262f, 32f),
        ),
    ),
    BeaverPicture(
        id = "garden",
        background = listOf(
            Shape.Sky("#8ad0ff", "#e3f6ff", 175f),
            Shape.Rect(0f, 165f, 400f, 135f, "#72c552"),
            Shape.Poly(listOf(Point(195f, 80f), Point(265f, 38f), Point(340f, 80f)), "#c8463c"),
            Shape.Rect(205f, 80f, 125f, 95f, "#ffd66b"),
            Shape.Rect(285f, 120f, 26f, 55f, "#9b5a2e", 3f),
            Shape.Rect(220f, 95f, 14f, 14f, "#bfe6ff", 2f),
            Shape.Rect(245f, 95f, 14f, 14f, "#bfe6ff", 2f),
            Shape.Rect(0f, 235f, 400f, 8f, "#5aa83f"),
            Shape.Ellipse(30f, 170f, 40f, 12f, "#5fb043"),
        ),
        items = listOf(
            Item("☀️", 35f, 38f, 50f), Item("☁️", 110f, 35f, 36f), Item("🐝", 170f, 45f, 24f),
            Item("🕊️", 230f, 28f, 26f), Item("🎈", 300f, 30f, 30f), Item("🌈", 365f, 40f, 40f),
            Item("🌳", 35f, 115f, 60f), Item("🍎", 100f, 105f, 26f), Item("🦋", 165f, 115f, 30f),
            Item("🐈", 232f, 140f, 30f), Item("🌸", 300f, 102f, 24f), Item("🐦", 370f, 105f, 26f),
            Item("🌻", 35f, 195f, 44f), Item("🐌", 100f, 205f, 28f), Item("🌷", 170f, 195f, 36f),
            Item("🚲", 240f, 200f, 44f), Item("🧺", 300f, 205f, 34f), Item("🐕", 365f, 195f, 40f),
            Item("🍓", 35f, 265f, 30f), Item("🐞", 100f, 270f, 24f), Item("🥕", 165f, 265f, 30f),
            Item("🐸", 233f, 268f, 30f), Item("🌼", 300f, 265f, 30f), Item("🦔", 365f, 265f, 34f),
        ),
    ),
    BeaverPicture(
        id = "town",
        background = listOf(
            Shape.Sky("#88cfff", "#dff3ff", 160f),
            Shape.Rect(5f, 70f, 60f, 90f, "#f4a261"),
            Shape.Rect(70f, 55f, 62f, 105f, "#8ecae6"),
            Shape.Rect(137f, 80f, 58f, 80f, "#e76f51"),
            Shape.Rect(200f, 65f, 66f, 95f, "#b8a1e3"),
            Shape.Rect(330f, 75f, 70f, 85f, "#f6d55c"),
            Shape.Rect(0f, 160f, 400f, 72f, "#d9d4cc"),
            Shape.Rect(0f, 232f, 400f, 68f, "#5c6470"),
            Shape.Rect(20f, 263f, 40f, 6f, "#ffffff", 2f),
            Shape.Rect(100f, 263f, 40f, 6f, "#ffffff", 2f),
            Shape.Rect(180f, 263f, 40f, 6f, "#ffffff", 2f),
            Shape.Rect(260f, 263f, 40f, 6f, "#ffffff", 2f),
            Shape.Rect(340f, 263f, 40f, 6f, "#ffffff", 2f),
        ),
        items = listOf(
            Item("☁️", 40f, 35f, 36f), Item("🚁", 110f, 30f, 40f), Item("✈️", 170f, 32f, 32f),
            Item("🎈", 235f, 40f, 26f), Item("🐦", 300f, 40f, 22f), Item("☀️", 370f, 38f, 44f),
            Item("🏪", 35f, 115f, 48f), Item("🏫", 100f, 115f, 50f), Item("🏥", 167f, 118f, 50f),
            Item("🏠", 235f, 120f, 46f), Item("🌳", 300f, 125f, 46f), Item("⛲", 367f, 118f, 44f),
            Item("🚦", 35f, 185f, 40f), Item("🧒", 100f, 192f, 36f), Item("🐕", 165f, 198f, 32f),
            Item("🛴", 235f, 195f, 34f), Item("🚏", 300f, 188f, 38f), Item("🌷", 365f, 200f, 30f),
            Item("🚒", 42f, 262f, 48f), Item("🚌", 108f, 264f, 46f), Item("🚗", 175f, 266f, 40f),
            Item("🚕", 240f, 266f, 40f), Item("🚲", 300f, 266f, 36f), Item("🚓", 365f, 262f, 42f),
        ),
    ),
    BeaverPicture(
        id = "jungle",
        background = listOf(
            Shape.Sky("#a8e6a1", "#2f8f4e", 300f),
            Shape.Ellipse(80f, 20f, 120f, 40f, "#3e9b4f"),
            Shape.Ellipse(320f, 15f, 130f, 40f, "#3e9b4f"),
            Shape.Rect(0f, 235f, 400f, 65f, "#7a5a2e"),
            Shape.Ellipse(200f, 238f, 230f, 18f, "#5f9e3a"),
            Shape.Rect(150f, 0f, 4f, 90f, "#2b6e2f"),
            Shape.Rect(270f, 0f, 4f, 70f, "#2b6e2f"),
            Shape.Ellipse(240f, 215f, 70f, 16f, "#4fa7d8"),
        ),
        items = listOf(
            Item("🌴", 35f, 45f, 56f), Item("🦜", 105f, 35f, 36f), Item("🍌", 170f, 40f, 30f),
            Item("🐒", 235f, 45f, 44f), Item("🦋", 300f, 35f, 28f), Item("🌴", 365f, 45f, 56f),
            Item("🐍", 35f, 120f, 40f), Item("🐵", 105f, 115f, 40f), Item("🌺", 165f, 112f, 32f),
            Item("🦒", 235f, 120f, 60f), Item("🐆", 300f, 125f, 44f), Item("🍍", 365f, 115f, 34f),
            Item("🐘", 45f, 190f, 58f), Item("🦓", 105f, 195f, 44f), Item("🌿", 165f, 185f, 34f),
            Item("🦛", 235f, 200f, 48f), Item("🐊", 300f, 202f, 44f), Item("🐢", 365f, 195f, 34f),
            Item("🦁", 40f, 262f, 50f), Item("🐸", 100f, 270f, 30f), Item("🍄", 165f, 268f, 30f),
            Item("🐯", 235f, 262f, 44f), Item("🐜", 300f, 272f, 24f), Item("🥥", 365f, 265f, 32f),
        ),
    ),
    BeaverPicture(
        id = "winter",
        background = listOf(
            Shape.Sky("#a9d8f5", "#eef8ff", 160f),
            Shape.Ellipse(120f, 170f, 230f, 50f, "#ffffff"),
            Shape.Ellipse(330f, 165f, 170f, 45f, "#f4fbff"),
            Shape.Rect(0f, 165f, 400f, 135f, "#ffffff"),
            Shape.Ellipse(300f, 285f, 120f, 14f, "#bfe3f7"),
            Shape.Ellipse(80f, 230f, 40f, 8f, "#e3f1fa"),
        ),
        items = listOf(
            Item("❄️", 35f, 35f, 28f), Item("☁️", 105f, 38f, 38f), Item("❄️", 170f, 30f, 22f),
            Item("☀️", 240f, 40f, 40f), Item("❄️", 300f, 30f, 26f), Item("🦉", 365f, 40f, 32f),
            Item("🌲", 35f, 112f, 60f), Item("🏔️", 105f, 105f, 50f), Item("🏠", 170f, 115f, 46f),
            Item("🎄", 235f, 115f, 54f), Item("🦌", 300f, 120f, 46f), Item("🌲", 365f, 112f, 56f),
            Item("⛄", 40f, 190f, 56f), Item("🐧", 105f, 195f, 36f), Item("🛷", 170f, 200f, 40f),
            Item("🧣", 235f, 190f, 32f), Item("⛸️", 300f, 195f, 32f), Item("🦊", 365f, 195f, 36f),
            Item("🐇", 35f, 265f, 32f), Item("🎿", 105f, 265f, 36f), Item("🧤", 165f, 268f, 28f),
            Item("🎁", 235f, 265f, 36f), Item("🐿️", 300f, 268f, 30f), Item("❄️", 365f, 268f, 28f),
        ),
    ),
)

fun pictureById(id: String): BeaverPicture = BEAVER_PICTURES.first { it.id == id }

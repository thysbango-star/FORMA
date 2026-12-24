package com.rovian.space

/**
 * What The Space offers to build a picture from, after Apple's Image Playground: concepts in four groups
 * (themes, costumes, accessories, places), a style, a description in your own words, and optionally a person
 * from your photos. Each concept carries the words the picture model is given.
 */
data class Concept(val id: String, val label: String, val emoji: String, val group: Group, val words: String) {
    enum class Group(val title: String) { THEMES("Themes"), COSTUMES("Costumes"), ACCESSORIES("Accessories"), PLACES("Places") }
}

data class Style(val id: String, val label: String, val words: String, val swatch: Long)

object Catalog {
    val concepts = listOf(
        // Themes
        Concept("birthday", "Birthday", "🎂", Concept.Group.THEMES, "a birthday celebration with cake and candles"),
        Concept("disco", "Disco", "🪩", Concept.Group.THEMES, "a disco party with a mirror ball and coloured lights"),
        Concept("fireworks", "Fireworks", "🎆", Concept.Group.THEMES, "fireworks bursting in the sky"),
        Concept("winter", "Winter", "❄️", Concept.Group.THEMES, "a snowy winter day"),
        Concept("summer", "Summer", "☀️", Concept.Group.THEMES, "a bright summer day"),
        Concept("outer-space", "Outer space", "🪐", Concept.Group.THEMES, "outer space with planets and stars"),
        Concept("underwater", "Underwater", "🐠", Concept.Group.THEMES, "an underwater scene with fish and bubbles"),
        Concept("fantasy", "Fantasy", "🐉", Concept.Group.THEMES, "a gentle fantasy world"),
        Concept("love", "Love", "💗", Concept.Group.THEMES, "hearts and warmth"),
        Concept("music", "Music", "🎵", Concept.Group.THEMES, "music notes and instruments"),
        // Costumes
        Concept("astronaut", "Astronaut", "👩‍🚀", Concept.Group.COSTUMES, "wearing an astronaut suit"),
        Concept("chef", "Chef", "🧑‍🍳", Concept.Group.COSTUMES, "dressed as a chef with a tall white hat"),
        Concept("wizard", "Wizard", "🧙", Concept.Group.COSTUMES, "dressed as a wizard with a starry robe"),
        Concept("pirate", "Pirate", "🏴‍☠️", Concept.Group.COSTUMES, "dressed as a friendly pirate"),
        Concept("knight", "Knight", "🛡️", Concept.Group.COSTUMES, "in shining knight's armour"),
        Concept("explorer", "Explorer", "🧭", Concept.Group.COSTUMES, "dressed as an explorer"),
        Concept("rockstar", "Rock star", "🎸", Concept.Group.COSTUMES, "dressed as a rock star"),
        Concept("detective", "Detective", "🕵️", Concept.Group.COSTUMES, "dressed as a detective with a long coat"),
        // Accessories
        Concept("sunglasses", "Sunglasses", "🕶️", Concept.Group.ACCESSORIES, "wearing sunglasses"),
        Concept("party-hat", "Party hat", "🥳", Concept.Group.ACCESSORIES, "wearing a party hat"),
        Concept("crown", "Crown", "👑", Concept.Group.ACCESSORIES, "wearing a small golden crown"),
        Concept("headphones", "Headphones", "🎧", Concept.Group.ACCESSORIES, "wearing big headphones"),
        Concept("scarf", "Scarf", "🧣", Concept.Group.ACCESSORIES, "wearing a cosy scarf"),
        Concept("balloons", "Balloons", "🎈", Concept.Group.ACCESSORIES, "holding balloons"),
        Concept("flowers", "Flowers", "💐", Concept.Group.ACCESSORIES, "holding a bunch of flowers"),
        Concept("coffee", "Coffee", "☕", Concept.Group.ACCESSORIES, "holding a cup of coffee"),
        // Places
        Concept("beach", "Beach", "🏖️", Concept.Group.PLACES, "on a sunny beach"),
        Concept("city-night", "City at night", "🌃", Concept.Group.PLACES, "in a city at night with glowing windows"),
        Concept("forest", "Forest", "🌲", Concept.Group.PLACES, "in a green forest"),
        Concept("mountains", "Mountains", "🏔️", Concept.Group.PLACES, "in the mountains"),
        Concept("desert", "Desert", "🏜️", Concept.Group.PLACES, "in a desert with dunes"),
        Concept("cafe", "Café", "🥐", Concept.Group.PLACES, "in a cosy café"),
        Concept("stage", "Stage", "🎤", Concept.Group.PLACES, "on a stage under spotlights"),
        Concept("garden", "Garden", "🌷", Concept.Group.PLACES, "in a flower garden"),
    )

    /** Styles, the first three after Playground's own, then the painterly ones iOS 26 added. */
    val styles = listOf(
        Style("animation", "Animation", "a soft 3D animated film style with rounded shapes, gentle lighting and expressive faces", 0xFF7F7BFF),
        Style("illustration", "Illustration", "a flat 2D illustration with clean shapes, bold simple colours and minimal shading", 0xFFFF7AB6),
        Style("sketch", "Sketch", "a hand-drawn pencil sketch on off-white paper with light colour washes", 0xFFB8B2A6),
        Style("watercolor", "Watercolour", "a loose watercolour painting with soft edges and paper texture", 0xFF5FB8E8),
        Style("oil", "Oil painting", "a classical oil painting with visible brush strokes and rich colour", 0xFFC08A3E),
        Style("vector", "Vector", "a crisp vector graphic with geometric shapes and smooth gradients", 0xFF3FD0A0),
        Style("print", "Print", "a risograph print with grainy texture and a limited ink palette", 0xFFFF6B4A),
        Style("anime", "Anime", "a Japanese animation style with clean line art and cel shading", 0xFFFFB547),
    )

    /** Emoji people mix most, grouped like a keyboard. Plain Unicode emoji, drawn by the phone's own font. */
    val emoji = listOf(
        "😀", "😂", "🥹", "😍", "😎", "🤔", "😴", "🥳", "😭", "😡", "🤯", "🥶",
        "👻", "🤖", "👽", "💀", "🎃", "😺", "🐶", "🐱", "🦊", "🐼", "🐸", "🐙",
        "🦄", "🐝", "🦥", "🐢", "🦖", "🐧", "🐳", "🦋", "🌵", "🌸", "🍄", "🌈",
        "🔥", "⭐", "🌙", "⚡", "💧", "❄️", "🍕", "🍩", "🍓", "🥑", "🌮", "🍿",
        "☕", "🎂", "🎸", "🎧", "🎮", "⚽", "🏀", "🚀", "💡", "📚", "💎", "👑",
        "🕶️", "🎩", "🧢", "💖", "💯", "✨", "🎈", "🎁", "🪩", "🧠", "👀", "🫶",
    )

    fun concept(id: String) = concepts.firstOrNull { it.id == id }
    fun style(id: String) = styles.firstOrNull { it.id == id } ?: styles.first()
}

/** What the person asked for. Turned into words for the picture model by [Prompts]. */
data class Request(
    val description: String,
    val concepts: List<Concept>,
    val style: Style,
    val customStyle: String = "",
    val withPerson: Boolean = false,
    val editingPrevious: Boolean = false,
)

object Prompts {
    /** The words for an image in the Image tab. */
    fun image(r: Request): String = buildString {
        val styleWords = r.customStyle.trim().ifEmpty { r.style.words }
        append("Create one square image in ").append(styleWords).append(". ")
        val subject = r.description.trim()
        when {
            subject.isNotEmpty() -> append("Subject: ").append(subject).append(". ")
            r.withPerson -> append("Subject: the person in the attached photo. ")
            else -> append("Subject: a friendly character. ")
        }
        val wearing = r.concepts.filter { it.group == Concept.Group.COSTUMES || it.group == Concept.Group.ACCESSORIES }
        val scene = r.concepts.filter { it.group == Concept.Group.THEMES || it.group == Concept.Group.PLACES }
        if (wearing.isNotEmpty()) append("The subject is ").append(wearing.joinToString(", ") { it.words }).append(". ")
        if (scene.isNotEmpty()) append("Setting: ").append(scene.joinToString(", ") { it.words }).append(". ")
        if (r.withPerson) append("Base the main character on the person in the attached photo: keep their likeness, " +
            "skin tone and hair, flattering and respectful. ")
        if (r.editingPrevious) append("Start from the attached picture and change only what these words ask for. ")
        append("One clear subject, pleasing composition. No text, letters, logos or watermarks.")
    }

    /** The words for a new emoji in the Emoji tab. */
    fun emoji(mix: List<String>, description: String): String = buildString {
        append("Create one new emoji as a sticker, in the glossy, rounded 3D style of modern phone emoji. ")
        if (mix.isNotEmpty()) append("Blend these emoji into a single new character or object: ").append(mix.joinToString(" ")).append(". ")
        if (description.isNotBlank()) append("It shows: ").append(description.trim()).append(". ")
        append("Centred, filling most of the frame, bold readable silhouette at small sizes. ")
        append("Plain pure white background with nothing else on it, no shadow on the background, no text.")
    }
}

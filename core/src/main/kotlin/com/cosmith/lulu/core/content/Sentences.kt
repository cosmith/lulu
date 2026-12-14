package com.cosmith.lulu.core.content

/**
 * A short sentence to read, made of words the child can decode and little words
 * (le, a, est…) met before. Research has children read sentences very early: decoding
 * is for reading meaning, not lists. Its picture comes once it has been read.
 */
data class Sentence(val words: List<Word>, val picture: String) : Item {
    val text: String get() = words.joinToString(" ") { it.text }
    override val id: String get() = Sentences.PREFIX + text
    override val parts: List<Part>
        get() = words.flatMapIndexed { i, w -> if (i == 0) w.parts else listOf(Part(null, " ")) + w.parts }
    override val spoken: String get() = text
}

object Sentences {
    const val PREFIX = "phrase:"

    /** Words in [Words], or "rit:r,i,(t)" for a word only sentences use. */
    private fun s(picture: String, vararg words: String) = Sentence(
        words.map { spec ->
            if (":" in spec) {
                val (text, parts) = spec.split(":")
                Words.w(text, picture, *parts.split(",").toTypedArray())
            } else {
                Words.find(Words.PREFIX + spec) ?: error("no word $spec")
            }
        },
        picture,
    )

    val all: List<Sentence> by lazy {
        listOf(
            s("📖", "papa", "lit"),
            s("🐱", "le", "chat", "a", "bu:b,u"),
            s("👶", "le", "bébé", "rit:r,i,(t)"),
            s("📖", "il", "a", "lu:l,u"),
            s("🧶", "le", "chat", "joue:j,ou,(e)"),
            s("🐭", "la", "souris", "file:f,i,l,(e)"),
            s("🐄", "la", "vache", "a", "bu:b,u"),
            s("🐺", "papa", "a", "vu:v,u", "le", "loup"),
            s("🚲", "le", "vélo", "de", "papa"),
            s("🩰", "elle", "a", "sali:s,a,l,i", "le", "tutu"),
            s("🐢", "la", "tortue", "est", "là:l,a=à"),
            s("🦁", "le", "lion", "dort:d,o,r,(t)"),
            s("🏍️", "la", "moto", "file:f,i,l,(e)"),
            s("🤖", "le", "robot:r,o,b,o,(t)", "parle:p,a,r,l,(e)"),
            s("📚", "maman", "lit"),
            s("⭐", "il", "a", "une", "étoile"),
            s("🐰", "elle", "a", "un", "lapin"),
            s("👨‍👩‍👧", "papa", "et", "maman"),
            s("🐈", "papa", "a", "vu:v,u", "les", "chats:ch,a,(ts)"),
            s("🐈", "les", "chats:ch,a,(ts)", "jouent:j,ou,(ent)"),
            s("😴", "les", "lapins:l,a,p,in,(s)", "dorment:d,o,r,m,(ent)"),
            s("🐶", "le", "chien", "a", "vu:v,u", "le", "hérisson"),
            s("🐸", "la", "grenouille", "est", "dans:d,an,(s)", "la", "mer"),
            s("☀️", "il", "y:y", "a", "du:d,u", "soleil"),
        )
    }

    private val byId: Map<String, Sentence> by lazy { all.associateBy { it.id } }

    fun find(id: String): Sentence? = byId[id]
}

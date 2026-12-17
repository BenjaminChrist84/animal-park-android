package io.github.benjaminchrist84.animalpark.core.model

/** A grown-up animal on the island. Each one has a stand and (eventually) a mini-game. */
enum class Animal(val id: String) {
    FOX("fox"),
    OWL("owl"),
    OCTOPUS("octopus"),
    BEAR("bear"),
    CHAMELEON("chameleon"),
    BEE("bee"),
    ROOSTER("rooster"),
    RABBIT("rabbit"),
    ELEPHANT("elephant"),
    FROG("frog"),
    PARROT("parrot"),
    SQUIRREL("squirrel"),
    BEAVER("beaver"),
    PENGUIN("penguin"),
    DOG("dog"),
    ;

    companion object {
        fun fromId(id: String): Animal? = entries.firstOrNull { it.id == id }
    }
}

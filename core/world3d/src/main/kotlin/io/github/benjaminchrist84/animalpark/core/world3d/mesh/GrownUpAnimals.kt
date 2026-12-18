package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import io.github.benjaminchrist84.animalpark.core.world3d.math.StandGeometry
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up animals at the stands, like the web's `createGrownUpAnimal` (`src/world/models.js`): the owl, the
 * octopus, the chameleon, the rooster, the frog and the squirrel are built in code ([Owl], [Octopus], [Chameleon],
 * [Rooster], [Frog], [Squirrel]); the others are Kenney Cube Pets, loaded by the renderer. Every animal stands at its
 * stand's [StandPlacement.animalHeight] behind the counter, on the prop that lifts it (step, tub, branch, straw bale
 * or carrot crate).
 *
 * A code-built animal hangs under a sleeper node ([sleeperNode], like the web's `sleeper` group), which the renderer
 * poses while the stand is closed (nodding and breathing, [ClosedStand.Pose]) and for the hop when it opens.
 */
object GrownUpAnimals {
    val codeBuilt: Set<Animal> = setOf(Animal.OWL, Animal.OCTOPUS, Animal.CHAMELEON, Animal.ROOSTER, Animal.FROG, Animal.SQUIRREL)

    fun sleeperNode(animal: Animal) = "sleeper-${animal.id}"

    /** Where the animal's feet are in stand space: behind the counter at the stand's animal height. */
    fun feet(stand: StandPlacement): Affine = Affine.translation(0.0, stand.animalHeight, StandGeometry.ANIMAL_Z)

    /** The sleeper node and the code-built animal's nodes under it; empty for a Kenney animal. */
    fun nodes(stand: StandPlacement): List<MovingNode> {
        val animal = stand.animal
        val sleeper = sleeperNode(animal)
        val feet = feet(stand)
        val nodes = when (animal) {
            Animal.OWL -> Owl.nodes(feet, sleeper)
            Animal.OCTOPUS -> Octopus.nodes(feet, sleeper)
            Animal.CHAMELEON -> Chameleon.nodes(feet, sleeper)
            Animal.ROOSTER -> Rooster.nodes(feet, sleeper)
            Animal.FROG -> Frog.nodes(feet, sleeper)
            Animal.SQUIRREL -> Squirrel.nodes(feet, sleeper)
            else -> return emptyList()
        }
        return listOf(MovingNode(sleeper, null, Affine.IDENTITY, Parts())) + nodes
    }

    /** The idle movement of a code-built animal. */
    fun motion(animal: Animal, random: Random = Random.Default): Motion? = when (animal) {
        Animal.OWL -> Owl.OwlMotion(random)
        Animal.OCTOPUS -> Octopus.OctopusMotion()
        Animal.CHAMELEON -> Chameleon.ChameleonMotion(random)
        Animal.ROOSTER -> Rooster.RoosterMotion(random)
        Animal.FROG -> Frog.FrogMotion(random)
        Animal.SQUIRREL -> Squirrel.SquirrelMotion(random)
        else -> null
    }

    /** Materials whose colour changes at run time, by colour key (a flag above the colour bits, [Chameleon.SKIN]): name and colour at time 0 (sRGB). */
    val animatedMaterials: Map<Int, Pair<String, Int>> get() = Chameleon.materials

    /**
     * The extra movement of a Kenney animal around its feet at [time], on top of its idle animation (web
     * `createGrownUpAnimal`): the rabbit does two little hops every five seconds, the bee hovers and drifts (its
     * offsets scaled by the bee's 0.8 like on the web); `null` for the others.
     */
    fun kenneyIdle(animal: Animal, time: Double): Affine? = when (animal) {
        Animal.RABBIT -> {
            val since = time % 5
            Affine.translation(0.0, if (since < 1) abs(sin(since * Math.PI * 2)) * 0.22 else 0.0, 0.0)
        }
        Animal.BEE -> Affine.compose(
            v(sin(time * 0.7) * 0.12 * BEE_SCALE, sin(time * 2.3) * 0.09 * BEE_SCALE, 0.0),
            v(sin(time * 2.3 + 1) * 0.05, 0.0, sin(time * 0.7 + 0.8) * 0.08),
        )
        else -> null
    }

    private const val BEE_SCALE = 0.8
}

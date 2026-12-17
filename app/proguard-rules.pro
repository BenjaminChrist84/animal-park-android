# Navigation 3 keys are serialized with kotlinx.serialization.
-keepclassmembers @kotlinx.serialization.Serializable class io.github.benjaminchrist84.animalpark.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

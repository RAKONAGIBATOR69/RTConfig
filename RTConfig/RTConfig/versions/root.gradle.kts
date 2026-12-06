@file:Suppress("DSL_SCOPE_VIOLATION")
/**
 * WHATEVER HAPPENS HERE MUST ALSO BE APPLIED IN lwjgl-repacked
 */
plugins {
    alias(libs.plugins.kotlin) apply false
    id(pgtLibs.plugins.pgtRoot.get().pluginId)
}

preprocess {
    createNode("1.8.9-forge", 10809, "srg")
}
rootProject.name = "TejidosAltiplano"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

include(":shared")
include(":androidApp")
// Servidor de práctica: imita el servicio del laboratorio. En el examen real ya te lo dan corriendo.
include(":server")

pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "JannahOS"
include(":app")
// Mushaf page images: an on-demand Play asset pack, downloaded only when the Mushaf is opened.
include(":mushaf_pack")

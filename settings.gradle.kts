pluginManagement {
  repositories {
    gradlePluginPortal()
    google()
    mavenCentral()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
    maven {
      url = uri("https://download.linphone.org/maven_repository")
      content {
        includeGroup("org.linphone")
      }
    }
  }
}

rootProject.name = "callertune"

include(":app")
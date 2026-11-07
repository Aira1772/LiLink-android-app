// The Tencent mirror is a pure proxy of Maven Central + Google's Maven repository. It is listed
// first because this build network cannot complete a TLS handshake with repo.maven.apache.org or
// dl.google.com; Gradle aborts on a transport error instead of falling through to the next repo, so
// the mirror has to be reached before the originals. Remove it once the direct hosts work.
pluginManagement {
    repositories {
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        google()
        mavenCentral()
    }
}

rootProject.name = "LiLink"
include(":app")

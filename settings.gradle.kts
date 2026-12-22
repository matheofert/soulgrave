// Soulgrave — multi-version (Stonecutter) : un seul code source, un .jar par jalon Minecraft.
// Les nœuds activés ici sont ceux qui compilent ; on en ajoute un à chaque portage validé (voir docs/MULTIVERSION.md).
// Patron repris de Kaldrith (settings.gradle.kts).
pluginManagement {
	repositories {
		maven("https://maven.fabricmc.net/") { name = "Fabric" }
		maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
		mavenCentral()
		gradlePluginPortal()
	}
}

plugins {
	// Outils de compilation uniquement : rien n'est embarqué dans le mod, les joueurs n'installent que Fabric API.
	id("dev.kikugie.stonecutter") version "0.10.1"
	id("dev.kikugie.loom-back-compat") version "0.3"
}

// Jalons visés (de la plus récente à la plus ancienne).
val allNodes = listOf("26.3", "26.2", "26.1.2", "1.21.11", "1.21.4", "1.21.1")
// Versions validées (compilent) : celles chargées par défaut, dans l'IDE et par ./gradlew build.
val readyNodes = listOf("26.2")
// -Psoulgrave.nodes=1.21.4 : charge ce nœud en plus de 26.2 (un nœud qui casse ne bloque pas les autres, chacun se compile à part).
// -Psoulgrave.nodes=26.3,1.21.1 : une liste. -Psoulgrave.nodes=all : tous d'un coup.
val requested = providers.gradleProperty("soulgrave.nodes").orNull
val selected = when {
	requested == null -> readyNodes
	requested == "all" -> allNodes
	else -> requested.split(",").map { it.trim() }.filter { it in allNodes }
}

stonecutter {
	create(rootProject) {
		// 26.2 est toujours présente : c'est la version de référence du code source
		versions(*(listOf("26.2") + selected).distinct().toTypedArray())
		vcsVersion = "26.2"
	}
}

rootProject.name = "soulgrave"

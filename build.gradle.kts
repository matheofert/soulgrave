import org.gradle.api.file.FileTreeElement
import org.gradle.api.specs.Spec

// Script commun à chaque nœud Stonecutter (versions/<mc>/). Les différences de version sont dans la table NODES.
// Patron repris de Kaldrith (build.gradle.kts), adapté à Soulgrave (un seul jeu de sources « main », pas de split client).
plugins {
	// Choisit tout seul net.fabricmc.fabric-loom (26.x, jeu non obfusqué) ou net.fabricmc.fabric-loom-remap (1.21.x).
	id("dev.kikugie.loom-back-compat")
}

/** Un jalon : jeu de compilation, Fabric API, plage acceptée dans fabric.mod.json, Java, Fabric Loader minimal. */
data class Node(val minecraft: String, val fabricApi: String, val compat: String, val java: Int, val loaderMin: String)

// Fabric API : versions de Kaldrith (maven.fabricmc.net, relevé du 2026-12-09) ; 26.2 garde celle du build Soulgrave qui passe ;
// 26.3 vient de docs/MULTIVERSION_PLAN.md (à reconfirmer sur https://fabricmc.net/develop).
val NODES = mapOf(
	"26.3" to Node("26.3", "0.170.0+26.3", "~26.3", 25, "0.19.5"),
	"26.2" to Node("26.2", "0.155.2+26.2", "~26.2", 25, "0.19.0"),
	"26.1.2" to Node("26.1.2", "0.155.4+26.1.2", ">=26.1 <26.2", 25, "0.19.0"),
	"1.21.11" to Node("1.21.11", "0.141.7+1.21.11", "~1.21.11", 21, "0.16.0"),
	"1.21.4" to Node("1.21.4", "0.119.4+1.21.4", "~1.21.4", 21, "0.16.0"),
	"1.21.1" to Node("1.21.1", "0.116.19+1.21.1", ">=1.21 <=1.21.1", 21, "0.16.0"),
)
val node = NODES[stonecutter.current.version] ?: error("Nœud Stonecutter inconnu : ${stonecutter.current.version}")
val unobfuscated = stonecutter.eval(stonecutter.current.version, ">=26.1")

version = "${property("mod_version")}+${node.minecraft}"
group = property("maven_group") as String

base {
	archivesName.set(property("archives_base_name") as String)
}

// Surcharges de ressources propres au nœud : versions/<mc>/src/main/resources (voir docs/MULTIVERSION.md).
// Le chemin est relatif au dossier du nœud (versions/<mc>/). L'overlay n'est PAS un srcDir du sourceSet : il est ajouté
// par « from » dans processResources (voir plus bas), après la base, pour que ses fichiers remplacent ceux de la base.
val overlayRoot = file("src/main/resources")
// Chemins (relatifs, avec « / ») de l'overlay, calculés à la configuration.
val overlayPaths: Set<String> =
	if (overlayRoot.isDirectory) {
		overlayRoot.walkTopDown().filter { it.isFile }.map { it.relativeTo(overlayRoot).invariantSeparatorsPath }.toSet()
	} else {
		emptySet()
	}

repositories {
	// Aucune dépendance tierce à l'exécution : Soulgrave n'utilise que Fabric API.
	// Maven Central : dépendances de test (JUnit) seulement.
	mavenCentral()
}

loom {
	// Un seul jeu de sources pour le code commun ET client. Les classes client (SoulgraveClient, network.client.*)
	// ne sont jamais chargées sur serveur dédié (entrypoint « client »).
	mods {
		register("soulgrave") {
			sourceSet(sourceSets["main"])
		}
	}

	// (dossiers de lancement par version retirés : runDir(String) est déprécié et bloquait la compilation du script ;
	// chaque nœud utilise son dossier run/ par défaut, qui est déjà distinct par nœud)
}

// GameTests (Fabric API) : nœuds 26.x seulement (jeu non obfusqué). Désactivés sur 1.21.x : l'API de test de
// Minecraft diffère (voir docs/MULTIVERSION_PLAN.md §3). Crée le jeu de sources « gametest » (src/gametest)
// et attache runGameTest à « check » donc à « build ».
if (unobfuscated) {
	fabricApi {
		configureTests {
			createSourceSet = true
			modId = "soulgrave-gametest"
			enableGameTests = true
			enableClientGameTests = false
			eula = true // Nécessaire au serveur de test ; vaut acceptation de l'EULA Minecraft.
		}
	}
}

dependencies {
	"minecraft"("com.mojang:minecraft:${node.minecraft}")
	loomx.applyMojangMappings()
	// loom-back-compat fournit « modImplementation » dans les deux variantes de Loom (patron de Kaldrith).
	"modImplementation"("net.fabricmc:fabric-loader:${property("loader_version")}")
	// Seule dépendance obligatoire à l'exécution.
	"modImplementation"("net.fabricmc.fabric-api:fabric-api:${node.fabricApi}")
	// Tests unitaires (JUnit 5 fourni par fabric-loader-junit).
	"testImplementation"("net.fabricmc:fabric-loader-junit:${property("loader_version")}")
}

tasks.withType<Test>().configureEach {
	useJUnitPlatform()
}

// Renommages simples entre versions, appliqués aux sources générées par Stonecutter (build/generated/stonecutter)
// juste après leur génération. Chaque règle est idempotente et sans effet si le code utilise déjà
// des commentaires //? if ... pour la même différence (voir docs/MULTIVERSION.md).
val sourceRewrites: List<Pair<Regex, String>> = buildList {
	val v = stonecutter.current.version
	if (stonecutter.eval(v, "<26.1")) {
		// anciens noms Fabric du réseau
		add(Regex("PayloadTypeRegistry\\.serverboundPlay\\(\\)") to "PayloadTypeRegistry.playC2S()")
		add(Regex("PayloadTypeRegistry\\.clientboundPlay\\(\\)") to "PayloadTypeRegistry.playS2C()")
	}
	if (stonecutter.eval(v, "<1.21.11")) {
		// 1.21.11 a renommé ResourceLocation en Identifier (et ResourceKey#location() en identifier())
		add(Regex("\\bIdentifierException\\b") to "ResourceLocationException")
		add(Regex("\\bIdentifier\\b") to "ResourceLocation")
		add(Regex("\\.identifier\\(\\)") to ".location()")
		add(Regex("net\\.minecraft\\.advancements\\.criterion\\.") to "net.minecraft.advancements.critereon.")
	}
}
if (sourceRewrites.isNotEmpty()) {
	tasks.matching { it.name.startsWith("stonecutterGenerate") }.configureEach {
		doLast {
			val root = layout.buildDirectory.dir("generated/stonecutter").get().asFile
			root.walkTopDown().filter { it.isFile && it.extension == "java" }.forEach { f ->
				val old = f.readText()
				var text = old
				sourceRewrites.forEach { (re, to) -> text = re.replace(text, to) }
				if (text != old) {
					f.writeText(text)
				}
			}
		}
	}
}

// fabric.mod.json : version du mod, plage Minecraft, Java et Loader propres à chaque nœud (voir src/main/resources/fabric.mod.json)
val resourceProps = mapOf(
	"version" to project.version.toString(),
	"minecraft" to node.compat,
	"java" to node.java.toString(),
	"loader" to node.loaderMin,
)
// Chemins de la base à ne pas embarquer pour ce nœud (un overlay ne sait pas supprimer) :
// assets/soulgrave/items/*.json (définitions d'objets client) n'existe qu'à partir de 1.21.4.
val baseExcludePrefixes: List<String> =
	if (stonecutter.eval(stonecutter.current.version, "<1.21.4")) listOf("assets/soulgrave/items/") else emptyList()

// Base : on écarte les chemins que l'overlay redéfinit et les préfixes exclus pour ce nœud.
sourceSets["main"].resources.exclude(Spec<FileTreeElement> { el ->
	val rel = el.relativePath.pathString
	rel in overlayPaths || baseExcludePrefixes.any { rel.startsWith(it) }
})

tasks.named<ProcessResources>("processResources") {
	inputs.properties(resourceProps)
	// Filet de sécurité : un doublon restant ne fait plus échouer le build (le premier gagne ; la base n'a plus ces chemins).
	duplicatesStrategy = DuplicatesStrategy.INCLUDE
	// Overlay du nœud, après la base (expand/filtres ci-dessous s'appliquent aussi à lui).
	from(overlayRoot)
	filesMatching("fabric.mod.json") {
		expand(resourceProps)
	}
	filesMatching("*.mixins.json") {
		expand(resourceProps)
		// compatibilityLevel suit la version de Java du nœud (le fichier source dit JAVA_25 ; un futur « JAVA_${java} » marche aussi)
		filter(Transformer<String?, String> { it!!.replace("\"JAVA_25\"", "\"JAVA_${node.java}\"") })
	}
}

// Le fabric.mod.json des GameTests (src/gametest/resources) fixe « ~26.2 » : on l'aligne sur le nœud (26.1.2, 26.3).
tasks.withType<ProcessResources>().matching { it.name == "processGametestResources" }.configureEach {
	inputs.property("gametestMinecraft", node.compat)
	filesMatching("fabric.mod.json") {
		filter(Transformer<String?, String> {
			Regex("(\"minecraft\"\\s*:\\s*)\"[^\"]*\"").replace(it!!, "$1\"${node.compat}\"")
		})
	}
}

tasks.withType<JavaCompile>().configureEach {
	options.release.set(node.java)
	options.encoding = "UTF-8" // commentaires et messages accentués
	// toutes les erreurs d'un coup (javac s'arrête à 100 par défaut) : un seul aller-retour par version
	options.compilerArgs.addAll(listOf("-Xmaxerrs", "2000"))
}

java {
	withSourcesJar()
	sourceCompatibility = JavaVersion.toVersion(node.java)
	targetCompatibility = JavaVersion.toVersion(node.java)
}

// Rassemble les .jar de toutes les versions dans build/libs/ à la racine (pratique pour la publication).
// 26.x : « jar » est le jar final ; 1.21.x : le jar final est « remapJar ».
tasks.register<Copy>("collectJar") {
	group = "build"
	from(tasks.named(if (unobfuscated) "jar" else "remapJar"))
	into(rootProject.layout.buildDirectory.dir("libs"))
	dependsOn("build")
}

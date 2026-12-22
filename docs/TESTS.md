# Tests de Soulgrave (lot E)

Rien n'a pu être compilé ni exécuté dans l'environnement de rédaction : lancer d'abord `gradle test`, puis les GameTests.

## Tests unitaires (JUnit 5) — `src/test/java/fr/matheo/soulgrave/`
| Fichier | Couvre |
|---|---|
| `death/PlacementRulesTest` | vide, lave, eau, End (recherche clairsemée), rayon croissant, plus proche gagne, égalité (descendre), colonne interdite, bornes |
| `death/GraveRulesTest` | protection (échelle, désactivée, sans garde), expiration, XP vanilla, siphon, Lien d'âme, usure |
| `config/SoulgraveConfigTest` | défauts, bornes, types invalides, `levelRule`, fichier invalide/absent (aucune exception), aller-retour Gson |
| `config/GraveLevelsTest` | 3 règles de progression (morts, XP, temps), bornage 1..5, tables invalides, seuils croissants forcés, protection effective |
| `item/CooldownAndAuditTest` | `PlayerCooldowns`, `MasterKeyAudit` (désactivée, cooldown, journal) |
| `item/KeyBindingTest` | `KeyBinding.opens()` — **pas 100 % pur** : `KeyBinding` initialise des codecs Minecraft, donc `Bootstrap.bootStrap()` est appelé en `@BeforeAll` |

Les tests de `config` sont dans le même paquet que les classes testées (accès à `parse`/`toJson`, volontairement non publics). Ils restaurent les singletons (`SoulgraveConfig.load(null)`, `GraveLevels.load(null)`) après chaque test. Les fichiers temporaires passent par `@TempDir`.

## GameTests — `src/gametest/`
Mod de test `soulgrave-gametest` (`src/gametest/resources/fabric.mod.json`, entrypoint `fabric-gametest` → `SoulgraveGameTests`). Structure : le modèle vide par défaut de `fabric-gametest-api` (`fabric-gametest-api-v1:empty`) ; chaque test construit son sol.

Scénarios : mort → tombe + inventaire vidé ; récupération par le propriétaire (armure rééquipée, surplus au sol) ; refus à un autre joueur pendant la protection ; clé de tombe ouvrant pendant la protection (et clé d'une autre tombe refusée) ; double récupération sans duplication ; mort dans le vide ; mort dans la lave ; keepInventory sans tombe ; expiration → objets au sol.

Lancement : `./gradlew runGameTest` si la tâche existe (créée par `fabricApi.configureTests`), sinon `./gradlew runTestmodServer` avec `-Dfabric-api.gametest` (voir ci-dessous).

## À vérifier / ajouter dans build.gradle
`build.gradle` (lot A) contient déjà `fabricApi.configureTests { createSourceSet = true; modId = "soulgrave-gametest"; enableGameTests = true ... }`, `testImplementation fabric-loader-junit` et `test { useJUnitPlatform() }` : **aucun ajout obligatoire** si `configureTests` fait bien son travail. Si les tâches ou le jeu de sources `gametest` n'existent pas (version de Loom/Fabric API), ajouter :

```groovy
sourceSets {
	gametest {
		compileClasspath += sourceSets.main.output
		runtimeClasspath += sourceSets.main.output
	}
}
configurations {
	gametestImplementation.extendsFrom implementation
	gametestRuntimeOnly.extendsFrom runtimeOnly
}
loom {
	mods {
		"soulgrave-gametest" { sourceSet sourceSets.gametest }
	}
	runs {
		gametest {
			server()
			name "Soulgrave GameTest"
			vmArg "-Dfabric-api.gametest"
			vmArg "-Dfabric-api.gametest.report-file=${project.layout.buildDirectory.get()}/junit.xml"
			runDir "build/gametest"
			source sourceSets.gametest
		}
	}
}
```
Et, si les tests purs ne trouvent pas Gson/slf4j/Minecraft (classes de `KeyBindingTest`) à la compilation :
```groovy
dependencies {
	testImplementation "com.google.code.gson:gson:2.13.1"
	testImplementation "org.slf4j:slf4j-api:2.0.17"
	testImplementation sourceSets.main.output
}
```
(Gson/slf4j sont normalement déjà sur le classpath via Minecraft : n'ajouter que si la compilation échoue.) Le serveur de GameTest exige `eula.txt` (`eula = true` déjà géré par `configureTests`).

## Limites connues
- Les GameTests partagent un monde : les tests qui changent un état global (keepInventory) le font en un seul tick puis le restaurent.
- L'expiration est testée en réinitialisant la tombe avec `expiresAtTick = maintenant + 1` plutôt qu'en changeant la config (global partagé).
- Incertitudes d'API : voir la section « Lot E » de `docs/API_A_VERIFIER.md`.

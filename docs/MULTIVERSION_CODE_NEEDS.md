# Multi-version : besoins du code envers le build et les ressources

État au 2026-12-22, comparé à `build.gradle.kts` / `settings.gradle.kts` actuels.

- `stonecutter active "26.2"` et `vcsVersion = "26.2"` : **obligatoire** (les branches non commentées de `src/` sont celles de 26.2). Déjà fait.
- `compatibilityLevel` de `soulgrave.mixins.json` : `JAVA_21` pour les nœuds 1.21.x (le fichier source garde `JAVA_25`). Déjà fait (`filter` du build).
- Sourceset `gametest` créé seulement pour `>=26.1`. Déjà fait. Son `fabric.mod.json` doit viser le nœud (`~26.2` en dur). Déjà fait (`processGametestResources`, nom de tâche à confirmer en CI).
- Exclure `assets/soulgrave/items/` avant 1.21.4. Déjà fait.
- `sourceRewrites` du build : plus nécessaires au code (il ne contient plus ces noms hors `compat/`), sans effet nuisible ; ils peuvent rester ou être retirés.
- `org.jetbrains:annotations` : plus utilisé par `src/main` (seul `@Nullable` retiré) ; dépendance retirée de `build.gradle.kts` (contrôle de cohérence du 2026-12-22).
- Overlay 1.21.1 `models/item/death_compass.json` : le prédicat `minecraft:angle` est maintenant enregistré côté Java (`ClientCompat.registerCompassNeedle`), l'overlay est donc utile et doit rester.

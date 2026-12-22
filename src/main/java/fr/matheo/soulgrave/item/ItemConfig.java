package fr.matheo.soulgrave.item;

import fr.matheo.soulgrave.config.SoulgraveConfig;

/**
 * Point UNIQUE de lecture de la config pour le lot C. Le contrat (ARCHITECTURE.md) dit « getters »
 * sans en donner les noms : on suppose le style record/fluent (`masterKeyEnabled()`). Si le lot B utilise
 * `getMasterKeyEnabled()`/`isMasterKeyEnabled()`, il suffit de corriger CE fichier.
 */
final class ItemConfig {

    private ItemConfig() {}

    static boolean masterKeyEnabled()      { return SoulgraveConfig.get().masterKeyEnabled(); }
    static int masterKeyCooldownSeconds()  { return SoulgraveConfig.get().masterKeyCooldownSeconds(); }
    static boolean masterKeyAuditLog()     { return SoulgraveConfig.get().masterKeyAuditLog(); }
    static int recallCooldownSeconds()     { return SoulgraveConfig.get().recallCooldownSeconds(); }
    static int recallXpLevelCost()         { return SoulgraveConfig.get().recallXpLevelCost(); }
    static boolean recallSafetyCheck()     { return SoulgraveConfig.get().recallSafetyCheck(); }
    static int searchRadiusBase()          { return SoulgraveConfig.get().searchRadiusBase(); }
}

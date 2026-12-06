package com.example.model

enum class ChampClass(val labelPl: String) {
    MARKSMAN("Strzelec"),
    MAGE("Mag"),
    ASSASSIN("Assassin"),
    FIGHTER("Wojownik"),
    TANK("Tank"),
    SUPPORT("Support")
}

enum class DamageType { AD, AP, HYBRID }

enum class OptimizerLane(val label: String) {
    AUTO("Auto"),
    TOP("Top"),
    JUNGLE("Jungle"),
    MID("Mid"),
    ADC("ADC"),
    SUPPORT("Support")
}

data class ChampProfile(
    val champClass: ChampClass,
    val damageType: DamageType,
    val hasHealing: Boolean = false,
    val isRanged: Boolean = false,
    val tags: List<String> = emptyList()
)

data class ItemRec(
    val id: Int,
    val name: String,
    val reason: String = ""
)

data class RuneKeystone(
    val id: Int,
    val name: String,
    val imgPath: String,
    val description: String
)

data class RunePathInfo(
    val id: Int,
    val name: String,
    val icon: String
)

data class SubRuneInfo(
    val name: String,
    val imgPath: String
)

data class RuneData(
    val keystone: RuneKeystone,
    val primaryPath: RunePathInfo,
    val secondaryPath: RunePathInfo,
    val primaryRunes: List<SubRuneInfo>,
    val secondaryRunes: List<SubRuneInfo>,
    val shards: List<String>
)

data class EnemyTeamBuildAnalysis(
    val apThreat: Int,
    val adThreat: Int,
    val tankCount: Int,
    val squishyCount: Int,
    val assassinCount: Int,
    val pokeCount: Int,
    val diverCount: Int,
    val healingPresence: Boolean,
    val shieldPresence: Boolean,
    val heavyCC: Boolean,
    val engageHeavy: Boolean,
    val percentHPThreat: Boolean,
    val splitPushThreat: Boolean,
    val suppressionPresence: Boolean
)

data class BuildResult(
    val coreItems: List<ItemRec>,
    val boots: ItemRec,
    val situationalItems: List<ItemRec>,
    val runes: RuneData,
    val reasoning: List<String>,
    val teamAnalysis: EnemyTeamBuildAnalysis
)

data class AiOptimizerSummoners(
    val primary: String = "Flash",
    val secondary: String = "Ignite",
    val reason: String = ""
)

data class AiOptimizerRunes(
    val primaryPath: String = "Precision",
    val primaryKeystone: String = "Conqueror",
    val primaryRunes: List<String> = emptyList(),
    val secondaryPath: String = "Resolve",
    val secondaryRunes: List<String> = emptyList(),
    val shards: List<String> = emptyList(),
    val reason: String = ""
)

data class AiOptimizerItem(
    val name: String = "",
    val reason: String = ""
)

data class AiOptimizerBuild(
    val boots: String = "",
    val bootsReason: String = "",
    val coreItems: List<AiOptimizerItem> = emptyList(),
    val situationalItems: List<AiOptimizerItem> = emptyList()
)

data class AiOptimizerResult(
    val myChampion: String = "",
    val lane: String = "",
    val summary: String = "",
    val summoners: AiOptimizerSummoners = AiOptimizerSummoners(),
    val runes: AiOptimizerRunes = AiOptimizerRunes(),
    val build: AiOptimizerBuild = AiOptimizerBuild(),
    val matchupTips: List<String> = emptyList(),
    val spikeTiming: String = "",
    val winCondition: String = "",
    val model: String = ""
)

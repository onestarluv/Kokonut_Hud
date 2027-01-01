package kr.toxicity.hud.bootstrap.bukkit.module

import kr.toxicity.hud.bootstrap.bukkit.module.bukkit.BukkitEntityModule
import kr.toxicity.hud.bootstrap.bukkit.module.bukkit.BukkitItemModule
import kr.toxicity.hud.bootstrap.bukkit.module.bukkit.BukkitStandardModule
import kr.toxicity.hud.bootstrap.bukkit.module.kokonut.KokonutCurrencyModule
import kr.toxicity.hud.bootstrap.bukkit.module.kokonut.KokonutEnchantModule
import kr.toxicity.hud.bootstrap.bukkit.module.kokonut.KokonutFishingModule
import kr.toxicity.hud.bootstrap.bukkit.module.kokonut.KokonutLocationModule
import kr.toxicity.hud.bootstrap.bukkit.module.kokonut.KokonutMineModule
import kr.toxicity.hud.bootstrap.bukkit.module.kokonut.KokonutNoticeModule
import kr.toxicity.hud.bootstrap.bukkit.module.kokonut.KokonutSkillModule
import kr.toxicity.hud.bootstrap.bukkit.module.kokonut.KokonutSystemModule

val MODULE_BUKKIT = mapOf(
    "standard" to {
        BukkitStandardModule()
    },
    "entity" to {
        BukkitEntityModule()
    },
    "currency" to {
        KokonutCurrencyModule()
    },
    "location" to {
        KokonutLocationModule()
    },
    "notice" to {
        KokonutNoticeModule()
    },
    "system" to {
        KokonutSystemModule()
    },
    "skill" to {
        KokonutSkillModule()
    },
    "mine" to {
        KokonutMineModule()
    },
    "fishing" to {
        KokonutFishingModule()
    },
    "enchant" to {
        KokonutEnchantModule()
    },
    "item" to {
        BukkitItemModule()
    }
)
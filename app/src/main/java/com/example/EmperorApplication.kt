package com.example

import android.app.Application
import com.example.ai.AiRouter
import com.example.ai.SelfLearningEngine
import com.example.data.local.AppDatabase
import com.example.data.repository.BotRepository
import com.example.data.repository.SettingsRepository
import com.example.data.security.EncryptedKeyStore
import com.example.engine.BotEngine

class EmperorApplication : Application() {
    val database by lazy { AppDatabase.getInstance(this) }
    val botRepository by lazy { BotRepository(database.botDao()) }
    val settingsRepository by lazy { SettingsRepository(this) }
    val keyStore by lazy { EncryptedKeyStore(this) }
    val aiRouter by lazy { AiRouter(keyStore, settingsRepository, botRepository) }
    val selfLearningEngine by lazy { SelfLearningEngine(botRepository, settingsRepository, aiRouter) }
    val botEngine by lazy {
        BotEngine(
            context = this,
            settingsRepository = settingsRepository,
            botRepository = botRepository,
            aiRouter = aiRouter,
            selfLearningEngine = selfLearningEngine
        )
    }
}

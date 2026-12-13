package com.waveplay.app

import android.app.Application
import com.waveplay.app.data.local.WavePlayDatabase
import com.waveplay.app.data.preferences.UserPreferences
import com.waveplay.app.data.repository.AudioRepository
import com.waveplay.app.player.EqualizerManager
import com.waveplay.app.player.PlayerController
import com.waveplay.app.player.SleepTimerManager

class WavePlayApplication : Application() {
    lateinit var database: WavePlayDatabase
        private set
    lateinit var preferences: UserPreferences
        private set
    lateinit var repository: AudioRepository
        private set
    lateinit var sleepTimerManager: SleepTimerManager
        private set
    lateinit var equalizerManager: EqualizerManager
        private set
    lateinit var playerController: PlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        database = WavePlayDatabase.getInstance(this)
        preferences = UserPreferences(this)
        repository = AudioRepository(this, database.audioLibraryDao())
        sleepTimerManager = SleepTimerManager()
        equalizerManager = EqualizerManager(preferences)
        playerController = PlayerController(this)
    }
}

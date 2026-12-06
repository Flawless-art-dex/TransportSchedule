package com.example.transportschedule

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.example.transportschedule.data.local.AppDatabase
import com.example.transportschedule.data.remote.ScheduleApi
import com.example.transportschedule.data.repo.AuthRepository
import com.example.transportschedule.data.repo.SessionStore
import com.example.transportschedule.data.repo.TransportRepository
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Простой контейнер зависимостей (ручное внедрение). */
class AppContainer(context: Context) {
    private val db = Room.databaseBuilder(context, AppDatabase::class.java, "transport.db")
        .fallbackToDestructiveMigration()
        .build()
    private val baseUrl = if (BuildConfig.BASE_URL.endsWith("/")) BuildConfig.BASE_URL else "${BuildConfig.BASE_URL}/"
    private val api: ScheduleApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ScheduleApi::class.java)

    val session = SessionStore(context)
    val transportRepo = TransportRepository(context, db, api)
    val authRepo = AuthRepository(db.userDao())
}

class TransportApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
    }
}

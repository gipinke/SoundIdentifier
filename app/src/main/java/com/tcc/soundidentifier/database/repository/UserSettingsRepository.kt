package com.tcc.soundidentifier.database.repository

import android.content.Context
import android.util.Log
import com.tcc.soundidentifier.database.UserSettingsDatabase
import com.tcc.soundidentifier.database.dao.UserSettingsDAO
import com.tcc.soundidentifier.database.table.UserSettingsTableModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class UserSettingsRepository private constructor(private val userSettingsDAO: UserSettingsDAO) {
    
    companion object {
        private const val TAG = "UserSettingsRepository"
        
        @Volatile
        private var INSTANCE: UserSettingsRepository? = null
        
        fun getInstance(context: Context): UserSettingsRepository {
            return INSTANCE ?: synchronized(this) {
                val database = UserSettingsDatabase.getDatabase(context.applicationContext)
                val repository = UserSettingsRepository(database.userSettingsDAO())
                INSTANCE = repository
                repository
            }
        }
    }
    
    /**
     * Insert user settings into database
     */
    suspend fun insertUserSettings(userSettings: UserSettingsTableModel): Result<Unit> {
        return try {
            withContext(Dispatchers.IO) {
                userSettingsDAO.insertUserSettings(userSettings)
                Log.d(TAG, "User settings inserted successfully")
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting user settings", e)
            Result.failure(e)
        }
    }
    
    /**
     * Get the last user settings from database
     */
    suspend fun getLastUserSettings(): Result<UserSettingsTableModel?> {
        return try {
            withContext(Dispatchers.IO) {
                val lastSettings = userSettingsDAO.getLast()
                Log.d(TAG, "Retrieved last user settings successfully")
                Result.success(lastSettings)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error retrieving last user settings", e)
            Result.failure(e)
        }
    }
}
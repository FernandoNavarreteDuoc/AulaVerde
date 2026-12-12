package com.example.aulaverde.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.aulaverde.local.dao.CursoDao
import com.example.aulaverde.local.entity.CursoEntity

@Database(
    entities = [
        CursoEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AulaVerdeDatabase : RoomDatabase() {

    abstract fun cursoDao(): CursoDao

    companion object {

        @Volatile
        private var INSTANCE: AulaVerdeDatabase? = null

        fun obtenerInstancia(
            context: Context
        ): AulaVerdeDatabase {

            return INSTANCE ?: synchronized(this) {

                val instancia = INSTANCE
                    ?: Room.databaseBuilder(
                        context.applicationContext,
                        AulaVerdeDatabase::class.java,
                        "aulaverde_database"
                    ).build().also {

                        INSTANCE = it
                    }

                instancia
            }
        }
    }
}

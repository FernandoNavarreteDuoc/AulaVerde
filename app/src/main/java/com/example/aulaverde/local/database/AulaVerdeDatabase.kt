package com.example.aulaverde.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.aulaverde.local.dao.CursoDao
import com.example.aulaverde.local.dao.RubricaDao
import com.example.aulaverde.local.entity.CursoEntity
import com.example.aulaverde.local.entity.RubricaEntity
import com.example.aulaverde.local.entity.CriterioEntity
import com.example.aulaverde.local.entity.NivelDesempenoEntity

@Database(
    entities = [
        CursoEntity::class,
        RubricaEntity::class,
        CriterioEntity::class,
        NivelDesempenoEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AulaVerdeDatabase : RoomDatabase() {

    abstract fun cursoDao(): CursoDao

    abstract fun rubricaDao(): RubricaDao

    companion object {

        @Volatile
        private var INSTANCE: AulaVerdeDatabase? = null

        // Migración de la versión 1 a la versión 2

        private val MIGRATION_1_2 = object : Migration(1, 2) {

            override fun migrate(
                db: SupportSQLiteDatabase
            ) {

                // Crear tabla de rúbricas

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS rubricas (
                        idLocal INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idRemoto INTEGER,
                        nombre TEXT NOT NULL,
                        descripcion TEXT,
                        puntajeTotal INTEGER,
                        fechaCreacion TEXT,
                        activo INTEGER,
                        usuarioId INTEGER,
                        cuentaId INTEGER NOT NULL,
                        sincronizado INTEGER NOT NULL,
                        operacionPendiente TEXT
                    )
                """.trimIndent())

                // Crear índice de rúbricas

                db.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_rubricas_cuentaId_idRemoto
                    ON rubricas (cuentaId, idRemoto)
                """.trimIndent())

                // Crear tabla de criterios

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS criterios (
                        idLocal INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idRemoto INTEGER,
                        nombre TEXT NOT NULL,
                        descripcion TEXT,
                        puntajeMaximo INTEGER NOT NULL,
                        orden INTEGER NOT NULL,
                        rubricaIdLocal INTEGER NOT NULL,
                        FOREIGN KEY (rubricaIdLocal)
                            REFERENCES rubricas (idLocal)
                            ON UPDATE NO ACTION
                            ON DELETE CASCADE
                    )
                """.trimIndent())

                // Crear índice de criterios

                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS
                    index_criterios_rubricaIdLocal
                    ON criterios (rubricaIdLocal)
                """.trimIndent())

                // Crear tabla de niveles de desempeño

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS niveles_desempeno (
                        idLocal INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idRemoto INTEGER,
                        nombre TEXT NOT NULL,
                        descripcion TEXT NOT NULL,
                        puntaje INTEGER NOT NULL,
                        orden INTEGER NOT NULL,
                        criterioIdLocal INTEGER NOT NULL,
                        FOREIGN KEY (criterioIdLocal)
                            REFERENCES criterios (idLocal)
                            ON UPDATE NO ACTION
                            ON DELETE CASCADE
                    )
                """.trimIndent())

                // Crear índice de niveles de desempeño

                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS
                    index_niveles_desempeno_criterioIdLocal
                    ON niveles_desempeno (criterioIdLocal)
                """.trimIndent())
            }
        }

        fun obtenerInstancia(
            context: Context
        ): AulaVerdeDatabase {

            return INSTANCE ?: synchronized(this) {

                val instancia = INSTANCE
                    ?: Room.databaseBuilder(
                        context.applicationContext,
                        AulaVerdeDatabase::class.java,
                        "aulaverde_database"
                    )
                        .addMigrations(MIGRATION_1_2)
                        .build()
                        .also {

                            INSTANCE = it
                        }

                instancia
            }
        }
    }
}
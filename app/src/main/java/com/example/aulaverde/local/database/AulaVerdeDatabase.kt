package com.example.aulaverde.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.aulaverde.local.dao.*
import com.example.aulaverde.local.entity.*

@Database(
    entities = [
        CursoEntity::class,
        RubricaEntity::class,
        CriterioEntity::class,
        NivelDesempenoEntity::class,
        EstudianteEntity::class,
        MatriculaEntity::class,
        EvaluacionEntity::class,
        CalificacionEntity::class,
        DetalleCalificacionEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AulaVerdeDatabase : RoomDatabase() {

    abstract fun cursoDao(): CursoDao
    abstract fun rubricaDao(): RubricaDao
    abstract fun estudianteDao(): EstudianteDao
    abstract fun matriculaDao(): MatriculaDao
    abstract fun evaluacionDao(): EvaluacionDao
    abstract fun calificacionDao(): CalificacionDao

    companion object {

        @Volatile
        private var INSTANCE: AulaVerdeDatabase? = null

        // Versión 1 -> 2: Rúbricas

        private val MIGRATION_1_2 = object : Migration(1, 2) {

            override fun migrate(db: SupportSQLiteDatabase) {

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

                db.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_rubricas_cuentaId_idRemoto
                    ON rubricas (cuentaId, idRemoto)
                """.trimIndent())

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

                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS
                    index_criterios_rubricaIdLocal
                    ON criterios (rubricaIdLocal)
                """.trimIndent())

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

                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS
                    index_niveles_desempeno_criterioIdLocal
                    ON niveles_desempeno (criterioIdLocal)
                """.trimIndent())
            }
        }

        // Versión 2 -> 3: Estudiantes y matrículas

        private val MIGRATION_2_3 = object : Migration(2, 3) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS estudiantes (
                        idLocal INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idRemoto INTEGER NOT NULL,
                        nombre TEXT NOT NULL,
                        apellido TEXT NOT NULL,
                        correo TEXT NOT NULL,
                        activo INTEGER NOT NULL,
                        rolId INTEGER NOT NULL,
                        rolNombre TEXT NOT NULL,
                        cuentaId INTEGER NOT NULL
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_estudiantes_cuentaId_idRemoto
                    ON estudiantes (cuentaId, idRemoto)
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS matriculas (
                        idLocal INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idRemoto INTEGER,
                        fechaMatricula TEXT,
                        activo INTEGER,
                        estudianteId INTEGER NOT NULL,
                        cursoIdLocal INTEGER NOT NULL,
                        cuentaId INTEGER NOT NULL,
                        sincronizado INTEGER NOT NULL,
                        operacionPendiente TEXT
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_matriculas_cuentaId_idRemoto
                    ON matriculas (cuentaId, idRemoto)
                """.trimIndent())

                db.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_matriculas_cuentaId_cursoIdLocal_estudianteId
                    ON matriculas (cuentaId, cursoIdLocal, estudianteId)
                """.trimIndent())
            }
        }

        // Versión 3 -> 4: Evaluaciones y calificaciones

        private val MIGRATION_3_4 = object : Migration(3, 4) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS evaluaciones (
                        idLocal INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idRemoto INTEGER,
                        nombre TEXT NOT NULL,
                        descripcion TEXT,
                        fechaEvaluacion TEXT NOT NULL,
                        exigencia INTEGER NOT NULL,
                        activo INTEGER,
                        cursoIdLocal INTEGER NOT NULL,
                        rubricaIdLocal INTEGER NOT NULL,
                        cuentaId INTEGER NOT NULL,
                        sincronizado INTEGER NOT NULL,
                        operacionPendiente TEXT
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_evaluaciones_cuentaId_idRemoto
                    ON evaluaciones (cuentaId, idRemoto)
                """.trimIndent())

                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS
                    index_evaluaciones_cuentaId_cursoIdLocal
                    ON evaluaciones (cuentaId, cursoIdLocal)
                """.trimIndent())

                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS
                    index_evaluaciones_cuentaId_rubricaIdLocal
                    ON evaluaciones (cuentaId, rubricaIdLocal)
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS calificaciones (
                        idLocal INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idRemoto INTEGER,
                        puntajeObtenido INTEGER,
                        nota REAL,
                        observacion TEXT,
                        fechaCalificacion TEXT,
                        evaluacionIdLocal INTEGER NOT NULL,
                        matriculaIdLocal INTEGER NOT NULL,
                        cuentaId INTEGER NOT NULL,
                        sincronizado INTEGER NOT NULL,
                        operacionPendiente TEXT
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_calificaciones_cuentaId_idRemoto
                    ON calificaciones (cuentaId, idRemoto)
                """.trimIndent())

                db.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_calificaciones_cuentaId_evaluacionIdLocal_matriculaIdLocal
                    ON calificaciones (
                        cuentaId,
                        evaluacionIdLocal,
                        matriculaIdLocal
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS detalles_calificacion (
                        idLocal INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idRemoto INTEGER,
                        puntajeObtenido INTEGER,
                        observacion TEXT,
                        criterioIdRemoto INTEGER,
                        nivelIdRemoto INTEGER,
                        criterioOrden INTEGER NOT NULL,
                        nivelOrden INTEGER NOT NULL,
                        calificacionIdLocal INTEGER NOT NULL,
                        FOREIGN KEY (calificacionIdLocal)
                            REFERENCES calificaciones (idLocal)
                            ON UPDATE NO ACTION
                            ON DELETE CASCADE
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_detalles_calificacion_calificacionIdLocal_criterioOrden
                    ON detalles_calificacion (
                        calificacionIdLocal,
                        criterioOrden
                    )
                """.trimIndent())
            }
        }

        fun obtenerInstancia(context: Context): AulaVerdeDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AulaVerdeDatabase::class.java,
                    "aulaverde_database"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4
                    )
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
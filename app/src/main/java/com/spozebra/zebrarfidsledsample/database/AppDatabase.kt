package com.spozebra.zebrarfidsledsample.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [AnagraficaArticoli::class, OperazioniCensimento::class, TagRegistrati::class, UnitaDiCarico::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun anagraficaArticoliDao(): AnagraficaArticoliDao
    abstract fun operazioniCensimentoDao(): OperazioniCensimentoDao
    abstract fun tagRegistratiDao(): TagRegistratiDao
    abstract fun unitaDiCaricoDao(): UnitaDiCaricoDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "inventory_database"
                )
                .fallbackToDestructiveMigration() // Aggiunta regola di migrazione
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
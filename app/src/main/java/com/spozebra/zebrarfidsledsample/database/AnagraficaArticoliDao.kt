package com.spozebra.zebrarfidsledsample.database

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface AnagraficaArticoliDao {

    @Query("SELECT * FROM AnagraficaArticoli ORDER BY descrizione ASC")
    fun getArticoli(): LiveData<List<AnagraficaArticoli>>

    @Query("SELECT * FROM AnagraficaArticoli WHERE id = :id")
    suspend fun getArticoloById(id: Int): AnagraficaArticoli?
    
    @Query("SELECT * FROM AnagraficaArticoli WHERE codice_articolo LIKE :searchQuery OR descrizione LIKE :searchQuery")
    fun searchArticoli(searchQuery: String): List<AnagraficaArticoli>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(anagraficaArticoli: AnagraficaArticoli)

    @Update
    suspend fun update(anagraficaArticoli: AnagraficaArticoli)

    @Query("SELECT COUNT(*) FROM AnagraficaArticoli")
    suspend fun count(): Int
    
    @Query("DELETE FROM AnagraficaArticoli")
    suspend fun clearTable()
}
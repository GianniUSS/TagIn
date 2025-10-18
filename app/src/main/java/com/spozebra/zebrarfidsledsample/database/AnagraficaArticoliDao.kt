package com.spozebra.zebrarfidsledsample.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AnagraficaArticoliDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(articolo: AnagraficaArticoli)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(articoli: List<AnagraficaArticoli>)
    
    @Update
    suspend fun update(articolo: AnagraficaArticoli)

    @Query("SELECT * FROM AnagraficaArticoli WHERE descrizione LIKE '%' || :searchQuery || '%' OR codice_articolo LIKE '%' || :searchQuery || '%'")
    fun searchArticoli(searchQuery: String): Flow<List<AnagraficaArticoli>>
    
    @Query("SELECT * FROM AnagraficaArticoli")
    fun getAllArticoli(): Flow<List<AnagraficaArticoli>>
    
    @Query("SELECT * FROM AnagraficaArticoli WHERE id = :articleId")
    suspend fun getArticoloById(articleId: Int): AnagraficaArticoli?
    
    @Query("SELECT COUNT(*) FROM AnagraficaArticoli")
    suspend fun count(): Int
}
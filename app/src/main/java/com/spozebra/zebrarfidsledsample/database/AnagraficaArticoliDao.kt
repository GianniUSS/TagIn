package com.spozebra.zebrarfidsledsample.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AnagraficaArticoliDao {

    // 🔹 Inserimento singolo articolo
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(articolo: AnagraficaArticoli)

    // 🔹 Inserimento multiplo
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(articoli: List<AnagraficaArticoli>)

    // 🔹 Aggiornamento articolo
    @Update
    suspend fun update(articolo: AnagraficaArticoli)

    // 🔹 Ricerca articoli per descrizione o codice
    @Query("""
        SELECT * FROM AnagraficaArticoli 
        WHERE descrizione LIKE '%' || :searchQuery || '%' 
        OR codice_articolo LIKE '%' || :searchQuery || '%'
    """)
    fun searchArticoli(searchQuery: String): Flow<List<AnagraficaArticoli>>

    // 🔹 Restituisce tutti gli articoli
    @Query("SELECT * FROM AnagraficaArticoli")
    fun getAllArticoli(): Flow<List<AnagraficaArticoli>>

    // 🔹 Restituisce un singolo articolo tramite ID
    @Query("SELECT * FROM AnagraficaArticoli WHERE id = :articleId")
    suspend fun getArticoloById(articleId: Int): AnagraficaArticoli?

    // 🔹 Conta quanti record ci sono nella tabella
    @Query("SELECT COUNT(*) FROM AnagraficaArticoli")
    suspend fun count(): Int

    // 🔹 Cancella tutti i record dalla tabella (necessario per reset)
    @Query("DELETE FROM AnagraficaArticoli")
    suspend fun deleteAll()
}

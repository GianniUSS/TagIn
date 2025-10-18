package com.spozebra.zebrarfidsledsample.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UnitaDiCaricoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(unita: UnitaDiCarico)

    @Query("SELECT * FROM UnitaDiCarico WHERE articolo_id = :articoloId")
    fun getUnitaDiCaricoPerArticolo(articoloId: Int): Flow<List<UnitaDiCarico>>
    
    @Query("SELECT * FROM UnitaDiCarico WHERE articolo_id = :articoloId")
    suspend fun getUnitaDiCaricoPerArticoloSync(articoloId: Int): List<UnitaDiCarico>
}
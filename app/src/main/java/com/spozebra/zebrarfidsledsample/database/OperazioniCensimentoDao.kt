package com.spozebra.zebrarfidsledsample.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy

@Dao
interface OperazioniCensimentoDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(operazione: OperazioniCensimento): Long
}
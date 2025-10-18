package com.spozebra.zebrarfidsledsample.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "OperazioniCensimento",
    indices = [Index(value = ["articolo_id"])],
    foreignKeys = [ForeignKey(entity = AnagraficaArticoli::class,
        parentColumns = ["id"],
        childColumns = ["articolo_id"],
        onDelete = ForeignKey.CASCADE)])
data class OperazioniCensimento(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    
    @ColumnInfo(name = "articolo_id")
    val articoloId: Int,
    
    @ColumnInfo(name = "quantita_contata")
    val quantitaContata: Int,
    
    @ColumnInfo(name = "data_ora")
    val dataOra: Date,
    
    val ubicazione: String? // Nuova colonna
)
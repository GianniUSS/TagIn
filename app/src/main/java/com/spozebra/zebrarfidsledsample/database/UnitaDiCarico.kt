package com.spozebra.zebrarfidsledsample.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "UnitaDiCarico",
    indices = [Index(value = ["articolo_id"])],
    foreignKeys = [ForeignKey(entity = AnagraficaArticoli::class,
        parentColumns = ["id"],
        childColumns = ["articolo_id"],
        onDelete = ForeignKey.CASCADE)])
data class UnitaDiCarico(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    
    @ColumnInfo(name = "articolo_id")
    val articoloId: Int,
    
    @ColumnInfo(name = "descrizione_unita")
    val descrizioneUnita: String,
    
    @ColumnInfo(name = "quantita_pezzi")
    val quantitaPezzi: Int,
    
    val altezza: Float,
    val larghezza: Float,
    val lunghezza: Float,
    
    @ColumnInfo(name = "peso_totale")
    val pesoTotale: Float?
)
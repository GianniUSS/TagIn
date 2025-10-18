package com.spozebra.zebrarfidsledsample.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "AnagraficaArticoli")
data class AnagraficaArticoli(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    
    @ColumnInfo(name = "codice_articolo")
    val codiceArticolo: String,
    
    val descrizione: String,
    
    @ColumnInfo(name = "barcode_principale")
    val barcodePrincipale: String?,
    
    val altezza: Float?,
    val larghezza: Float?,
    val lunghezza: Float?,
    val peso: Float?
)
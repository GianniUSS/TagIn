package com.spozebra.zebrarfidsledsample.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "TagRegistrati",
    foreignKeys = [ForeignKey(
        entity = OperazioniCensimento::class,
        parentColumns = ["id"],
        childColumns = ["id_operazione"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["id_operazione"]), Index(value = ["id_tag", "id_operazione"], unique = true)]
)
data class TagRegistrati(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    @ColumnInfo(name = "id_tag")
    val idTag: String,

    @ColumnInfo(name = "id_operazione")
    val idOperazione: Int
)
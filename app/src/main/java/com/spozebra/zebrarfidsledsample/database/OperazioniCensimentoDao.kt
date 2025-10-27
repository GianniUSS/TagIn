package com.spozebra.zebrarfidsledsample.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import java.util.Date

// Data class per contenere i risultati della query di join
data class CensimentoExportData(
    val dataOra: Date,
    val codiceArticolo: String,
    val descrizione: String,
    val quantitaContata: Int,
    val ubicazione: String?,
    val tag: String
)

@Dao
interface OperazioniCensimentoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(operazione: OperazioniCensimento): Long

    @Query("""
        SELECT 
            o.data_ora AS dataOra,
            a.codice_articolo AS codiceArticolo,
            a.descrizione AS descrizione,
            o.quantita_contata AS quantitaContata,
            o.ubicazione AS ubicazione,
            t.id_tag AS tag
        FROM OperazioniCensimento o
        INNER JOIN AnagraficaArticoli a ON o.articolo_id = a.id
        INNER JOIN TagRegistrati t ON o.id = t.id_operazione
        ORDER BY o.data_ora DESC
    """)
    suspend fun getCensimentoExportData(): List<CensimentoExportData>
}
package com.spozebra.zebrarfidsledsample

import android.app.Application
import android.util.Log
import com.spozebra.zebrarfidsledsample.barcode.BarcodeScannerInterface
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoli
import com.spozebra.zebrarfidsledsample.database.AppDatabase
import com.spozebra.zebrarfidsledsample.rfid.RFIDReaderInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

class InventoryApplication : Application() {

    private val applicationScope = CoroutineScope(Dispatchers.IO)
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }

    var rfidInterface: RFIDReaderInterface? = null
    var scannerInterface: BarcodeScannerInterface? = null

    override fun onCreate() {
        super.onCreate()

        Log.d("InventoryApp", "Avvio InventoryApplication")
        applicationScope.launch {
            resetAndPopulateDatabase()
        }
    }

    /**
     * Svuota la tabella anagrafica_articoli e la ripopola dal CSV
     */
    private suspend fun resetAndPopulateDatabase() {
        val dao = database.anagraficaArticoliDao()
        try {
            Log.d("InventoryApp", "🔄 Azzeramento tabella anagrafica_articoli...")
            dao.deleteAll()

            val assetList = assets.list("") ?: emptyArray()
            Log.d("InventoryApp", "File presenti in assets: ${assetList.joinToString()}")

            if (!assetList.contains("anagrafica.csv")) {
                Log.e("InventoryApp", "❌ File anagrafica.csv non trovato nella cartella assets.")
                insertFallbackData(dao)
                return
            }

            val inputStream = assets.open("anagrafica.csv")
            val reader = BufferedReader(InputStreamReader(inputStream))
            var imported = 0

            reader.lineSequence()
                .drop(1) // Salta intestazione
                .filter { it.isNotBlank() }
                .forEach { line ->
                    val parts = line.split(";")
                    if (parts.size >= 6) {
                        val articolo = AnagraficaArticoli(
                            codiceArticolo = parts[0].trim(),
                            descrizione = parts[1].trim(),
                            barcodePrincipale = parts[0].trim(),
                            altezza = parts[2].replace(",", ".").toFloatOrNull(),
                            larghezza = parts[3].replace(",", ".").toFloatOrNull(),
                            lunghezza = parts[4].replace(",", ".").toFloatOrNull(),
                            peso = parts[5].replace(",", ".").toFloatOrNull()
                        )
                        dao.insert(articolo)
                        imported++
                    } else {
                        Log.w("InventoryApp", "⚠️ Riga scartata: $line")
                    }
                }

            reader.close()
            inputStream.close()

            Log.i("InventoryApp", "✅ Importazione completata: $imported articoli inseriti.")

            if (imported == 0) {
                Log.e("InventoryApp", "Nessun articolo importato. Verifica il separatore nel CSV (; o ,)")
                insertFallbackData(dao)
            }

        } catch (e: Exception) {
            Log.e("InventoryApp", "❌ Errore durante importazione CSV", e)
            insertFallbackData(dao)
        }
    }

    /**
     * Inserisce un articolo di fallback in caso di errore
     */
    private suspend fun insertFallbackData(
        dao: com.spozebra.zebrarfidsledsample.database.AnagraficaArticoliDao
    ) {
        Log.w("InventoryApp", "Inserimento dati di fallback...")
        dao.insert(
            AnagraficaArticoli(
                codiceArticolo = "FALLBACK-01",
                descrizione = "Articolo di esempio",
                barcodePrincipale = "000000",
                altezza = 0f,
                larghezza = 0f,
                lunghezza = 0f,
                peso = 0f
            )
        )
    }
}

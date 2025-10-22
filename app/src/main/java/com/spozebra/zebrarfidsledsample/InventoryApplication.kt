package com.spozebra.zebrarfidsledsample

import android.app.Application
import com.spozebra.zebrarfidsledsample.barcode.BarcodeScannerInterface
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoli
import com.spozebra.zebrarfidsledsample.database.AppDatabase
import com.spozebra.zebrarfidsledsample.rfid.RFIDReaderInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader

class InventoryApplication : Application() {

    private val applicationScope = CoroutineScope(Dispatchers.IO)
    
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }
    
    var rfidInterface: RFIDReaderInterface? = null
    var scannerInterface: BarcodeScannerInterface? = null

    override fun onCreate() {
        super.onCreate()
        populateDatabaseFromCsv()
    }

    private fun populateDatabaseFromCsv() {
        applicationScope.launch {
            val dao = database.anagraficaArticoliDao()
            if (dao.count() == 0) {
                try {
                    val inputStream = applicationContext.assets.open("anagrafica.csv")
                    val reader = BufferedReader(InputStreamReader(inputStream))
                    
                    // Salta la riga di intestazione
                    reader.readLine() 
                    
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val parts = line!!.split(",")
                        if (parts.size == 7) {
                            val articolo = AnagraficaArticoli(
                                // L'ID è autogenerato, quindi non lo impostiamo
                                codiceArticolo = parts[0],
                                descrizione = parts[1],
                                barcodePrincipale = parts[2],
                                altezza = parts[3].toFloatOrNull() ?: 0f,
                                larghezza = parts[4].toFloatOrNull() ?: 0f,
                                lunghezza = parts[5].toFloatOrNull() ?: 0f,
                                peso = parts[6].toFloatOrNull() ?: 0f
                            )
                            dao.insert(articolo)
                        }
                    }
                } catch (e: IOException) {
                    e.printStackTrace()
                    // Inserisci dati di fallback se il file non esiste o è illeggibile
                    dao.insert(AnagraficaArticoli(codiceArticolo = "FALLBACK-01", descrizione = "Articolo di Esempio", barcodePrincipale = "000000"))
                }
            }
        }
    }
}
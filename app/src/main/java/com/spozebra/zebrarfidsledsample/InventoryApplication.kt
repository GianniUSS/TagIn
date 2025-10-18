package com.spozebra.zebrarfidsledsample

import android.app.Application
import com.spozebra.zebrarfidsledsample.barcode.BarcodeScannerInterface
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoli
import com.spozebra.zebrarfidsledsample.database.AppDatabase
import com.spozebra.zebrarfidsledsample.rfid.RFIDReaderInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class InventoryApplication : Application() {

    private val applicationScope = CoroutineScope(Dispatchers.IO)
    
    // Database Singleton
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }
    
    // Scanner Singletons - VIVONO QUI, A LIVELLO DI APPLICAZIONE
    var rfidInterface: RFIDReaderInterface? = null
    var scannerInterface: BarcodeScannerInterface? = null

    override fun onCreate() {
        super.onCreate()
        populateDatabase()
    }

    private fun populateDatabase() {
        applicationScope.launch {
            val dao = database.anagraficaArticoliDao()
            if (dao.count() == 0) {
                dao.insert(AnagraficaArticoli(id = 1, codiceArticolo = "COD001", descrizione = "Sedia Ufficio Nera", barcodePrincipale = "123456789", altezza = 90f, larghezza = 50f, lunghezza = 50f, peso = 7.5f))
                dao.insert(AnagraficaArticoli(id = 2, codiceArticolo = "COD002", descrizione = "Scrivania Legno Chiaro", barcodePrincipale = "987654321", altezza = 75f, larghezza = 120f, lunghezza = 60f, peso = 25f))
            }
        }
    }
}
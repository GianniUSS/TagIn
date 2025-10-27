package com.spozebra.zebrarfidsledsample

import android.app.Application
import android.util.Log
import android.widget.Toast
import androidx.room.withTransaction
import com.spozebra.zebrarfidsledsample.barcode.BarcodeScannerInterface
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoli
import com.spozebra.zebrarfidsledsample.database.AppDatabase
import com.spozebra.zebrarfidsledsample.rfid.RFIDReaderInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InventoryApplication : Application() {

    private val applicationScope = CoroutineScope(Dispatchers.IO)
    
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }
    
    var rfidInterface: RFIDReaderInterface? = null
    var scannerInterface: BarcodeScannerInterface? = null

    // --- Credenziali FTP ---
    private val FTP_HOST = "80.211.176.232"
    private val FTP_PORT = 21
    private val FTP_USER = "userwms"
    private val FTP_PASS = "Wms-225524"
    private val FTP_EXPORT_PATH = "/musa/out/"
    private val FTP_IMPORT_PATH = "/musa/in/anagrafica.csv"
    // ---------------------------------------------

    fun repopulateDatabaseFromCsv() {
        applicationScope.launch {
            val importedCount = importDataFromFtp()
            withContext(Dispatchers.Main) {
                if (importedCount >= 0) {
                    Toast.makeText(applicationContext, "✅ Anagrafica aggiornata. Caricati $importedCount articoli.", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(applicationContext, "❌ Errore di rete o file non trovato. Dati precedenti conservati.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun exportCensimentoToFtp() {
        applicationScope.launch {
            val success = exportDataToFtp()
            withContext(Dispatchers.Main) {
                if (success) {
                    Toast.makeText(applicationContext, "✅ Esportazione completata con successo.", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(applicationContext, "❌ Errore durante l'esportazione o nessun dato da inviare.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    
    private suspend fun importDataFromFtp(): Int {
        val ftpClient = FTPClient()
        val newArticles = mutableListOf<AnagraficaArticoli>()
        
        try {
            withContext(Dispatchers.IO) {
                ftpClient.connect(FTP_HOST, FTP_PORT)
                if (!ftpClient.login(FTP_USER, FTP_PASS)) {
                    Log.e("FTP", "Login fallito. Controlla le credenziali.")
                    return@withContext
                }
                ftpClient.enterLocalPassiveMode()
                ftpClient.setFileType(FTP.BINARY_FILE_TYPE)

                val inputStream = ftpClient.retrieveFileStream(FTP_IMPORT_PATH)
                if (inputStream == null) {
                    Log.e("FTP", "File non trovato o errore nello stream. Risposta FTP: ${ftpClient.replyString}")
                    return@withContext
                }
                
                inputStream.use { stream ->
                    val reader = BufferedReader(InputStreamReader(stream, "UTF-8"))
                    reader.readLine()
                    
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        if (line.isNullOrBlank()) continue
                        var parts = line!!.split(";")
                        if (parts.size < 6) parts = line!!.split(",")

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
                            newArticles.add(articolo)
                        }
                    }
                }
                ftpClient.completePendingCommand()
                ftpClient.logout()
            }
            
            val dao = database.anagraficaArticoliDao()
            database.withTransaction {
                dao.clearTable()
                newArticles.forEach { dao.insert(it) }
            }
            return dao.count()

        } catch (e: Exception) { 
            e.printStackTrace()
            Log.e("FTP", "Errore critico durante l'operazione FTP: ${e.message}")
            return -1
        } finally {
            if (ftpClient.isConnected) {
                try {
                    ftpClient.disconnect()
                } catch (e: Exception) {}
            }
        }
    }

    private suspend fun exportDataToFtp(): Boolean {
        val ftpClient = FTPClient()
        try {
            val exportData = database.operazioniCensimentoDao().getCensimentoExportData()
            if (exportData.isEmpty()) {
                Log.w("FTP_EXPORT", "Nessun dato di censimento da esportare.")
                return false // Modificato per indicare che non c'era nulla da fare
            }

            val csvString = buildString {
                appendLine("DataOra;CodiceArticolo;Descrizione;Quantita;Ubicazione;Tag")
                val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ITALY)
                exportData.forEach { data ->
                    appendLine(
                        "${dateFormat.format(data.dataOra)};" +
                        "${data.codiceArticolo};" +
                        "${data.descrizione};" +
                        "${data.quantitaContata};" +
                        "${data.ubicazione ?: ""};" +
                        "\"${data.tag}\"" // Aggiunte virgolette per sicurezza
                    )
                }
            }

            withContext(Dispatchers.IO) {
                ftpClient.connect(FTP_HOST, FTP_PORT)
                if (!ftpClient.login(FTP_USER, FTP_PASS)) {
                    Log.e("FTP_EXPORT", "Login fallito.")
                    return@withContext false
                }
                
                ftpClient.enterLocalPassiveMode()
                ftpClient.setFileType(FTP.ASCII_FILE_TYPE)

                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ITALY).format(Date())
                val remoteFileName = "censimento_$timestamp.csv"
                val remoteFilePath = FTP_EXPORT_PATH + remoteFileName

                val inputStream = csvString.byteInputStream()
                val success = ftpClient.storeFile(remoteFilePath, inputStream)
                inputStream.close()
                
                if (!success) {
                    Log.e("FTP_EXPORT", "Upload fallito. Risposta del server: ${ftpClient.replyString}")
                }
                
                ftpClient.logout()
                return@withContext success
            }

        } catch (e: Exception) {
            e.printStackTrace()
            Log.e("FTP_EXPORT", "Errore durante l'esportazione FTP: ${e.message}")
            return false
        } finally {
            if (ftpClient.isConnected) {
                try {
                    ftpClient.disconnect()
                } catch (e: Exception) {}
            }
        }
        return true
    }
}
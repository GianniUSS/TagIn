package com.spozebra.zebrarfidsledsample

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.spozebra.zebrarfidsledsample.barcode.BarcodeScannerInterface
import com.spozebra.zebrarfidsledsample.barcode.IBarcodeScannedListener
import com.spozebra.zebrarfidsledsample.barcode.TerminalScanDWInterface
import com.spozebra.zebrarfidsledsample.rfid.IRFIDReaderListener
import com.spozebra.zebrarfidsledsample.rfid.RFIDReaderInterface

class MainActivity : AppCompatActivity(), IBarcodeScannedListener, IRFIDReaderListener {

    private lateinit var progressBar: ProgressBar
    private lateinit var listViewRFID: ListView
    private lateinit var listViewBarcodes: ListView
    private lateinit var radioBtnGroup: RadioGroup
    private lateinit var inventoryButton: Button
    private lateinit var updateDbButton: Button
    private lateinit var exportButton: Button // Aggiunto riferimento al pulsante

    private var scanConnectionMode: ScanConnectionEnum = ScanConnectionEnum.SledScan
    private var isDWRegistered: Boolean = false
    private lateinit var barcodeList: ArrayAdapter<String>
    private lateinit var tagsList: ArrayAdapter<String>
    
    private val app: InventoryApplication by lazy { application as InventoryApplication }
    private var isInitialized = false

    private val dataWedgeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent) {
            if (intent.action == "$packageName.ACTION") {
                val decodedData: String? = intent.getStringExtra("com.symbol.datawedge.data_string")
                newBarcodeScanned(decodedData)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        progressBar = findViewById(R.id.progressBar)
        listViewRFID = findViewById(R.id.listViewRFID)
        listViewBarcodes = findViewById(R.id.listViewBarcodes)
        radioBtnGroup = findViewById(R.id.radioGroup)
        inventoryButton = findViewById(R.id.inventory_button)
        updateDbButton = findViewById(R.id.update_db_button)
        exportButton = findViewById(R.id.export_button) // Collegato al layout

        tagsList = ArrayAdapter(this, android.R.layout.simple_list_item_1, ArrayList())
        listViewRFID.adapter = tagsList
        barcodeList = ArrayAdapter(this, android.R.layout.simple_list_item_1, ArrayList())
        listViewBarcodes.adapter = barcodeList

        radioBtnGroup.setOnCheckedChangeListener { _, checkedId ->
            scanConnectionMode = when (checkedId) {
                R.id.radiobtn_sled -> ScanConnectionEnum.SledScan
                else -> ScanConnectionEnum.TerminalScan
            }
            if(isInitialized) app.rfidInterface?.updateTriggerMode(scanConnectionMode)
        }

        inventoryButton.setOnClickListener {
            val intent = Intent(this, InventoryActivity::class.java)
            intent.putExtra("SCAN_MODE", scanConnectionMode.name)
            startActivity(intent)
        }
        
        updateDbButton.setOnClickListener {
            Toast.makeText(this, "🔄 Aggiornamento anagrafica in corso...", Toast.LENGTH_SHORT).show()
            app.repopulateDatabaseFromCsv()
        }

        exportButton.setOnClickListener {
            Toast.makeText(this, "📦 Esportazione censimento in corso...", Toast.LENGTH_SHORT).show()
            app.exportCensimentoToFtp()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isInitialized) {
            requestPermissionsAndConfigure()
        }
        app.scannerInterface?.listener = this
        app.rfidInterface?.listener = this
        registerReceivers()
    }

    override fun onPause() {
        super.onPause()
        unregisterReceivers()
        if (app.scannerInterface?.listener == this) app.scannerInterface?.listener = null
        if (app.rfidInterface?.listener == this) app.rfidInterface?.listener = null
    }

    private fun requestPermissionsAndConfigure() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 100)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT), 101)
        } else {
            configureDevice()
        }
    }
    
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            configureDevice()
        } else {
            Toast.makeText(this, "Permissions not granted", Toast.LENGTH_LONG).show()
        }
    }

    private fun configureDevice() {
        progressBar.visibility = View.VISIBLE
        inventoryButton.isEnabled = false
        
        if (app.scannerInterface == null) app.scannerInterface = BarcodeScannerInterface(this, this)
        if (app.rfidInterface == null) app.rfidInterface = RFIDReaderInterface(this)
        
        val context: Context = applicationContext

        Thread {
            TerminalScanDWInterface(context).configure()
            
            app.scannerInterface!!.initialize()
            val availableScannerList = app.scannerInterface!!.getAvailableScanners(context)
            if (availableScannerList.isNotEmpty()) {
                app.scannerInterface!!.connectToScanner(availableScannerList.first().scannerID)
            }
            
            app.rfidInterface?.connect(context, scanConnectionMode)
            
            runOnUiThread {
                progressBar.visibility = View.GONE
                if (availableScannerList.isEmpty() && scanConnectionMode == ScanConnectionEnum.SledScan) {
                    Toast.makeText(context, "No Bluetooth scanner available", Toast.LENGTH_SHORT).show()
                }
                inventoryButton.isEnabled = true
                isInitialized = true
            }
        }.start()
    }

    private fun registerReceivers() {
        if (!isDWRegistered) {
            val filter = IntentFilter()
            filter.addAction("$packageName.ACTION")
            registerReceiver(dataWedgeReceiver, filter)
            isDWRegistered = true
        }
    }
    
    private fun unregisterReceivers(){
        if(isDWRegistered) {
            unregisterReceiver(dataWedgeReceiver)
            isDWRegistered = false
        }
    }

    override fun newBarcodeScanned(barcode: String?) {
        runOnUiThread {
            barcode?.let {
                if (barcodeList.getPosition(it) < 0) {
                    barcodeList.insert(it, 0)
                }
            }
        }
    }

    override fun newTagRead(epc: String?) {
        runOnUiThread {
            epc?.let {
                 if (tagsList.getPosition(it) < 0) {
                    tagsList.insert(it, 0)
                }
            }
        }
    }
    
    override fun triggerPressed() {
        // Non necessario in questa Activity
    }

    override fun triggerReleased() {
        // Non necessario in questa Activity
    }

    override fun onDestroy() {
        super.onDestroy()
        app.rfidInterface?.onDestroy()
        app.scannerInterface?.onDestroy()
        app.rfidInterface = null
        app.scannerInterface = null
    }
}
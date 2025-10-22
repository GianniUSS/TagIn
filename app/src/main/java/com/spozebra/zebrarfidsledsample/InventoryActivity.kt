package com.spozebra.zebrarfidsledsample

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.spozebra.zebrarfidsledsample.barcode.IBarcodeScannedListener
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoli
import com.spozebra.zebrarfidsledsample.database.AppDatabase
import com.spozebra.zebrarfidsledsample.rfid.IRFIDReaderListener

class InventoryActivity : AppCompatActivity(), IBarcodeScannedListener, IRFIDReaderListener {

    private val viewModel: InventoryViewModel by viewModels {
        val database = AppDatabase.getDatabase(this)
        InventoryViewModelFactory(database.anagraficaArticoliDao(), database.operazioniCensimentoDao(), database.tagRegistratiDao())
    }

    private val app: InventoryApplication by lazy { application as InventoryApplication }

    // Viste UI
    private lateinit var searchAutoComplete: AutoCompleteTextView
    private lateinit var quantityEditText: TextInputEditText
    private lateinit var toggleScanMode: MaterialButtonToggleGroup
    private lateinit var startScanButton: Button
    private lateinit var confirmButton: Button
    private lateinit var scanStatusText: TextView
    private lateinit var tagsListView: ListView
    private lateinit var detailsButton: Button
    private lateinit var locationLayout: TextInputLayout
    private lateinit var locationEditText: TextInputEditText

    // Stato
    private var selectedArticle: AnagraficaArticoli? = null
    private var isScanning = false
    private var isUserTyping = true
    private var currentScanMode: ScanConnectionEnum = ScanConnectionEnum.SledScan
    private lateinit var initialScanMode: ScanConnectionEnum
    private var isDWRegistered: Boolean = false

    // Dati per logica "anti-incanto" e "anti-eco"
    private val tempTags = HashSet<String>()
    private var lastScannedData: String? = null
    private var lastScanTime: Long = 0
    
    // Adapters e Dati
    private var articlesAdapter: ArrayAdapter<String>? = null
    private lateinit var tagsAdapter: ArrayAdapter<String>
    private var allArticles: List<AnagraficaArticoli> = emptyList()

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
        setContentView(R.layout.activity_inventory)

        initialScanMode = ScanConnectionEnum.valueOf(intent.getStringExtra("SCAN_MODE") ?: "SledScan")
        currentScanMode = initialScanMode

        bindViews()
        setupAutoComplete()
        setupListView()
        setupListeners()
        observeViewModel()
        updateUiState()
    }

    override fun onResume() {
        super.onResume()
        app.scannerInterface?.listener = this
        app.rfidInterface?.listener = this
        app.rfidInterface?.updateTriggerMode(currentScanMode)
        registerReceivers()

        if (currentScanMode == ScanConnectionEnum.TerminalScan) {
            toggleScanMode.check(R.id.button_barcode)
        } else {
            toggleScanMode.check(R.id.button_rfid)
        }
        updateUiState()
    }

    override fun onPause() {
        super.onPause()
        if(isScanning) {
            stopInventorySession()
        }
        unregisterReceivers()
        if (app.scannerInterface?.listener == this) app.scannerInterface?.listener = null
        if (app.rfidInterface?.listener == this) app.rfidInterface?.listener = null
    }

    private fun bindViews() {
        searchAutoComplete = findViewById(R.id.search_article_autocomplete)
        detailsButton = findViewById(R.id.details_button)
        quantityEditText = findViewById(R.id.quantity_edit_text)
        toggleScanMode = findViewById(R.id.toggle_scan_mode)
        startScanButton = findViewById(R.id.start_scan_button)
        confirmButton = findViewById(R.id.confirm_button)
        scanStatusText = findViewById(R.id.scan_status_text)
        tagsListView = findViewById(R.id.tags_recycler_view)
        locationLayout = findViewById(R.id.location_layout)
        locationEditText = findViewById(R.id.location_edit_text)
    }

    private fun setupListView(){
        tagsAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, ArrayList())
        tagsListView.adapter = tagsAdapter
    }

    private fun setupAutoComplete() {
        articlesAdapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, mutableListOf<String>())
        searchAutoComplete.setAdapter(articlesAdapter)
        searchAutoComplete.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (isUserTyping) {
                    selectedArticle = null
                    viewModel.searchQuery.value = s.toString()
                }
            }
            override fun afterTextChanged(s: Editable?) { updateUiState() }
        })
        searchAutoComplete.setOnItemClickListener { parent, view, position, _ ->
            val selection = parent.getItemAtPosition(position) as String
            val codiceArticolo = selection.split(" - ")[0]
            selectedArticle = allArticles.find { it.codiceArticolo == codiceArticolo }
            isUserTyping = false
            searchAutoComplete.setText(selectedArticle?.descrizione ?: "")
            isUserTyping = true
            hideKeyboardAndClearFocus(view)
            updateUiState()
        }
    }

    private fun setupListeners() {
        detailsButton.setOnClickListener {
            selectedArticle?.let {
                val intent = Intent(this, ArticleDetailsActivity::class.java)
                intent.putExtra("ARTICLE_ID", it.id)
                startActivity(intent)
            }
        }
        quantityEditText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { updateUiState() }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        locationEditText.showSoftInputOnFocus = false
        locationEditText.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                currentScanMode = ScanConnectionEnum.TerminalScan
                app.rfidInterface?.updateTriggerMode(currentScanMode)
                toggleScanMode.check(R.id.button_barcode)
            }
        }

        toggleScanMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || isScanning) return@addOnButtonCheckedListener
            currentScanMode = if (checkedId == R.id.button_rfid) ScanConnectionEnum.SledScan else ScanConnectionEnum.TerminalScan
            app.rfidInterface?.updateTriggerMode(currentScanMode)
        }
        startScanButton.setOnClickListener { handleScanToggle() }
        confirmButton.setOnClickListener { handleConfirm() } // Il pulsante manuale usa sempre handleConfirm
    }

    private fun observeViewModel() {
        viewModel.searchResults.observe(this) { articles ->
            allArticles = articles
            articlesAdapter?.clear()
            val suggestions = articles.map { "${it.codiceArticolo} - ${it.descrizione}" }
            articlesAdapter?.addAll(suggestions)
            articlesAdapter?.notifyDataSetChanged()
        }
    }

    private fun startInventorySession() {
        if (isScanning) return
        
        val currentQuantity = quantityEditText.text.toString().toIntOrNull() ?: 0
        if (selectedArticle == null || currentQuantity <= 0) {
            Toast.makeText(this, "Seleziona un articolo e imposta la quantità", Toast.LENGTH_SHORT).show()
            return
        }
        
        isScanning = true
        tagsAdapter.clear()
        tempTags.clear()
        updateUiState()
    }
    
    private fun stopInventorySession() {
        if (!isScanning) return
        isScanning = false
        try {
            app.rfidInterface?.reader?.Actions?.Inventory?.stop()
        } catch (_: Exception) {}
        updateUiState()
    }

    private fun handleScanToggle() {
        hideKeyboardAndClearFocus(currentFocus ?: View(this))
        if (!isScanning) {
            startInventorySession()
        } else {
            stopInventorySession()
        }
    }
    
    private fun handleConfirm() {
        val article = selectedArticle ?: return
        val quantity = quantityEditText.text.toString().toIntOrNull() ?: 0
        val location = locationEditText.text.toString()

        if (location.isEmpty()){
            Toast.makeText(this, "Scansionare un'ubicazione", Toast.LENGTH_SHORT).show()
            return
        }

        val tagsToSave = (0 until tagsAdapter.count).map { tagsAdapter.getItem(it)!! }
        viewModel.saveInventoryOperation(article.id, quantity, tagsToSave, location)
        Toast.makeText(this, "Censimento salvato!", Toast.LENGTH_LONG).show()
        resetScreen()
    }

    private fun resetScreen(){
        isUserTyping = false
        searchAutoComplete.setText("")
        isUserTyping = true
        quantityEditText.setText("")
        locationEditText.setText("")
        tagsAdapter.clear()
        selectedArticle = null
        isScanning = false
        
        currentScanMode = initialScanMode
        app.rfidInterface?.updateTriggerMode(currentScanMode)
        if (currentScanMode == ScanConnectionEnum.TerminalScan) {
            toggleScanMode.check(R.id.button_barcode)
        } else {
            toggleScanMode.check(R.id.button_rfid)
        }
        
        updateUiState()
    }

    private fun updateUiState() {
        val articleSelected = selectedArticle != null
        val quantityEntered = (quantityEditText.text.toString().toIntOrNull() ?: 0) > 0
        val scanModeSelected = toggleScanMode.checkedButtonId != -1

        detailsButton.isEnabled = articleSelected

        if (isScanning) {
            startScanButton.text = "FERMA SCANSIONE"
            startScanButton.isEnabled = true
        } else {
            startScanButton.text = "AVVIA SCANSIONE"
            startScanButton.isEnabled = articleSelected && quantityEntered && scanModeSelected
        }

        val targetQuantity = quantityEditText.text.toString().toIntOrNull() ?: 0
        val quantityReached = tagsAdapter.count >= targetQuantity && targetQuantity > 0
        locationLayout.visibility = if (quantityReached) View.VISIBLE else View.GONE

        val locationEntered = locationEditText.text.toString().isNotEmpty()
        confirmButton.isEnabled = quantityReached && locationEntered

        val quantityText = quantityEditText.text.toString().ifEmpty { "0" }
        scanStatusText.text = "Letti ${tagsAdapter.count} di $quantityText"
        scanStatusText.visibility = if(tagsAdapter.count > 0 || quantityEntered) View.VISIBLE else View.INVISIBLE
    }

    private fun hideKeyboardAndClearFocus(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
        view.clearFocus()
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
        val now = System.currentTimeMillis()
        if (barcode == lastScannedData && (now - lastScanTime) < 500) { // DEBOUNCE
            return
        }
        lastScannedData = barcode
        lastScanTime = now

        runOnUiThread {
            if (locationEditText.isFocused) {
                locationEditText.setText(barcode)
                // Esegui il salvataggio direttamente da qui, in modo atomico
                handleConfirm()
            } else if (isScanning) {
                handleNewScan(barcode)
            }
        }
    }

    override fun newTagRead(epc: String?) {
        if (isScanning && currentScanMode == ScanConnectionEnum.SledScan && epc != null) {
            if (tagsAdapter.getPosition(epc) < 0) {
                tempTags.add(epc)
            }
        }
    }
    
    private fun handleNewScan(tag: String?){
        if(!isScanning || tag == null) return

        val targetQuantity = quantityEditText.text.toString().toIntOrNull() ?: 0

        var alreadyExists = false
        for (i in 0 until tagsAdapter.count) {
            if (tagsAdapter.getItem(i) == tag) {
                alreadyExists = true
                break
            }
        }

        if (!alreadyExists && tagsAdapter.count < targetQuantity) {
            tagsAdapter.insert(tag, 0)
            checkQuantityReached()
        }
        updateUiState()
    }
    
    private fun checkQuantityReached() {
        val targetQuantity = quantityEditText.text.toString().toIntOrNull() ?: 0
        if (tagsAdapter.count >= targetQuantity && targetQuantity > 0) {
            stopInventorySession()
            Handler(Looper.getMainLooper()).postDelayed({
                locationEditText.requestFocus()
            }, 250)
        }
    }
    
    override fun triggerPressed() {
        if (isScanning) {
            if (currentScanMode == ScanConnectionEnum.SledScan) {
                tempTags.clear()
                try {
                    app.rfidInterface?.reader?.Actions?.Inventory?.perform()
                } catch (_: Exception) {}
            }
        }
    }

    override fun triggerReleased() {
        if (isScanning && currentScanMode == ScanConnectionEnum.SledScan) {
            try {
                app.rfidInterface?.reader?.Actions?.Inventory?.stop()
            } catch (_: Exception) {}
            
            runOnUiThread {
                val targetQuantity = quantityEditText.text.toString().toIntOrNull() ?: 0
                val spaceAvailable = targetQuantity - tagsAdapter.count
                if (spaceAvailable > 0 && tempTags.isNotEmpty()) {
                    val tagsToAdd = tempTags.take(spaceAvailable)
                    tagsAdapter.addAll(tagsToAdd)
                }
                tempTags.clear()
                updateUiState()
                checkQuantityReached()
            }
        }
    }
}
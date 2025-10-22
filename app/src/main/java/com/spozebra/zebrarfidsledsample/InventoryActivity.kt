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
    private lateinit var initialScanMode: ScanConnectionEnum // Salva la modalità iniziale
    private var isDWRegistered: Boolean = false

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
        
        // Salva la modalità iniziale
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
        locationEditText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { updateUiState() }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        locationEditText.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                currentScanMode = ScanConnectionEnum.TerminalScan
                app.rfidInterface?.updateTriggerMode(currentScanMode)
                toggleScanMode.check(R.id.button_barcode)
            }
        }

        toggleScanMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            currentScanMode = if (checkedId == R.id.button_rfid) ScanConnectionEnum.SledScan else ScanConnectionEnum.TerminalScan
            app.rfidInterface?.updateTriggerMode(currentScanMode)
        }
        startScanButton.setOnClickListener { handleScanToggle() }
        confirmButton.setOnClickListener { handleConfirm() }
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

    private fun handleScanToggle() {
        hideKeyboardAndClearFocus(currentFocus ?: View(this))

        if (!isScanning) {
            val currentQuantity = quantityEditText.text.toString().toIntOrNull() ?: 0
            if (currentQuantity <= 0) {
                Toast.makeText(this, "Inserire una quantità valida", Toast.LENGTH_SHORT).show()
                return
            }
        }

        isScanning = !isScanning
        if (isScanning) {
            tagsAdapter.clear()
        }
        updateUiState()
    }

    private fun handleConfirm() {
        if (!confirmButton.isEnabled) return

        val article = selectedArticle ?: return
        val quantity = quantityEditText.text.toString().toIntOrNull() ?: 0
        val location = locationEditText.text.toString()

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
        
        // RIPRISTINA LA MODALITÀ DI SCANSIONE INIZIALE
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
        confirmButton.isEnabled = quantityReached && locationEntered && !isScanning

        searchAutoComplete.isEnabled = !isScanning
        quantityEditText.isEnabled = !isScanning
        for (i in 0 until toggleScanMode.childCount) {
            toggleScanMode.getChildAt(i).isEnabled = !isScanning
        }

        val quantityText = quantityEditText.text.toString().ifEmpty { "0" }
        scanStatusText.text = "Letti ${tagsAdapter.count} di $quantityText"
        scanStatusText.visibility = if(isScanning || tagsAdapter.count > 0 || quantityEntered) View.VISIBLE else View.INVISIBLE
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
        runOnUiThread {
            if (locationEditText.isFocused) {
                locationEditText.setText(barcode)
                handleConfirm()
            } else {
                handleNewScan(barcode)
            }
        }
    }

    override fun newTagRead(epc: String?) {
        runOnUiThread {
            handleNewScan(epc)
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
            if(tagsAdapter.count >= targetQuantity){
                isScanning = false
                Handler(Looper.getMainLooper()).postDelayed({
                    locationEditText.requestFocus()
                }, 250)
            }
        }
        updateUiState()
    }

    override fun triggerPressed() {}
    override fun triggerReleased() {}
}